package df;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 真实工业基础扳手：
 * - 右键带水平朝向的方块：顺时针旋转朝向
 * - 潜行 + 右键本模组可破坏机器/方块：由 WrenchEvents 统一处理，直接收入背包（兼容所有 #c:tools/wrench）
 */
public class WrenchItem extends Item {

    public WrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                java.util.List<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.realindustry.wrench")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);

        if (player == null || player.isShiftKeyDown()
                || CokeOvenMultiblock.isCokeOvenPart(state)
                || BlastFurnaceMultiblock.isBlastFurnacePart(state)
                || df.multiblock.MultiblockPattern.isMultiblockBlock(state)) {
            return InteractionResult.PASS;
        }

        // 普通右键：顺时针旋转带有水平朝向属性的方块（静音）
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction current = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            BlockState rotated = state.setValue(BlockStateProperties.HORIZONTAL_FACING, current.getClockWise());
            if (!level.isClientSide) {
                level.setBlock(pos, rotated, Block.UPDATE_ALL);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction current = state.getValue(BlockStateProperties.FACING);
            Direction next = current.getAxis().isHorizontal() ? current.getClockWise() : Direction.NORTH;
            BlockState rotated = state.setValue(BlockStateProperties.FACING, next);
            if (!level.isClientSide) {
                level.setBlock(pos, rotated, Block.UPDATE_ALL);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }
}
