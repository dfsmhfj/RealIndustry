package df.block;

import df.item.PlasticBlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.HitResult;

/**
 * 64 色纯平涂工业塑料块：所有变体共用同一纯白基准底图并通过 BlockColors / ItemColors 动态 RGB 着色。
 */
public class PlasticBlock extends Block {

    public static final EnumProperty<PlasticColor> COLOR = EnumProperty.create("color", PlasticColor.class);

    public PlasticBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(COLOR, PlasticColor.WHITE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLOR);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return PlasticBlockItem.createStack(state.getValue(COLOR));
    }
}
