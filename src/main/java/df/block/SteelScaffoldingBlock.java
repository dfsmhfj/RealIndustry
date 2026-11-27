package df.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 工业钢架方块：镂空桁架外观，既作为大型多方块机器的承重钢架底座，
 * 也可直接当作工业厂房可攀爬检修脚手架使用。
 */
public class SteelScaffoldingBlock extends Block {

    public SteelScaffoldingBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return true;
    }
}
