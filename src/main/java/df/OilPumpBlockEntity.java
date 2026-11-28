package df;

import df.item.BatteryItem;
import net.minecraft.core.BlockPos;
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
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * 电动工业抽油机方块实体：
 * - 内置 10,000 FE 能量缓存（对外暴露 Capabilities.EnergyStorage.BLOCK）与 1 格电池插槽；
 * - 区块内仍有原油储量且电力充足（5 FE/t）时持续抽取原油，断电自动停机。
 */
public class OilPumpBlockEntity extends BlockEntity implements Container, MenuProvider {

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_COUNT = 1;
    public static final int MAX_ENERGY = 10_000;
    public static final int MAX_RECEIVE = 200;
    public static final int BATTERY_TRANSFER_PER_TICK = 100;
    public static final int FE_PER_TICK = 5;

    private static final int TICK_INTERVAL = 10;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final PumpEnergyStorage energyStorage = new PumpEnergyStorage(MAX_ENERGY, MAX_RECEIVE);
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

        if (field.hasOil()) {
            if (be.energyStorage.consumeInternal(FE_PER_TICK)) {
                be.powered = true;
                dirty = true;
                if (++be.ticks % TICK_INTERVAL == 0) {
                    int next = field.remaining() - OilField.PUMP_PER_SECOND / 2;
                    chunk.setData(RealIndustry.OIL_FIELD.get(), field.withRemaining(next));
                    if (next <= 0) {
                        OilField.deplete(serverLevel, chunk);
                    }
                }
            } else {
                be.powered = false;
            }
        } else {
            be.powered = false;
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
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
        this.energyStorage.setEnergyDirect(tag.getInt("Energy"));
        this.ticks = tag.getInt("Ticks");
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
