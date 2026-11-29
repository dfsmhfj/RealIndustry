package df.block;

import df.WaterPumpMenu;
import df.item.BatteryItem;
import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * 电动工业抽水泵方块实体：
 * - 内置 10,000 FE 能量缓存 + 1 格电池槽（4 FE/t 低功耗，1 KFE 电池可稳定抽水 50 桶）；
 * - 内置 8,000 mB 水箱，每 5 tick 从正下方或水平邻接水源抽取 500 mB 水（2,000 mB/s，不破坏水源）；
 * - 自动向顶面及四侧面紧邻的管道/储罐/洗矿机推水，同时暴露只出不进的 FluidHandler 供 MEK 抽取管道吸取。
 */
public class WaterPumpBlockEntity extends BlockEntity implements Container, MenuProvider {

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_COUNT = 1;
    public static final int MAX_ENERGY = 10_000;
    public static final int MAX_RECEIVE = 200;
    public static final int BATTERY_TRANSFER_PER_TICK = 100;
    public static final int FE_PER_TICK = 4;
    public static final int FLUID_CAPACITY = 8_000;
    public static final int PUMP_INTERVAL = 5;
    public static final int PUMP_AMOUNT = 500; // 500 mB / 5t = 2,000 mB/s

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final PumpEnergyStorage energyStorage = new PumpEnergyStorage(MAX_ENERGY, MAX_RECEIVE);
    private final FluidTank fluidTank = new FluidTank(FLUID_CAPACITY, stack -> stack.is(Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler outputHandler = new OutputFluidHandler();
    private boolean running = false;
    private boolean hasWaterSource = false;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energyStorage.getEnergyStored();
                case 1 -> energyStorage.getMaxEnergyStored();
                case 2 -> fluidTank.getFluidAmount();
                case 3 -> running ? 1 : 0;
                case 4 -> hasWaterSource ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energyStorage.setEnergyDirect(value);
                case 2 -> fluidTank.setFluid(value > 0 ? new FluidStack(Fluids.WATER, value) : FluidStack.EMPTY);
                case 3 -> running = (value != 0);
                case 4 -> hasWaterSource = (value != 0);
            }
        }

        @Override
        public int getCount() {
            return 5;
        }
    };

    private final class PumpEnergyStorage extends EnergyStorage {
        PumpEnergyStorage(int capacity, int maxReceive) {
            super(capacity, maxReceive, 0);
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int r = super.receiveEnergy(toReceive, simulate);
            if (r > 0 && !simulate) setChanged();
            return r;
        }

        boolean consumeInternal(int amount) {
            if (this.energy < amount) return false;
            this.energy -= amount;
            return true;
        }

        void setEnergyDirect(int value) {
            this.energy = Math.max(0, Math.min(this.capacity, value));
        }
    }

    public WaterPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WATER_PUMP_BE.get(), pos, state);
    }

    public IEnergyStorage getEnergyStorage() {
        return this.energyStorage;
    }

    public IFluidHandler getOutputFluidHandler() {
        return this.outputHandler;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WaterPumpBlockEntity be) {
        boolean dirty = false;

        // 1. 电池槽自动充能
        ItemStack battery = be.items.get(SLOT_BATTERY);
        if (!battery.isEmpty() && be.energyStorage.getEnergyStored() < be.energyStorage.getMaxEnergyStored()) {
            if (BatteryItem.drainIntoMachine(battery, be.energyStorage, BATTERY_TRANSFER_PER_TICK) > 0) {
                dirty = true;
            }
        }

        // 2. 每 5 tick 探测水源、抽水与向外自动推水
        if (Math.floorMod(level.getGameTime() + pos.asLong(), PUMP_INTERVAL) == 0) {
            boolean foundWater = detectWaterSource(level, pos);
            be.hasWaterSource = foundWater;

            boolean nowRunning = false;
            if (foundWater && be.fluidTank.getSpace() > 0) {
                int feCost = FE_PER_TICK * PUMP_INTERVAL;
                if (be.energyStorage.consumeInternal(feCost)) {
                    int fillAmt = Math.min(PUMP_AMOUNT, be.fluidTank.getSpace());
                    be.fluidTank.fill(new FluidStack(Fluids.WATER, fillAmt), IFluidHandler.FluidAction.EXECUTE);
                    nowRunning = true;
                    dirty = true;
                }
            }
            be.running = nowRunning;

            if (state.getValue(WaterPumpBlock.LIT) != nowRunning) {
                level.setBlock(pos, state.setValue(WaterPumpBlock.LIT, nowRunning), Block.UPDATE_ALL);
                dirty = true;
            }

            // 主动向顶面与四个水平侧面推水（若相邻管道被手动断开 NONE 则其 Capability 为 null，自动跳过）
            if (!be.fluidTank.isEmpty()) {
                for (Direction dir : new Direction[]{Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
                    IFluidHandler target = level.getCapability(
                            Capabilities.FluidHandler.BLOCK, pos.relative(dir), dir.getOpposite());
                    if (target != null && target != be.outputHandler) {
                        FluidUtil.tryFluidTransfer(target, be.fluidTank, PUMP_AMOUNT, true);
                    }
                }
            }
        }

        if (dirty) {
            be.setChanged();
        }
    }

    private static boolean detectWaterSource(Level level, BlockPos pos) {
        if (isWaterSource(level.getFluidState(pos.below()))) {
            return true;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (isWaterSource(level.getFluidState(pos.relative(dir)))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWaterSource(FluidState fs) {
        return fs.isSource() && fs.getType() == Fluids.WATER;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putInt("Energy", this.energyStorage.getEnergyStored());
        CompoundTag fluidTag = new CompoundTag();
        this.fluidTank.writeToNBT(registries, fluidTag);
        tag.put("WaterTank", fluidTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
        this.energyStorage.setEnergyDirect(tag.getInt("Energy"));
        if (tag.contains("WaterTank")) {
            this.fluidTank.readFromNBT(registries, tag.getCompound("WaterTank"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.realindustry.water_pump");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new WaterPumpMenu(containerId, playerInventory, this, this.dataAccess);
    }

    // --- Container ---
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
        if (!res.isEmpty()) setChanged();
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_BATTERY && BatteryItem.isDischargeableBattery(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.level != null
                && this.level.getBlockEntity(this.worldPosition) == this
                && player.distanceToSqr(this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        this.items.clear();
        setChanged();
    }

    /** 只出不进的抽水泵流体接口（允许管道抽取与空桶接水，阻止外部倒灌其他液体）。 */
    private final class OutputFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return WaterPumpBlockEntity.this.fluidTank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return FLUID_CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(Fluids.WATER);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return WaterPumpBlockEntity.this.fluidTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return WaterPumpBlockEntity.this.fluidTank.drain(maxDrain, action);
        }
    }
}
