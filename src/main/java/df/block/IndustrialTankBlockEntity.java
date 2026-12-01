package df.block;

import df.io.TankPortConfig;
import df.io.TankPortMode;
import df.io.TankPortSlot;
import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 30,000,000 mB 通用卧式工业储罐方块实体：
 * - 6 个可独立自定义的物理流体接口（前左、前右、后左、后右、顶部、底部），支持禁用 / 输入 / 输出 + 自动排液开关；
 * - 界面内置双容器槽：右上加注口（含液容器倒入储罐）、右下输出口（空桶/容器从储罐灌装接液），彼此单向零死循环。
 */
public class IndustrialTankBlockEntity extends BlockEntity implements MenuProvider {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final int CAPACITY = 30_000_000;
    public static final int OUTPUT_PER_OPERATION = 1000;
    public static final int SLOT_FILL = 0;
    public static final int SLOT_DRAIN = 1;

    private int lastSyncedBucketStep = -1;

    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
            syncVisualFluidIfNeeded();
        }
    };

    private final ItemStackHandler containerSlots = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot) {
            // 加注口与输出口均限制单格 1 个容器，避免 16 个空桶堆叠时原地变满桶冲突
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.isEmpty() || FluidUtil.getFluidHandler(stack).isEmpty()) {
                return false;
            }
            if (slot == SLOT_FILL) {
                return FluidUtil.getFluidContained(stack).map(f -> !f.isEmpty()).orElse(false);
            }
            // 输出口仅接收可装液的空容器或未满流体容器
            return FluidUtil.getFluidContained(stack).map(FluidStack::isEmpty).orElse(true)
                    || canAcceptMoreFluid(stack);
        }
    };

    private final TankPortConfig portConfig = new TankPortConfig();
    private final IFluidHandler inputHandler = new InputHandler();
    private final IFluidHandler outputHandler = new OutputHandler();
    /** 已填充占位方块时的朝向；朝向被扳手改变时需要重排体积。 */
    private Direction partsFacing;

    public IndustrialTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INDUSTRIAL_TANK_BE.get(), pos, state);
    }

    private static boolean canAcceptMoreFluid(ItemStack stack) {
        return FluidUtil.getFluidHandler(stack.copyWithCount(1)).map(handler -> {
            for (int i = 0; i < handler.getTanks(); i++) {
                if (handler.getFluidInTank(i).getAmount() < handler.getTankCapacity(i)) {
                    return true;
                }
            }
            return false;
        }).orElse(false);
    }

    public FluidTank getTank() {
        return this.tank;
    }

    public ItemStackHandler getContainerSlots() {
        return this.containerSlots;
    }

    public TankPortConfig getPortConfig() {
        return this.portConfig;
    }

    public void dropContainerItems(Level level, BlockPos pos) {
        for (int i = 0; i < this.containerSlots.getSlots(); i++) {
            ItemStack stack = this.containerSlots.getStackInSlot(i);
            if (!stack.isEmpty()) {
                this.containerSlots.setStackInSlot(i, ItemStack.EMPTY);
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            }
        }
    }

    /** 处理来自储罐 GUI 接口管理面板的按钮点击，即时同步客户端模型与周边管道连通性。 */
    public boolean handlePortConfigButton(int buttonId) {
        if (!this.portConfig.applyMenuButton(buttonId)) {
            return false;
        }
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            Direction facing = state.getValue(IndustrialTankBlock.FACING);
            for (TankPortSlot slot : TankPortSlot.values()) {
                BlockPos portPos = slot.blockPos(this.worldPosition, facing);
                this.level.invalidateCapabilities(portPos);
                BlockState portState = this.level.getBlockState(portPos);
                this.level.updateNeighborsAt(portPos, portState.getBlock());
            }
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
        return true;
    }

    /** 兼容无位置调用：仅在主控格底面按 BOTTOM 接口判定，null 仍返回完整储罐。 */
    @Nullable
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        return getFluidHandlerForPart(this.worldPosition, side);
    }

    /** 6 接口精确坐标流体 Capability 路由（供主控格与 44 格占位方块共同使用）。 */
    @Nullable
    public IFluidHandler getFluidHandlerForPart(BlockPos queryPos, @Nullable Direction side) {
        if (side == null) {
            return this.tank;
        }
        Direction facing = getBlockState().getValue(IndustrialTankBlock.FACING);
        TankPortSlot slot = TankPortSlot.match(this.worldPosition, facing, queryPos, side);
        if (slot == null) {
            return null;
        }
        return switch (this.portConfig.getMode(slot)) {
            case INPUT -> this.inputHandler;
            case OUTPUT -> this.outputHandler;
            case NONE -> null;
        };
    }

    /** 客户端/服务端通用判定：指定格与外露面是否为该储罐处于开启状态的 6 个流体接口之一（供管道精确吸附）。 */
    public static boolean isOpenPortAt(BlockGetter level, BlockPos partPos, Direction sideOnTank) {
        BlockState state = level.getBlockState(partPos);
        BlockPos controllerPos = null;
        if (state.is(ModBlocks.INDUSTRIAL_TANK.get())) {
            controllerPos = partPos;
        } else if (state.is(ModBlocks.INDUSTRIAL_TANK_PART.get())) {
            controllerPos = IndustrialTankPartBlock.findController(level, partPos);
        }
        if (controllerPos == null) {
            return false;
        }
        BlockState ctrlState = level.getBlockState(controllerPos);
        if (!ctrlState.is(ModBlocks.INDUSTRIAL_TANK.get())) {
            return false;
        }
        Direction facing = ctrlState.getValue(IndustrialTankBlock.FACING);
        TankPortSlot slot = TankPortSlot.match(controllerPos, facing, partPos, sideOnTank);
        if (slot == null) {
            return false;
        }
        if (level.getBlockEntity(controllerPos) instanceof IndustrialTankBlockEntity tankBe) {
            return tankBe.portConfig.getMode(slot) != TankPortMode.NONE;
        }
        return true;
    }

    public static <T extends BlockEntity> BlockEntityTicker<T> ticker() {
        return (level, pos, state, be) -> {
            if (!level.isClientSide && be instanceof IndustrialTankBlockEntity tank) {
                tank.serverTick(level, pos, state);
            }
        };
    }

    private void serverTick(Level level, BlockPos pos, BlockState state) {
        this.ensureParts(level, pos, state);

        // 1. 处理界面右上加注口 & 右下输出口容器自动装卸（每 4 tick）
        if (level.getGameTime() % 4 == 0) {
            processContainerSlots();
        }

        // 2. 开启自动排液时，所有设为 OUTPUT 的接口每 5 tick 主动向外部邻接流体设备/管道送液
        if (!this.portConfig.isAutoEject() || this.tank.isEmpty() || level.getGameTime() % 5 != 0) {
            return;
        }
        Direction facing = state.getValue(IndustrialTankBlock.FACING);
        for (TankPortSlot slot : TankPortSlot.values()) {
            if (this.tank.isEmpty()) {
                break;
            }
            if (this.portConfig.getMode(slot) != TankPortMode.OUTPUT) {
                continue;
            }
            Direction outward = slot.outwardDirection(facing);
            BlockPos neighborPos = slot.externalNeighborPos(pos, facing);
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, outward.getOpposite());
            if (target != null && target != this.tank) {
                FluidUtil.tryFluidTransfer(target, this.tank, OUTPUT_PER_OPERATION, true);
            }
        }
    }

    private void processContainerSlots() {
        // 加注口：将容器内流体倒入储罐，返回空容器留在原槽
        ItemStack fillStack = this.containerSlots.getStackInSlot(SLOT_FILL);
        if (!fillStack.isEmpty() && this.tank.getSpace() > 0) {
            FluidActionResult emptied = FluidUtil.tryEmptyContainer(fillStack, this.tank, 1000, null, true);
            if (emptied.isSuccess()) {
                this.containerSlots.setStackInSlot(SLOT_FILL, emptied.getResult());
            }
        }

        // 输出口：从储罐抽取流体灌入空容器/未满容器，返回装满容器留在原槽
        ItemStack drainStack = this.containerSlots.getStackInSlot(SLOT_DRAIN);
        if (!drainStack.isEmpty() && !this.tank.isEmpty()) {
            FluidActionResult filled = FluidUtil.tryFillContainer(drainStack, this.tank, 1000, null, true);
            if (filled.isSuccess()) {
                this.containerSlots.setStackInSlot(SLOT_DRAIN, filled.getResult());
            }
        }
    }

    private void ensureParts(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(IndustrialTankBlock.FACING);
        boolean facingChanged = this.partsFacing != facing;
        if (!facingChanged && level.getGameTime() % 100 != 0) {
            return;
        }
        if (facingChanged && this.partsFacing != null) {
            IndustrialTankPartBlock.clear(level, pos, state.setValue(IndustrialTankBlock.FACING, this.partsFacing));
        }
        int placed = IndustrialTankPartBlock.fill(level, pos, state);
        if (placed > 0) {
            LOGGER.info("储罐 {} 补齐 {} 格结构方块（朝向 {}）", pos, placed, facing);
        }
        this.partsFacing = facing;
        if (facingChanged) {
            for (TankPortSlot slot : TankPortSlot.values()) {
                BlockPos portPos = slot.blockPos(pos, facing);
                level.invalidateCapabilities(portPos);
                level.updateNeighborsAt(portPos, level.getBlockState(portPos).getBlock());
            }
        }
    }

    private void syncVisualFluidIfNeeded() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        int step = this.tank.isEmpty() ? 0 : Math.max(1, (int) ((long) this.tank.getFluidAmount() * 100L / CAPACITY));
        if (step != this.lastSyncedBucketStep) {
            this.lastSyncedBucketStep = step;
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag fluid = new CompoundTag();
        this.tank.writeToNBT(registries, fluid);
        tag.put("FluidTank", fluid);
        tag.put("ContainerSlots", this.containerSlots.serializeNBT(registries));
        this.portConfig.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("FluidTank")) {
            this.tank.readFromNBT(registries, tag.getCompound("FluidTank"));
        } else {
            this.tank.setFluid(FluidStack.EMPTY);
        }
        if (tag.contains("ContainerSlots")) {
            this.containerSlots.deserializeNBT(registries, tag.getCompound("ContainerSlots"));
        }
        this.portConfig.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        super.onDataPacket(net, pkt, registries);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.realindustry.industrial_tank");
    }

    public boolean stillValid(Player player) {
        return this.level != null
                && this.level.getBlockEntity(this.worldPosition) == this
                && player.distanceToSqr(this.worldPosition.getX() + 0.5D,
                        this.worldPosition.getY() + 0.5D, this.worldPosition.getZ() + 0.5D) <= 144.0D;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new df.IndustrialTankMenu(containerId, inventory, this);
    }

    private final class InputHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return IndustrialTankBlockEntity.this.tank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return IndustrialTankBlockEntity.this.tank.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    private final class OutputHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return IndustrialTankBlockEntity.this.tank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return IndustrialTankBlockEntity.this.tank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return IndustrialTankBlockEntity.this.tank.drain(maxDrain, action);
        }
    }
}
