package df.block;

import df.registry.ModBlocks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * 工业管道的 1,000 mB 局部缓存和逐面流体模式。
 * 输入面会从邻接容器主动抽入，输出面会向邻接容器主动推出；
 * 相邻管道按液量差自动均衡，形成无需中心控制器的分布式管网。
 */
public class IndustrialPipeBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1000;
    public static final int TRANSFER_PER_OPERATION = 250;
    public static final int TRANSFER_INTERVAL = 5;

    private final Map<Direction, PipeMode> modes = new EnumMap<>(Direction.class);
    private final Map<Direction, IFluidHandler> sidedHandlers = new EnumMap<>(Direction.class);
    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    public IndustrialPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INDUSTRIAL_PIPE_BE.get(), pos, state);
        for (Direction direction : Direction.values()) {
            modes.put(direction, PipeMode.NONE);
            sidedHandlers.put(direction, new SidedFluidHandler(direction));
        }
    }

    public PipeMode getMode(Direction direction) {
        return modes.getOrDefault(direction, PipeMode.NONE);
    }

    public PipeMode cycleMode(Direction direction) {
        PipeMode next = getMode(direction).next();
        modes.put(direction, next);
        setChanged();
        if (this.level != null) {
            this.level.invalidateCapabilities(this.worldPosition);
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return next;
    }

    @Nullable
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        if (side == null) {
            return this.tank;
        }
        return getMode(side) == PipeMode.NONE ? null : this.sidedHandlers.get(side);
    }

    public FluidTank getTank() {
        return this.tank;
    }

    public static <T extends BlockEntity> BlockEntityTicker<T> ticker() {
        return (level, pos, state, be) -> {
            if (!level.isClientSide && be instanceof IndustrialPipeBlockEntity pipe) {
                pipe.serverTick(level, pos);
            }
        };
    }

    private void serverTick(Level level, BlockPos pos) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), TRANSFER_INTERVAL) != 0) {
            return;
        }

        // 输入：从邻接储罐或机器抽入当前管道。
        for (Direction direction : Direction.values()) {
            if (getMode(direction) != PipeMode.INPUT || this.tank.getSpace() <= 0) {
                continue;
            }
            IFluidHandler source = level.getCapability(
                    Capabilities.FluidHandler.BLOCK, pos.relative(direction), direction.getOpposite());
            if (source != null && source != this.tank) {
                FluidUtil.tryFluidTransfer(this.tank, source,
                        Math.min(TRANSFER_PER_OPERATION, this.tank.getSpace()), true);
            }
        }

        // 管网：将液体从液量较高的管道送向较低的相邻管道。
        for (Direction direction : Direction.values()) {
            if (!(level.getBlockEntity(pos.relative(direction)) instanceof IndustrialPipeBlockEntity neighbor)) {
                continue;
            }
            int difference = this.tank.getFluidAmount() - neighbor.tank.getFluidAmount();
            if (difference <= 1) {
                continue;
            }
            FluidStack current = this.tank.getFluid();
            FluidStack other = neighbor.tank.getFluid();
            if (!other.isEmpty() && !FluidStack.isSameFluidSameComponents(current, other)) {
                continue;
            }
            int amount = Math.min(TRANSFER_PER_OPERATION, difference / 2);
            FluidUtil.tryFluidTransfer(neighbor.tank, this.tank, amount, true);
        }

        // 输出：向邻接储罐或机器推出。
        for (Direction direction : Direction.values()) {
            if (getMode(direction) != PipeMode.OUTPUT || this.tank.isEmpty()) {
                continue;
            }
            IFluidHandler target = level.getCapability(
                    Capabilities.FluidHandler.BLOCK, pos.relative(direction), direction.getOpposite());
            if (target != null && target != this.tank) {
                FluidUtil.tryFluidTransfer(target, this.tank, TRANSFER_PER_OPERATION, true);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        this.tank.writeToNBT(registries, tag);
        for (Direction direction : Direction.values()) {
            tag.putInt("Mode_" + direction.getSerializedName(), getMode(direction).ordinal());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tank.readFromNBT(registries, tag);
        for (Direction direction : Direction.values()) {
            modes.put(direction, PipeMode.byId(tag.getInt("Mode_" + direction.getSerializedName())));
        }
    }

    private final class SidedFluidHandler implements IFluidHandler {
        private final Direction side;

        private SidedFluidHandler(Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return IndustrialPipeBlockEntity.this.tank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return IndustrialPipeBlockEntity.this.tank.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return getMode(this.side) == PipeMode.INPUT
                    ? IndustrialPipeBlockEntity.this.tank.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return getMode(this.side) == PipeMode.OUTPUT
                    ? IndustrialPipeBlockEntity.this.tank.drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return getMode(this.side) == PipeMode.OUTPUT
                    ? IndustrialPipeBlockEntity.this.tank.drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }
}
