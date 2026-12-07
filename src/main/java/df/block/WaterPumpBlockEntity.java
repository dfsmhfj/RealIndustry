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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
 * - 内置 10,000 FE 能量缓存 + 1 格电池槽（4 FE/t 低功耗）；
 * - 内置 20,000 mB 水箱，严格区分「无限水源」与「有限水源」：
 *   - 被抽的水源方块水平四邻至少存在 2 格相邻水源时判定为无限水，可持续高速无限抽取（2,500 mB / 5t = 10 B/s）且不消耗水源；
 *   - 否则判定为有限水，按 250 mB / 5t（1 B/s）抽取，每抽满 1,000 mB 即抽干该格水源方块（含水方块仅排空水属性），直至整坑抽干停机；
 * - 自动向顶面及四侧面紧邻的管道/储罐/洗矿机推水，同时暴露只出不进的 FluidHandler 供管道抽取。
 */
public class WaterPumpBlockEntity extends BlockEntity implements Container, MenuProvider {

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_COUNT = 1;
    public static final int MAX_ENERGY = 10_000;
    public static final int MAX_RECEIVE = 200;
    public static final int BATTERY_TRANSFER_PER_TICK = 100;
    public static final int FE_PER_TICK = 4;
    public static final int FLUID_CAPACITY = 20_000;
    public static final int PUMP_INTERVAL = 5;
    public static final int PUMP_AMOUNT = 2_500;        // 无限水速率：2,500 mB / 5t = 10,000 mB/s = 10 B/s
    public static final int FINITE_PUMP_STEP = 250;     // 有限水速率：250 mB / 5t = 1 B/s，抽满 1,000 mB（1 秒）即抽干该格水源
    public static final int WATER_BLOCK_VOLUME = 1_000; // 每格有限水源严格产出 1,000 mB

    public static final int SOURCE_NONE = 0;
    public static final int SOURCE_FINITE = 1;
    public static final int SOURCE_INFINITE = 2;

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
    private int waterSourceState = SOURCE_NONE;
    @Nullable
    private BlockPos finiteTargetPos = null;
    private int finiteExtractedMb = 0;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energyStorage.getEnergyStored();
                case 1 -> energyStorage.getMaxEnergyStored();
                case 2 -> fluidTank.getFluidAmount();
                case 3 -> running ? 1 : 0;
                case 4 -> waterSourceState;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energyStorage.setEnergyDirect(value);
                case 2 -> fluidTank.setFluid(value > 0 ? new FluidStack(Fluids.WATER, value) : FluidStack.EMPTY);
                case 3 -> running = (value != 0);
                case 4 -> waterSourceState = value;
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

        // 2. 每 5 tick 探测目标水源、判定无限水/有限水、执行抽水与推水
        if (Math.floorMod(level.getGameTime() + pos.asLong(), PUMP_INTERVAL) == 0) {
            BlockPos targetPos = findPumpTarget(level, pos);
            int sourceState = SOURCE_NONE;
            if (targetPos != null) {
                sourceState = isInfiniteWater(level, targetPos) ? SOURCE_INFINITE : SOURCE_FINITE;
            }
            be.waterSourceState = sourceState;

            if (sourceState != SOURCE_FINITE) {
                if (be.finiteExtractedMb != 0 || be.finiteTargetPos != null) {
                    be.finiteExtractedMb = 0;
                    be.finiteTargetPos = null;
                    dirty = true;
                }
            } else if (!targetPos.equals(be.finiteTargetPos)) {
                be.finiteTargetPos = targetPos.immutable();
                be.finiteExtractedMb = 0;
                dirty = true;
            }

            boolean nowRunning = false;
            if (targetPos != null && be.fluidTank.getSpace() > 0) {
                int feCost = FE_PER_TICK * PUMP_INTERVAL;
                if (be.energyStorage.consumeInternal(feCost)) {
                    if (sourceState == SOURCE_INFINITE) {
                        int fillAmt = Math.min(PUMP_AMOUNT, be.fluidTank.getSpace());
                        be.fluidTank.fill(new FluidStack(Fluids.WATER, fillAmt), IFluidHandler.FluidAction.EXECUTE);
                        nowRunning = true;
                        dirty = true;
                    } else {
                        int remainingInBlock = Math.max(0, WATER_BLOCK_VOLUME - be.finiteExtractedMb);
                        int fillAmt = Math.min(Math.min(FINITE_PUMP_STEP, remainingInBlock), be.fluidTank.getSpace());
                        if (fillAmt > 0) {
                            int filled = be.fluidTank.fill(new FluidStack(Fluids.WATER, fillAmt), IFluidHandler.FluidAction.EXECUTE);
                            be.finiteExtractedMb += filled;
                            nowRunning = filled > 0;
                            dirty = true;
                        }
                        if (be.finiteExtractedMb >= WATER_BLOCK_VOLUME) {
                            drainSourceBlock(level, targetPos);
                            be.finiteExtractedMb = 0;
                            be.finiteTargetPos = null;
                            // 抽干后立刻复检剩余水源状态，避免 GUI 短暂误报
                            BlockPos nextTarget = findPumpTarget(level, pos);
                            be.waterSourceState = nextTarget == null
                                    ? SOURCE_NONE
                                    : (isInfiniteWater(level, nextTarget) ? SOURCE_INFINITE : SOURCE_FINITE);
                            dirty = true;
                        }
                    }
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

    /**
     * 定位当前抽水目标水源格：
     * 1) 优先正下方；2) 其次水泵四周水平相邻格；3) 若正下方敞开（空气或流动水），再顺着下方小水洼吸取紧邻的残余水源。
     */
    @Nullable
    private static BlockPos findPumpTarget(Level level, BlockPos pumpPos) {
        BlockPos below = pumpPos.below();
        if (isWaterSource(level.getFluidState(below))) {
            return below;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos side = pumpPos.relative(dir);
            if (isWaterSource(level.getFluidState(side))) {
                return side;
            }
        }
        // 正下方若为空气或非实心水流（例如刚抽干第 1 格有限水），允许顺着脚下水坑继续抽干紧邻 1 格的残余水源
        BlockState belowState = level.getBlockState(below);
        if (belowState.isAir() || belowState.getFluidState().getType() == Fluids.FLOWING_WATER) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos pitNeighbor = below.relative(dir);
                if (isWaterSource(level.getFluidState(pitNeighbor))) {
                    return pitNeighbor;
                }
            }
        }
        return null;
    }

    /**
     * 无限水核心判定：被抽水源方块的四个水平相邻格中，至少有 2 个相邻完整水源方块（如 2×2、1×3 中格、河湖海洋）。
     */
    public static boolean isInfiniteWater(Level level, BlockPos targetPos) {
        int adjacentSources = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (isWaterSource(level.getFluidState(targetPos.relative(dir)))) {
                adjacentSources++;
                if (adjacentSources >= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 抽干单个有限水源方块（兼容含水方块，仅排空水而不破坏台阶/栅栏等建筑）。 */
    private static void drainSourceBlock(Level level, BlockPos targetPos) {
        BlockState state = level.getBlockState(targetPos);
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) {
            level.setBlock(targetPos, state.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
            level.playSound(null, targetPos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.55F, 1.05F);
        } else if (isWaterSource(state.getFluidState())) {
            level.setBlock(targetPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, targetPos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.55F, 1.05F);
        }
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
        tag.putInt("FiniteExtractedMb", this.finiteExtractedMb);
        if (this.finiteTargetPos != null) {
            tag.putLong("FiniteTargetPos", this.finiteTargetPos.asLong());
        }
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
        this.finiteExtractedMb = Math.max(0, tag.getInt("FiniteExtractedMb"));
        this.finiteTargetPos = tag.contains("FiniteTargetPos") ? BlockPos.of(tag.getLong("FiniteTargetPos")) : null;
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
