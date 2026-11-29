package df.block;

import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/** 30,000,000 mB 通用流体储罐；正面仅输入，背面仅输出并主动向邻接接口送液。 */
public class IndustrialTankBlockEntity extends BlockEntity implements MenuProvider {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final int CAPACITY = 30_000_000;
    public static final int OUTPUT_PER_OPERATION = 250;

    private int lastSyncedBucketStep = -1;

    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
            syncVisualFluidIfNeeded();
        }
    };
    private final IFluidHandler inputHandler = new InputHandler();
    private final IFluidHandler outputHandler = new OutputHandler();
    /** 已填充占位方块时的朝向；朝向被扳手改变时需要重排体积。 */
    private Direction partsFacing;

    public IndustrialTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INDUSTRIAL_TANK_BE.get(), pos, state);
    }

    public FluidTank getTank() {
        return this.tank;
    }

    @Nullable
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        if (side == null) {
            return this.tank;
        }
        Direction facing = getBlockState().getValue(IndustrialTankBlock.FACING);
        if (side == facing) {
            return this.inputHandler;
        }
        return side == facing.getOpposite() ? this.outputHandler : null;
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
        if (this.tank.isEmpty() || level.getGameTime() % 5 != 0) {
            return;
        }
        Direction output = state.getValue(IndustrialTankBlock.FACING).getOpposite();
        // 接口位于 3 格厚度体积的外表面：锚点向外数第 2 格才是罐体外的真实邻居
        IFluidHandler target = level.getCapability(
                net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                pos.relative(output, 2), output.getOpposite());
        if (target != null) {
            FluidUtil.tryFluidTransfer(target, this.tank, OUTPUT_PER_OPERATION, true);
        }
    }

    /**
     * 保证 5×3×3 体积内的占位方块与当前朝向一致。
     * 首次加载（旧存档里已经放好的储罐）和扳手旋转后都会在这里补齐，避免出现可以走进罐体的空腔。
     */
    private void ensureParts(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(IndustrialTankBlock.FACING);
        boolean facingChanged = this.partsFacing != facing;
        // 朝向未变时每 5 秒做一次轻量校验，补齐被生物占住而暂缓填充的格子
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
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("FluidTank")) {
            this.tank.readFromNBT(registries, tag.getCompound("FluidTank"));
        } else {
            this.tank.setFluid(FluidStack.EMPTY);
        }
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
