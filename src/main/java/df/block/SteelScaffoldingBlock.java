package df.block;

import df.multiblock.MultiblockPartBlock;
import df.multiblock.MultiblockPartRole;
import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 工业钢架方块：真 3D 镂空槽钢桁架外观，既作为大型多方块机器的承重钢架底座，
 * 也可直接当作工业厂房可攀爬检修脚手架使用。
 * 覆写透光与阴影亮度避免镂空桁架内部与下方草地被环境光遮蔽抹黑。
 */
public class SteelScaffoldingBlock extends Block {

    public SteelScaffoldingBlock(Properties properties) {
        super(properties);
    }

    public static boolean isScaffoldingLike(BlockState state) {
        return state.is(ModBlocks.STEEL_SCAFFOLDING.get())
                || (state.is(ModBlocks.MULTIBLOCK_PART.get())
                && state.getValue(MultiblockPartBlock.ROLE) == MultiblockPartRole.SCAFFOLD_BASE);
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return true;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction direction) {
        if (direction.getAxis().isHorizontal() && isScaffoldingLike(adjacentState)) {
            return true;
        }
        return super.skipRendering(state, adjacentState, direction);
    }
}
