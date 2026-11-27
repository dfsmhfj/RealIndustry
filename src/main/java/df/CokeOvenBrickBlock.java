package df;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 已组装的焦炉耐火砖外壳：外观与耐火砖块无缝一致，被破坏时触发整座 3x3x3 焦炉解体。
 */
public class CokeOvenBrickBlock extends Block {

    public CokeOvenBrickBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock()) && !CokeOvenMultiblock.isCokeOvenPart(newState)) {
            CokeOvenMultiblock.disassembleAround(level, pos);
        }
    }
}
