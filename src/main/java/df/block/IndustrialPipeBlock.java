package df.block;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/**
 * Mekanism 风格 3D 六向工业管道方块（铁管 / 青铜管 / 钢管）：
 * - 碰撞箱拆分为独立的「中心核心」与六个方向的「连接臂（接口端）」子包围盒（Sub-hitbox）；
 * - 内置精确射线与子包围盒相交检测：手持扳手右键某方向连接臂时仅循环该方向状态，点击中心核心不触发模式切换；
 * - 外观、碰撞箱、客户端高亮线框与服务端双通道（流体/物品）管网逻辑完全同步。
 */
public class IndustrialPipeBlock extends Block implements EntityBlock {

    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    public static final BooleanProperty UP = PipeBlock.UP;
    public static final BooleanProperty DOWN = PipeBlock.DOWN;
    public static final BooleanProperty JUNCTION = BooleanProperty.create("junction");

    // === 精确局部空间子包围盒（与 3D 模型 1:1 对齐，核心与连接臂严格不重叠）===
    private static final AABB CORE_AABB = boxAabb(5, 5, 5, 11, 11, 11);
    private static final AABB CORE_JUNCTION_AABB = boxAabb(4.5, 4.5, 4.5, 11.5, 11.5, 11.5);
    private static final VoxelShape CORE_SHAPE = Shapes.create(CORE_AABB);
    private static final VoxelShape CORE_JUNCTION_SHAPE = Shapes.create(CORE_JUNCTION_AABB);

    // 普通连接臂 (6×6 金属管臂)
    private static final List<AABB>[] ARM_NORMAL_BOXES = createBoxLists(
            List.of(boxAabb(5, 0, 5, 11, 5, 11)),   // DOWN
            List.of(boxAabb(5, 11, 5, 11, 16, 11)), // UP
            List.of(boxAabb(5, 5, 0, 11, 11, 5)),   // NORTH
            List.of(boxAabb(5, 5, 11, 11, 11, 16)), // SOUTH
            List.of(boxAabb(0, 5, 5, 5, 11, 11)),   // WEST
            List.of(boxAabb(11, 5, 5, 16, 11, 11))  // EAST
    );

    // 主动抽取连接臂 (外端 10×10 蓝色抽取套环 + 6×6 管颈)
    private static final List<AABB>[] ARM_PULL_BOXES = createBoxLists(
            List.of(boxAabb(3, 0, 3, 13, 3, 13), boxAabb(5, 3, 5, 11, 5, 11)),     // DOWN
            List.of(boxAabb(3, 13, 3, 13, 16, 13), boxAabb(5, 11, 5, 11, 13, 11)), // UP
            List.of(boxAabb(3, 3, 0, 13, 13, 3), boxAabb(5, 5, 3, 11, 11, 5)),     // NORTH
            List.of(boxAabb(3, 3, 13, 13, 13, 16), boxAabb(5, 5, 11, 11, 11, 13)), // SOUTH
            List.of(boxAabb(0, 3, 3, 3, 13, 13), boxAabb(3, 5, 5, 5, 11, 11)),     // WEST
            List.of(boxAabb(13, 3, 3, 16, 13, 13), boxAabb(11, 5, 5, 13, 11, 11))  // EAST
    );

    // 主动推入连接臂 (外端 6×6 喷口 + 中段 9×9 橙红推入套环 + 6×6 管颈)
    private static final List<AABB>[] ARM_PUSH_BOXES = createBoxLists(
            List.of(boxAabb(5, 0, 5, 11, 1.5, 11), boxAabb(3.5, 1.5, 3.5, 12.5, 4, 12.5), boxAabb(5, 4, 5, 11, 5, 11)),     // DOWN
            List.of(boxAabb(5, 14.5, 5, 11, 16, 11), boxAabb(3.5, 12, 3.5, 12.5, 14.5, 12.5), boxAabb(5, 11, 5, 11, 12, 11)), // UP
            List.of(boxAabb(5, 5, 0, 11, 11, 1.5), boxAabb(3.5, 3.5, 1.5, 12.5, 12.5, 4), boxAabb(5, 5, 4, 11, 11, 5)),     // NORTH
            List.of(boxAabb(5, 5, 14.5, 11, 11, 16), boxAabb(3.5, 3.5, 12, 12.5, 12.5, 14.5), boxAabb(5, 5, 11, 11, 11, 12)), // SOUTH
            List.of(boxAabb(0, 5, 5, 1.5, 11, 11), boxAabb(1.5, 3.5, 3.5, 4, 12.5, 12.5), boxAabb(4, 5, 5, 5, 11, 11)),     // WEST
            List.of(boxAabb(14.5, 5, 5, 16, 11, 11), boxAabb(12, 3.5, 3.5, 14.5, 12.5, 12.5), boxAabb(11, 5, 5, 12, 11, 11))  // EAST
    );

    private static final VoxelShape[] ARM_NORMAL_SHAPES = buildShapes(ARM_NORMAL_BOXES);
    private static final VoxelShape[] ARM_PULL_SHAPES = buildShapes(ARM_PULL_BOXES);
    private static final VoxelShape[] ARM_PUSH_SHAPES = buildShapes(ARM_PUSH_BOXES);

    private static AABB boxAabb(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new AABB(x1 / 16.0, y1 / 16.0, z1 / 16.0, x2 / 16.0, y2 / 16.0, z2 / 16.0);
    }

    @SafeVarargs
    @SuppressWarnings("unchecked")
    private static List<AABB>[] createBoxLists(List<AABB>... lists) {
        return lists;
    }

    private static VoxelShape[] buildShapes(List<AABB>[] boxLists) {
        VoxelShape[] shapes = new VoxelShape[6];
        for (int i = 0; i < 6; i++) {
            VoxelShape s = Shapes.empty();
            for (AABB box : boxLists[i]) {
                s = Shapes.or(s, Shapes.create(box));
            }
            shapes[i] = s;
        }
        return shapes;
    }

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

    /**
     * 检测相邻格是否为可连接的外部容器/机器（支持 FluidHandler 与 ItemHandler 双通道，排除同类管道）。
     */
    public static boolean isExternalEndpoint(BlockGetter level, BlockPos neighborPos, Direction sideOnNeighbor) {
        BlockState ns = level.getBlockState(neighborPos);
        Block b = ns.getBlock();
        if (b instanceof IndustrialPipeBlock) {
            return false;
        }
        if (level instanceof Level realLevel) {
            if (realLevel.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, sideOnNeighbor) != null) {
                return true;
            }
            if (realLevel.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, sideOnNeighbor) != null) {
                return true;
            }
        }
        if (b instanceof IndustrialTankBlock || b instanceof IndustrialTankPartBlock) {
            return IndustrialTankBlockEntity.isOpenPortAt(level, neighborPos, sideOnNeighbor);
        }
        if (b instanceof df.OilPumpBlock
                || b instanceof WaterPumpBlock
                || b instanceof df.multiblock.MultiblockPortBlock
                || b instanceof KilnPortBlock) {
            return true;
        }
        BlockEntity be = level.getBlockEntity(neighborPos);
        return be instanceof Container;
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
        return isExternalEndpoint(level, neighborPos, dir.getOpposite());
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
        boolean touchesEndpoint = false;
        for (Direction dir : Direction.values()) {
            boolean connected = conns != null ? conns[dir.ordinal()].isConnected() : state.getValue(propertyFor(dir));
            if (connected && isExternalEndpoint(level, pos.relative(dir), dir.getOpposite())) {
                touchesEndpoint = true;
                break;
            }
        }
        boolean isJunction = (!straight && count >= 2) || touchesEndpoint;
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

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof IndustrialPipeBlockEntity pipe) {
            pipe.dropBufferedItems(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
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

    /** 读取指定管道格 6 向实际连接模式（客户端/服务端通用）。 */
    public static PipeConnection[] resolveConnections(BlockState state, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof IndustrialPipeBlockEntity pipe) {
            return pipe.copyConnections();
        }
        PipeConnection[] out = new PipeConnection[6];
        for (Direction dir : Direction.values()) {
            out[dir.ordinal()] = state.getValue(propertyFor(dir)) ? PipeConnection.NORMAL : PipeConnection.NONE;
        }
        return out;
    }

    private static boolean usesJunctionCore(BlockState state, PipeConnection[] conns) {
        boolean n = conns[Direction.NORTH.ordinal()].isConnected();
        boolean s = conns[Direction.SOUTH.ordinal()].isConnected();
        boolean e = conns[Direction.EAST.ordinal()].isConnected();
        boolean w = conns[Direction.WEST.ordinal()].isConnected();
        boolean u = conns[Direction.UP.ordinal()].isConnected();
        boolean d = conns[Direction.DOWN.ordinal()].isConnected();
        int count = (n ? 1 : 0) + (s ? 1 : 0) + (e ? 1 : 0) + (w ? 1 : 0) + (u ? 1 : 0) + (d ? 1 : 0);
        boolean straight = (count == 2) && ((n && s) || (e && w) || (u && d));
        return state.getValue(JUNCTION) || !straight;
    }

    public static VoxelShape getCoreShape(BlockState state, PipeConnection[] conns) {
        return usesJunctionCore(state, conns) ? CORE_JUNCTION_SHAPE : CORE_SHAPE;
    }

    public static VoxelShape getArmShape(Direction dir, PipeConnection mode) {
        int idx = dir.ordinal();
        return switch (mode) {
            case PULL -> ARM_PULL_SHAPES[idx];
            case PUSH -> ARM_PUSH_SHAPES[idx];
            case NORMAL -> ARM_NORMAL_SHAPES[idx];
            case NONE -> Shapes.empty();
        };
    }

    private static List<AABB> getArmBoxes(Direction dir, PipeConnection mode) {
        int idx = dir.ordinal();
        return switch (mode) {
            case PULL -> ARM_PULL_BOXES[idx];
            case PUSH -> ARM_PUSH_BOXES[idx];
            case NORMAL -> ARM_NORMAL_BOXES[idx];
            case NONE -> List.of();
        };
    }

    /**
     * 分部位射线检测（Sub-hitbox Raytrace）：
     * 基于玩家视线起点与方向向量，对「中心核心」和六个方向的「连接臂」独立子包围盒进行精确 Slab 射线求交，
     * 选取最近交点所在子部位：
     * - 命中某方向连接臂 -> 返回该 Direction；
     * - 命中中心核心 -> 返回 null（调用方不触发模式切换）。
     */
    @Nullable
    public static Direction rayTraceArm(BlockState state, BlockGetter level, BlockPos pos,
                                        Player player, @Nullable Vec3 fallbackHitLoc) {
        PipeConnection[] conns = resolveConnections(state, level, pos);
        AABB coreBox = usesJunctionCore(state, conns) ? CORE_JUNCTION_AABB : CORE_AABB;

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double reach = player.blockInteractionRange() + 1.5;
        Vec3 localStart = eye.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 localEnd = localStart.add(look.scale(reach));

        double coreDistSq = Double.POSITIVE_INFINITY;
        Optional<Vec3> coreHit = coreBox.clip(localStart, localEnd);
        if (coreHit.isPresent()) {
            coreDistSq = coreHit.get().distanceToSqr(localStart);
        }

        Direction bestArm = null;
        double bestArmDistSq = Double.POSITIVE_INFINITY;
        for (Direction dir : Direction.values()) {
            PipeConnection mode = conns[dir.ordinal()];
            if (!mode.isConnected()) {
                continue;
            }
            for (AABB armBox : getArmBoxes(dir, mode)) {
                Optional<Vec3> hit = armBox.clip(localStart, localEnd);
                if (hit.isPresent()) {
                    double d2 = hit.get().distanceToSqr(localStart);
                    if (d2 < bestArmDistSq) {
                        bestArmDistSq = d2;
                        bestArm = dir;
                    }
                }
            }
        }

        // 若射线清晰命中某连接臂且比核心更近（或贴合连接臂表面），返回该连接臂方向
        if (bestArm != null && bestArmDistSq <= coreDistSq + 1.0E-5) {
            return bestArm;
        }
        // 射线明确优先命中中心核心 -> 绝对不触发模式切换
        if (coreDistSq < Double.POSITIVE_INFINITY) {
            return null;
        }

        // 极少数视角浮点擦边兜底：仅当点击坐标确实落在某已连接臂盒内且不在中心核心内才认定为该连接臂
        if (fallbackHitLoc != null) {
            Vec3 localHit = fallbackHitLoc.subtract(pos.getX(), pos.getY(), pos.getZ());
            if (coreBox.inflate(0.002).contains(localHit)) {
                return null;
            }
            for (Direction dir : Direction.values()) {
                PipeConnection mode = conns[dir.ordinal()];
                if (!mode.isConnected()) {
                    continue;
                }
                for (AABB armBox : getArmBoxes(dir, mode)) {
                    if (armBox.inflate(0.015).contains(localHit)) {
                        return dir;
                    }
                }
            }
        }
        return null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PipeConnection[] conns = resolveConnections(state, level, pos);
        VoxelShape shape = getCoreShape(state, conns);
        for (Direction dir : Direction.values()) {
            PipeConnection mode = conns[dir.ordinal()];
            if (mode.isConnected()) {
                shape = Shapes.or(shape, getArmShape(dir, mode));
            }
        }
        return shape;
    }
}
