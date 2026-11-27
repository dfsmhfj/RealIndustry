package df;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * 多方块高炉耐火砖外壳：最底层（base=true）带底部铸铁底座包边，上层（base=false）为干净无缝炉壁。
 */
public class BlastFurnaceBrickBlock extends BlastFurnacePartBlock {

    public static final BooleanProperty BASE = BooleanProperty.create("base");

    public BlastFurnaceBrickBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(BASE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BASE);
    }
}
