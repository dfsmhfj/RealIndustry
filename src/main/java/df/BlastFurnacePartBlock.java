package df;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 多方块高炉结构部件（高炉耐火砖外壳 / 高炉烟囱砖）：任一块被破坏时触发整座高炉解体还原。
 */
public class BlastFurnacePartBlock extends Block {

    public BlastFurnacePartBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock()) && !BlastFurnaceMultiblock.isBlastFurnacePart(newState)) {
            BlastFurnaceMultiblock.disassembleAround(level, pos);
        }
    }
}
