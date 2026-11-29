package df.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 市政厅办公桌方块：支持水平 4 向朝向放置（抽屉正面自动面向玩家），具备贴合桌体与容膝镂空的复合碰撞箱。
 */
public class CityhallBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CityhallBlock> CODEC = simpleCodec(CityhallBlock::new);

    private static final VoxelShape SHAPE_SOUTH = buildRotatedShape(0);
    private static final VoxelShape SHAPE_WEST = buildRotatedShape(1);
    private static final VoxelShape SHAPE_NORTH = buildRotatedShape(2);
    private static final VoxelShape SHAPE_EAST = buildRotatedShape(3);

    public CityhallBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case WEST -> SHAPE_WEST;
            case NORTH -> SHAPE_NORTH;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_SOUTH;
        };
    }

    private static VoxelShape buildRotatedShape(int quarterTurnsCw) {
        return Shapes.or(
                rotateBox(0, 14, 0, 16, 16, 16, quarterTurnsCw), // 桌板
                rotateBox(0, 0, 0, 16, 14, 2, quarterTurnsCw),   // 背板
                rotateBox(0, 0, 2, 2, 14, 16, quarterTurnsCw),   // 左腿
                rotateBox(14, 0, 2, 16, 14, 16, quarterTurnsCw), // 右腿
                rotateBox(2, 9, 2, 14, 14, 16, quarterTurnsCw)   // 抽屉
        );
    }

    private static VoxelShape rotateBox(double x1, double y1, double z1, double x2, double y2, double z2, int turns) {
        double a1 = x1, b1 = z1, a2 = x2, b2 = z2;
        for (int i = 0; i < turns; i++) {
            double nx1 = 16.0 - b2;
            double nz1 = a1;
            double nx2 = 16.0 - b1;
            double nz2 = a2;
            a1 = nx1;
            b1 = nz1;
            a2 = nx2;
            b2 = nz2;
        }
        return Block.box(a1, y1, b1, a2, y2, b2);
    }
}
