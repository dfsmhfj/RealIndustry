package df;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * 通用扳手兼容事件：
 * 任何带有 #c:tools/wrench 标签的扳手（含本模组扳手及其他科技模组扳手）
 * 潜行 + 右键本模组可破坏方块时，直接无损拆卸并收入玩家背包。
 */
@EventBusSubscriber(modid = RealIndustry.MODID)
public final class WrenchEvents {

    private WrenchEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        if (!held.is(Tags.Items.TOOLS_WRENCH)) {
            return;
        }

        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);

        // 普通右键耐火砖块：优先尝试组装高炉（点击熔炉正上方的耐火砖），否则尝试组装 3x3x3 焦炉
        if (!player.isShiftKeyDown()) {
            if (state.is(RealIndustry.FIREBRICK_BLOCK.get())) {
                if (level instanceof ServerLevel serverLevel) {
                    BlockPos belowPos = pos.below();
                    if (serverLevel.getBlockState(belowPos).is(Blocks.FURNACE)
                            && BlastFurnaceMultiblock.tryAssemble(serverLevel, belowPos)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    } else if (CokeOvenMultiblock.tryAssemble(serverLevel, pos, event.getFace(), player)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    }
                } else {
                    event.setCancellationResult(InteractionResult.SUCCESS);
                }
            } else if (state.is(Blocks.FURNACE) && BlastFurnaceMultiblock.canAssembleAtFurnace(level, pos)) {
                if (level instanceof ServerLevel serverLevel) {
                    if (BlastFurnaceMultiblock.tryAssemble(serverLevel, pos)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    }
                } else {
                    event.setUseBlock(TriState.FALSE);
                    event.setUseItem(TriState.FALSE);
                }
            }
            return;
        }

        // 仅允许扳手潜行拆卸单体机器方块（如抽油机），不拆耐火砖块、焦炉砖、塑料块等建筑方块
        if (!isWrenchDismantleable(state)) {
            return;
        }

        if (level instanceof ServerLevel serverLevel) {
            if (!player.isCreative()) {
                BlockEntity be = serverLevel.getBlockEntity(pos);
                List<ItemStack> drops = Block.getDrops(state, serverLevel, pos, be, player, held);
                if (drops.isEmpty()) {
                    ItemStack fallback = new ItemStack(state.getBlock().asItem());
                    if (!fallback.isEmpty()) {
                        player.getInventory().placeItemBackInInventory(fallback);
                    }
                } else {
                    for (ItemStack drop : drops) {
                        player.getInventory().placeItemBackInInventory(drop);
                    }
                }
            }
            serverLevel.removeBlock(pos, false);
            serverLevel.playSound(null, pos, SoundEvents.COPPER_BREAK, SoundSource.BLOCKS, 0.8F, 1.2F);
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    private static boolean isWrenchDismantleable(BlockState state) {
        return state.is(RealIndustry.OIL_PUMP.get());
    }
}
