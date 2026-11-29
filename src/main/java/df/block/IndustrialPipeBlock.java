package df.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/**
 * 3D 六向自动连接工业流体管道（铁管 / 青铜管 / 钢管），采用 Mekanism 机械管道交互规范：
 * - 右键管道与物体的连接处：循环切换 抽取（连接处变大为 10×10）/ 注入（连接处变小为 4×4）/ 不连接（删除连接处）；
 * - 右键管道中心朝向已断开物体或管道的侧面：重新建立连接；
 * - 碰撞箱实时匹配当前连接尺寸（普通 6×6 / 抽取 10×10 / 注入 4×4 / 断开隐藏）。
 */
public class IndustrialPipeBlock extends Block implements EntityBlock {

    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    public static final BooleanProperty UP = PipeBlock.UP;
    public static final BooleanProperty DOWN = PipeBlock.DOWN;
    public static final BooleanProperty JUNCTION = BooleanProperty.create("junction");

    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape CORE_JUNCTION = Block.box(4, 4, 4, 12, 12, 12);

    // 普通连接臂 (6×6)
    private static final VoxelShape[] ARM_NORMAL = {
            Block.box(5, 0, 5, 11, 5, 11),   // DOWN
            Block.box(5, 11, 5, 11, 16, 11), // UP
            Block.box(5, 5, 0, 11, 11, 5),   // NORTH
            Block.box(5, 5, 11, 11, 11, 16), // SOUTH
            Block.box(0, 5, 5, 5, 11, 11),   // WEST
            Block.box(11, 5, 5, 16, 11, 11)  // EAST
    };

    // 抽取大接头 (10×10 外端 + 6×6 颈段)
    private static final VoxelShape[] ARM_PULL = {
            Shapes.or(Block.box(3, 0, 3, 13, 3, 13), Block.box(5, 3, 5, 11, 5, 11)),     // DOWN
            Shapes.or(Block.box(3, 13, 3, 13, 16, 13), Block.box(5, 11, 5, 11, 13, 11)), // UP
            Shapes.or(Block.box(3, 3, 0, 13, 13, 3), Block.box(5, 5, 3, 11, 11, 5)),     // NORTH
            Shapes.or(Block.box(3, 3, 13, 13, 13, 16), Block.box(5, 5, 11, 11, 11, 13)), // SOUTH
            Shapes.or(Block.box(0, 3, 3, 3, 13, 13), Block.box(3, 5, 5, 5, 11, 11)),     // WEST
            Shapes.or(Block.box(13, 3, 3, 16, 13, 13), Block.box(11, 5, 5, 13, 11, 11))  // EAST
    };

    // 注入小接头 (4×4 细喷嘴)
    private static final VoxelShape[] ARM_PUSH = {
            Block.box(6, 0, 6, 10, 5, 10),   // DOWN
            Block.box(6, 11, 6, 10, 16, 10), // UP
            Block.box(6, 6, 0, 10, 10, 5),   // NORTH
            Block.box(6, 6, 11, 10, 10, 16), // SOUTH
            Block.box(0, 6, 6, 5, 10, 10),   // WEST
            Block.box(11, 6, 6, 16, 10, 10)  // EAST
    };

    public IndustrialPipeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, false)
                .setValue(EAST, false)
                .setValue(SOUTH, false)
                .setValue(WEST, false)
                .setValue(UP, false)
                .setValue(DOWN, false)
                .setValue(JUNCTION, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, JUNCTION);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IndustrialPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide && type == df.registry.ModBlocks.INDUSTRIAL_PIPE_BE.get()
                ? IndustrialPipeBlockEntity.ticker() : null;
    }

    /** 检测相邻格是否为可连接的流体设备（基于标准 FluidHandler Capability + 已知本模组流体方块）。 */
    public static boolean isFluidDevice(BlockGetter level, BlockPos neighborPos, Direction sideOnNeighbor) {
        BlockState ns = level.getBlockState(neighborPos);
        Block b = ns.getBlock();
        if (b instanceof IndustrialPipeBlock) {
            return false;
        }
        if (level instanceof Level realLevel) {
            if (realLevel.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, sideOnNeighbor) != null) {
                return true;
            }
        }
        return b instanceof df.OilPumpBlock
                || b instanceof WaterPumpBlock
                || b instanceof IndustrialTankBlock
                || b instanceof IndustrialTankPartBlock;
    }

    private boolean canInitiallyConnect(BlockGetter level, BlockPos pos, Direction dir) {
        BlockPos neighborPos = pos.relative(dir);
        BlockState ns = level.getBlockState(neighborPos);
        if (ns.getBlock() instanceof IndustrialPipeBlock) {
            if (level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity nbe
                    && nbe.isManuallyDisconnected(dir.getOpposite())) {
                return false;
            }
            return true;
        }
        return isFluidDevice(level, neighborPos, dir.getOpposite());
    }

    public static BlockState computeJunction(BlockGetter level, BlockPos pos, BlockState state,
                                             @Nullable PipeConnection[] conns) {
        boolean n = state.getValue(NORTH);
        boolean e = state.getValue(EAST);
        boolean s = state.getValue(SOUTH);
        boolean w = state.getValue(WEST);
        boolean u = state.getValue(UP);
        boolean d = state.getValue(DOWN);

        int count = (n ? 1 : 0) + (e ? 1 : 0) + (s ? 1 : 0) + (w ? 1 : 0) + (u ? 1 : 0) + (d ? 1 : 0);
        boolean straight = (count == 2) && ((n && s) || (e && w) || (u && d));
        boolean touchesDevice = false;
        for (Direction dir : Direction.values()) {
            boolean connected = conns != null ? conns[dir.ordinal()].isConnected() : state.getValue(propertyFor(dir));
            if (connected && isFluidDevice(level, pos.relative(dir), dir.getOpposite())) {
                touchesDevice = true;
                break;
            }
        }
        boolean isJunction = (!straight && count >= 2) || touchesDevice;
        return state.setValue(JUNCTION, isJunction);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState placed = this.defaultBlockState();
        for (Direction dir : Direction.values()) {
            placed = placed.setValue(propertyFor(dir), canInitiallyConnect(level, pos, dir));
        }
        return computeJunction(level, pos, placed, null);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof IndustrialPipeBlockEntity pipe) {
            pipe.refreshConnections(level);
            for (Direction dir : Direction.values()) {
                if (level.getBlockEntity(pos.relative(dir)) instanceof IndustrialPipeBlockEntity neighborPipe) {
                    neighborPipe.refreshConnections(level);
                }
            }
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof IndustrialPipeBlockEntity pipe) {
            pipe.refreshConnections(level);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (level.getBlockEntity(pos) instanceof IndustrialPipeBlockEntity pipe) {
            if (pipe.isManuallyDisconnected(dir)) {
                BlockState next = state.setValue(propertyFor(dir), false);
                return computeJunction(level, pos, next, pipe.copyConnections());
            }
        }
        boolean conn = canInitiallyConnect(level, pos, dir);
        BlockState next = state.setValue(propertyFor(dir), conn);
        return computeJunction(level, pos, next, null);
    }

    /**
     * MEK 级精准点击区域解析：
     * - 若命中某根已连接管臂/接头区域（距边界 <= 5/16），返回该连接处方向；
     * - 否则命中管道中心核，返回点击外侧面方向（用于在断开后重新建立连接）。
     */
    public static Direction resolveHitConnectionDirection(BlockState state, BlockPos pos, Vec3 hitLoc, Direction clickedFace) {
        double lx = hitLoc.x - pos.getX();
        double ly = hitLoc.y - pos.getY();
        double lz = hitLoc.z - pos.getZ();

        double min = 5.0 / 16.0;
        double max = 11.0 / 16.0;

        if (lz < min && state.getValue(NORTH)) return Direction.NORTH;
        if (lz > max && state.getValue(SOUTH)) return Direction.SOUTH;
        if (lx < min && state.getValue(WEST))  return Direction.WEST;
        if (lx > max && state.getValue(EAST))  return Direction.EAST;
        if (ly < min && state.getValue(DOWN))  return Direction.DOWN;
        if (ly > max && state.getValue(UP))    return Direction.UP;

        return clickedFace;
    }

    public static BooleanProperty propertyFor(Direction dir) {
        return switch (dir) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PipeConnection[] conns = null;
        if (level.getBlockEntity(pos) instanceof IndustrialPipeBlockEntity pipe) {
            conns = pipe.copyConnections();
        }
        boolean n = state.getValue(NORTH), s = state.getValue(SOUTH);
        boolean e = state.getValue(EAST), w = state.getValue(WEST);
        boolean u = state.getValue(UP), d = state.getValue(DOWN);
        int count = (n ? 1 : 0) + (s ? 1 : 0) + (e ? 1 : 0) + (w ? 1 : 0) + (u ? 1 : 0) + (d ? 1 : 0);
        boolean straight = (count == 2) && ((n && s) || (e && w) || (u && d));
        boolean hasFlange = state.getValue(JUNCTION) || !straight;
        VoxelShape shape = hasFlange ? CORE_JUNCTION : CORE;

        for (Direction dir : Direction.values()) {
            if (!state.getValue(propertyFor(dir))) {
                continue;
            }
            PipeConnection mode = conns != null ? conns[dir.ordinal()] : PipeConnection.NORMAL;
            int idx = dir.ordinal();
            VoxelShape arm = switch (mode) {
                case PULL -> ARM_PULL[idx];
                case PUSH -> ARM_PUSH[idx];
                case NONE -> Shapes.empty();
                default -> ARM_NORMAL[idx];
            };
            shape = Shapes.or(shape, arm);
        }
        return shape;
    }
}
