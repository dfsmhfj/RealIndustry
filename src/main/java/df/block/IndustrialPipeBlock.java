package df.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 3D 六向自动连接工业金属管道（铁管 / 青铜管 / 钢管）：
 * 直管段无缝平滑贯通，仅在拐角/三通/多通交汇点或接入机器时生成立体法兰接头。
 * 每个侧面可用扳手在无操作、输入、输出之间切换，实际流体逻辑位于 IndustrialPipeBlockEntity。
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
    private static final VoxelShape ARM_NORTH = Block.box(5, 5, 0, 11, 11, 5);
    private static final VoxelShape ARM_SOUTH = Block.box(5, 5, 11, 11, 11, 16);
    private static final VoxelShape ARM_WEST = Block.box(0, 5, 5, 5, 11, 11);
    private static final VoxelShape ARM_EAST = Block.box(11, 5, 5, 16, 11, 11);
    private static final VoxelShape ARM_UP = Block.box(5, 11, 5, 11, 16, 11);
    private static final VoxelShape ARM_DOWN = Block.box(5, 0, 5, 11, 5, 11);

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

    private boolean isMachine(BlockGetter level, BlockPos neighborPos) {
        Block b = level.getBlockState(neighborPos).getBlock();
        return b instanceof df.OilPumpBlock
                || b instanceof IndustrialTankBlock
                || b instanceof IndustrialTankPartBlock
                || b instanceof df.multiblock.MultiblockControllerBlock
                || b instanceof df.multiblock.MultiblockPartBlock
                || b instanceof df.BlastFurnaceControllerBlock
                || b instanceof df.CokeOvenControllerBlock;
    }

    private boolean canConnectTo(BlockGetter level, BlockPos neighborPos) {
        Block b = level.getBlockState(neighborPos).getBlock();
        return b instanceof IndustrialPipeBlock || isMachine(level, neighborPos);
    }

    private BlockState updateJunction(BlockGetter level, BlockPos pos, BlockState state) {
        boolean n = state.getValue(NORTH);
        boolean e = state.getValue(EAST);
        boolean s = state.getValue(SOUTH);
        boolean w = state.getValue(WEST);
        boolean u = state.getValue(UP);
        boolean d = state.getValue(DOWN);

        int count = (n ? 1 : 0) + (e ? 1 : 0) + (s ? 1 : 0) + (w ? 1 : 0) + (u ? 1 : 0) + (d ? 1 : 0);
        boolean straight = (count == 2) && ((n && s) || (e && w) || (u && d));
        boolean touchesMachine = isMachine(level, pos.north())
                || isMachine(level, pos.east())
                || isMachine(level, pos.south())
                || isMachine(level, pos.west())
                || isMachine(level, pos.above())
                || isMachine(level, pos.below());
        boolean isJunction = (!straight && count >= 2) || touchesMachine;
        return state.setValue(JUNCTION, isJunction);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState placed = this.defaultBlockState()
                .setValue(NORTH, canConnectTo(level, pos.north()))
                .setValue(EAST, canConnectTo(level, pos.east()))
                .setValue(SOUTH, canConnectTo(level, pos.south()))
                .setValue(WEST, canConnectTo(level, pos.west()))
                .setValue(UP, canConnectTo(level, pos.above()))
                .setValue(DOWN, canConnectTo(level, pos.below()));
        return updateJunction(level, pos, placed);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BooleanProperty prop = propertyFor(dir);
        BlockState next = state.setValue(prop, canConnectTo(level, neighborPos));
        return updateJunction(level, pos, next);
    }

    private static BooleanProperty propertyFor(Direction dir) {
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
        boolean n = state.getValue(NORTH), s = state.getValue(SOUTH);
        boolean e = state.getValue(EAST), w = state.getValue(WEST);
        boolean u = state.getValue(UP), d = state.getValue(DOWN);
        int count = (n ? 1 : 0) + (s ? 1 : 0) + (e ? 1 : 0) + (w ? 1 : 0) + (u ? 1 : 0) + (d ? 1 : 0);
        boolean straight = (count == 2) && ((n && s) || (e && w) || (u && d));
        boolean hasFlange = state.getValue(JUNCTION) || !straight;
        VoxelShape shape = hasFlange ? CORE_JUNCTION : CORE;
        if (n) shape = Shapes.or(shape, ARM_NORTH);
        if (s) shape = Shapes.or(shape, ARM_SOUTH);
        if (w) shape = Shapes.or(shape, ARM_WEST);
        if (e) shape = Shapes.or(shape, ARM_EAST);
        if (u) shape = Shapes.or(shape, ARM_UP);
        if (d) shape = Shapes.or(shape, ARM_DOWN);
        return shape;
    }
}
