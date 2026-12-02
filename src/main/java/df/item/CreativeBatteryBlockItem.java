package df.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * 创造电池物品形态（BlockItem 二合一）：
 * - 既可放置于世界作为六面无限供电源，也可直接插入所有电动机器、抽油机、抽水泵或蓄电池的电池槽永不断电供电。
 */
public class CreativeBatteryBlockItem extends BlockItem {

    public CreativeBatteryBlockItem(Block block, Properties properties) {
        super(block, properties.stacksTo(1).rarity(Rarity.EPIC));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return 13;
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xC084FC; // 史诗紫晶高能满条
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.realindustry.creative_battery_energy")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.realindustry.creative_battery_hint")
                .withStyle(ChatFormatting.GRAY));
    }
}
