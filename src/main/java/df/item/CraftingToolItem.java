package df.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 工作台留存型手工锻造/剪裁工具（如锻造锤、金属剪）：
 * 参与工作台合成后自动留在合成格内并扣除 1 点耐久，耐久耗尽后自然损坏。
 */
public class CraftingToolItem extends Item {

    public CraftingToolItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack itemStack) {
        ItemStack copy = itemStack.copy();
        copy.setCount(1);
        int nextDamage = copy.getDamageValue() + 1;
        if (nextDamage >= copy.getMaxDamage()) {
            return ItemStack.EMPTY;
        }
        copy.setDamageValue(nextDamage);
        return copy;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.realindustry.crafting_tool")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
