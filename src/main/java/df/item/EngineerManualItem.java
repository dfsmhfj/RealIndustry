package df.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import java.util.List;
import java.util.function.Consumer;

/**
 * 《真实工业工程指南》：右键打开纯客户端交互式逐层多方块蓝图浏览器，
 * 查看本模组全部多方块机器的真实尺寸原型、逐层搭建网格与材料统计清单。
 */
public class EngineerManualItem extends Item {

    private static Runnable clientOpenHandler = () -> {};

    public EngineerManualItem(Properties properties) {
        super(properties);
    }

    public static void setClientOpenHandler(Runnable handler) {
        clientOpenHandler = handler;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            clientOpenHandler.run();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.realindustry.engineer_manual")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
