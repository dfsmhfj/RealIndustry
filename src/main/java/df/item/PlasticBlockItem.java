package df.item;

import df.block.PlasticBlock;
import df.block.PlasticColor;
import df.registry.ModPlastics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;

/**
 * 携带 BlockItemStateProperties 颜色组件的 64 色塑料块物品。
 */
public class PlasticBlockItem extends BlockItem {

    public PlasticBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static ItemStack createStack(PlasticColor color) {
        ItemStack stack = new ItemStack(ModPlastics.PLASTIC_BLOCK_ITEM.get());
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(PlasticBlock.COLOR, color));
        return stack;
    }

    public static PlasticColor getColor(ItemStack stack) {
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        PlasticColor color = props.get(PlasticBlock.COLOR);
        return color != null ? color : PlasticColor.WHITE;
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return "block.realindustry.plastic_block." + getColor(stack).getSerializedName();
    }
}
