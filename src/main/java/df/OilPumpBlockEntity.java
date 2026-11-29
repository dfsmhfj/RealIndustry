package df;

import df.item.BatteryItem;
import df.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * 电动工业抽油机方块实体：
 * - 内置 10,000 FE 能量缓存（对外暴露 Capabilities.EnergyStorage.BLOCK）与 1 格电池插槽；
 * - 内置 3,000 mB 原油缓存，通过邻接流体接口自动输出；缓存满时停止抽采，电力充足时按 200 mB/s 产出。
 */
public class OilPumpBlockEntity extends BlockEntity implements Container, MenuProvider {

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_COUNT = 1;
    public static final int MAX_ENERGY = 10_000;
    public static final int MAX_RECEIVE = 200;
    public static final int BATTERY_TRANSFER_PER_TICK = 100;
    public static final int FE_PER_TICK = 5;
    public static final int FLUID_CAPACITY = 3_000;
    public static final int FLUID_OUTPUT_PER_TICK = 200;

    private static final int TICK_INTERVAL = 10;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final PumpEnergyStorage energyStorage = new PumpEnergyStorage(MAX_ENERGY, MAX_RECEIVE);
    private final FluidTank fluidTank = new FluidTank(FLUID_CAPACITY,
            stack -> stack.is(ModFluids.CRUDE_OIL.get())) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private int ticks;
    private boolean powered;

    private final class PumpEnergyStorage extends EnergyStorage {
        PumpEnergyStorage(int capacity, int maxReceive) {
            super(capacity, maxReceive, 0);
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int r = super.receiveEnergy(toReceive, simulate);
            if (r > 0 && !simulate) {
                setChanged();
            }
            return r;
        }

        boolean consumeInternal(int amount) {
            if (this.energy < amount) {
                return false;
            }
            this.energy -= amount;
            return true;
        }

        void setEnergyDirect(int value) {
            this.energy = Math.max(0, Math.min(this.capacity, value));
        }
    }

    public OilPumpBlockEntity(BlockPos pos, BlockState state) {
        super(RealIndustry.OIL_PUMP_BE.get(), pos, state);
    }

    public IEnergyStorage getEnergyStorage() {
        return this.energyStorage;
    }

    public FluidTank getFluidTank() {
        return this.fluidTank;
    }

    public int getFluidAmount() {
        return this.fluidTank.getFluidAmount();
    }

    public int getEnergyStored() {
        return this.energyStorage.getEnergyStored();
    }

    public int getMaxEnergyStored() {
        return this.energyStorage.getMaxEnergyStored();
    }

    public boolean isPowered() {
        return this.powered;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OilPumpBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean dirty = false;

        // 1. 电池槽持续充能
        ItemStack battery = be.items.get(SLOT_BATTERY);
        if (!battery.isEmpty() && be.energyStorage.getEnergyStored() < be.energyStorage.getMaxEnergyStored()) {
            if (BatteryItem.drainIntoMachine(battery, be.energyStorage, BATTERY_TRANSFER_PER_TICK) > 0) {
                dirty = true;
            }
        }

        // 2. 将实际原油推入任意邻接流体接口；输入侧需由管道扳手设为输入。
        if (!be.fluidTank.isEmpty()) {
            for (Direction direction : Direction.values()) {
                IFluidHandler target = level.getCapability(
                        net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                        pos.relative(direction), direction.getOpposite());
                if (target != null) {
                    FluidUtil.tryFluidTransfer(target, be.fluidTank, FLUID_OUTPUT_PER_TICK, true);
                }
            }
        }

        ChunkPos chunkPos = new ChunkPos(pos);
        if (!serverLevel.hasChunk(chunkPos.x, chunkPos.z)) {
            if (dirty) be.setChanged();
            return;
        }

        LevelChunk chunk = serverLevel.getChunk(chunkPos.x, chunkPos.z);
        OilField field = chunk.getData(RealIndustry.OIL_FIELD);

        if (!field.scanned() || field.capacity() == 0) {
            field = OilField.scan(chunk);
            chunk.setData(RealIndustry.OIL_FIELD.get(), field);
        }

        // 3. 内置储罐满后不再抽油，也不再消耗抽采电力；外接管道/容器持续输出后会自动恢复。
        boolean poweredNow = false;
        if (field.hasOil() && be.fluidTank.getSpace() > 0
                && be.energyStorage.consumeInternal(FE_PER_TICK)) {
            poweredNow = true;
            dirty = true;
            if (++be.ticks >= TICK_INTERVAL) {
                be.ticks = 0;
                int amount = Math.min(OilField.PUMP_PER_SECOND / 2,
                        Math.min(field.remaining(), be.fluidTank.getSpace()));
                int produced = be.fluidTank.fill(
                        new FluidStack(ModFluids.CRUDE_OIL.get(), amount), IFluidHandler.FluidAction.EXECUTE);
                if (produced > 0) {
                    int next = field.remaining() - produced;
                    chunk.setData(RealIndustry.OIL_FIELD.get(), field.withRemaining(next));
                    dirty = true;
                    if (next <= 0) {
                        OilField.deplete(serverLevel, chunk);
                    }
                }
            }
        } else {
            be.ticks = 0;
        }

        if (be.powered != poweredNow) {
            be.powered = poweredNow;
            dirty = true;
        }
        if (dirty) {
            be.setChanged();
        }
    }

    /** 读取所在区块的油田数据，区块未加载时返回空值。 */
    public OilField oilField() {
        if (this.level == null) {
            return OilField.EMPTY;
        }
        ChunkPos chunkPos = new ChunkPos(this.worldPosition);
        if (!this.level.hasChunk(chunkPos.x, chunkPos.z)) {
            return OilField.EMPTY;
        }
        return this.level.getChunk(chunkPos.x, chunkPos.z).getData(RealIndustry.OIL_FIELD);
    }

    public ChunkPos chunkPos() {
        return new ChunkPos(this.worldPosition);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.realindustry.oil_pump");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new OilPumpMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putInt("Energy", this.energyStorage.getEnergyStored());
        tag.putInt("Ticks", this.ticks);
        CompoundTag oilTag = new CompoundTag();
        this.fluidTank.writeToNBT(registries, oilTag);
        tag.put("OilTank", oilTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
        this.energyStorage.setEnergyDirect(tag.getInt("Energy"));
        this.ticks = tag.getInt("Ticks");
        if (tag.contains("OilTank")) {
            this.fluidTank.readFromNBT(registries, tag.getCompound("OilTank"));
        }
    }

    // --- Container (电池槽) ---

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        return this.items.get(SLOT_BATTERY).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(this.items, slot, amount);
        if (!res.isEmpty()) this.setChanged();
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        stack.limitSize(this.getMaxStackSize(stack));
        this.setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_BATTERY && BatteryItem.isDischargeableBattery(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.level != null
                && this.level.getBlockEntity(this.worldPosition) == this
                && player.distanceToSqr(
                        this.worldPosition.getX() + 0.5D,
                        this.worldPosition.getY() + 0.5D,
                        this.worldPosition.getZ() + 0.5D
                ) <= 64.0D;
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.setChanged();
    }
}
