package df.item;

import df.RealIndustry;
import df.block.BatteryBlockEntity;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * 10M FE 蓄电池物品形态（支持无损保电拆装、物品栏电量条显示与 FE 物品能力充放电）。
 */
public class BatteryBlockItem extends BlockItem {

    public static final int CAPACITY = BatteryBlockEntity.CAPACITY;
    public static final int MAX_TRANSFER = BatteryBlockEntity.MAX_TRANSFER;

    public BatteryBlockItem(Block block, Properties properties) {
        super(block, properties.stacksTo(1));
    }

    public static int getEnergy(ItemStack stack) {
        return Mth.clamp(stack.getOrDefault(RealIndustry.ENERGY_COMPONENT.get(), 0), 0, CAPACITY);
    }

    public static void setEnergy(ItemStack stack, int energy) {
        int clamped = Mth.clamp(energy, 0, CAPACITY);
        if (clamped <= 0) {
            stack.remove(RealIndustry.ENERGY_COMPONENT.get());
        } else {
            stack.set(RealIndustry.ENERGY_COMPONENT.get(), clamped);
        }
    }

    public ItemStack createFullStack() {
        ItemStack stack = new ItemStack(this);
        setEnergy(stack, CAPACITY);
        return stack;
    }

    public ItemStack createEmptyStack() {
        return new ItemStack(this);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getEnergy(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int stored = getEnergy(stack);
        return Math.round(13.0F * stored / (float) CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = (float) getEnergy(stack) / (float) CAPACITY;
        if (ratio >= 0.55F) {
            return 0x34D399;
        }
        if (ratio >= 0.22F) {
            return 0xFBBF24;
        }
        return 0xEF4444;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int stored = getEnergy(stack);
        double pct = stored * 100.0D / CAPACITY;
        ChatFormatting color = stored > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY;
        tooltip.add(Component.translatable(
                "tooltip.realindustry.battery_block_energy",
                String.format(Locale.ROOT, "%,d", stored),
                String.format(Locale.ROOT, "%,d", CAPACITY),
                String.format(Locale.ROOT, "%.1f%%", pct)
        ).withStyle(color));
        tooltip.add(Component.translatable("tooltip.realindustry.battery_block_hint")
                .withStyle(ChatFormatting.GRAY));
    }
}
