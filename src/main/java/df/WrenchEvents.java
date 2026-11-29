package df;

import df.multiblock.MultiblockPattern;
import df.registry.ModBlocks;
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
 * - 普通右键：组装焦炉、高炉以及全部 8 台第一阶段真实比例多方块机器（缺块时触发精确坐标高亮粒子与极简 ActionBar 指引）；
 * - 潜行右键：无损拆卸单体机器（抽油机）与 3D 工业管道直收玩家背包。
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

        // 普通右键：MEK 风格精准切换管道连接处（抽取变大 / 注入变小 / 不连接删除），或组装多方块结构
        if (!player.isShiftKeyDown()) {
            if (state.getBlock() instanceof df.block.IndustrialPipeBlock
                    && level.getBlockEntity(pos) instanceof df.block.IndustrialPipeBlockEntity pipe) {
                net.minecraft.core.Direction targetDir = df.block.IndustrialPipeBlock.resolveHitConnectionDirection(
                        state, pos, event.getHitVec().getLocation(), event.getFace());
                if (level instanceof ServerLevel serverLevel) {
                    df.block.PipeConnection next = pipe.wrenchToggleSide(serverLevel, targetDir);
                    if (next != null) {
                        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                                "hint.realindustry.pipe_mode_changed",
                                net.minecraft.network.chat.Component.translatable("direction.realindustry." + targetDir.getSerializedName()),
                                net.minecraft.network.chat.Component.translatable(next.translationKey())), true);
                        float pitch = switch (next) {
                            case PULL -> 1.35F;
                            case PUSH -> 1.05F;
                            case NONE -> 0.72F;
                            default -> 1.2F;
                        };
                        serverLevel.playSound(null, pos, SoundEvents.COPPER_HIT, SoundSource.BLOCKS, 0.55F, pitch);
                    }
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
                return;
            }
            if (state.is(RealIndustry.FIREBRICK_BLOCK.get())) {
                if (level instanceof ServerLevel serverLevel) {
                    BlockPos belowPos = pos.below();
                    if (serverLevel.getBlockState(belowPos).is(Blocks.FURNACE)
                            && BlastFurnaceMultiblock.tryAssemble(serverLevel, belowPos, player)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    } else if (CokeOvenMultiblock.tryAssemble(serverLevel, pos, event.getFace(), player)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    }
                } else {
                    event.setCancellationResult(InteractionResult.SUCCESS);
                }
            } else if (state.is(Blocks.FURNACE)) {
                if (level instanceof ServerLevel serverLevel) {
                    if (BlastFurnaceMultiblock.tryAssemble(serverLevel, pos, player)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.SUCCESS);
                    }
                } else if (BlastFurnaceMultiblock.canAssembleAtFurnace(level, pos)) {
                    event.setUseBlock(TriState.FALSE);
                    event.setUseItem(TriState.FALSE);
                }
            } else if (isMultiblockAnchorCandidate(state)) {
                if (level instanceof ServerLevel serverLevel) {
                    if (MultiblockPattern.tryAssembleAny(serverLevel, pos, event.getFace(), player)) {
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

        // 潜行右键：无损拆卸单体机器（抽油机）与工业管道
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

    private static boolean isMultiblockAnchorCandidate(BlockState state) {
        return state.is(ModBlocks.LIGHT_ENGINEERING_BLOCK.get())
                || state.is(ModBlocks.HEAVY_ENGINEERING_BLOCK.get())
                || state.is(ModBlocks.STEEL_SHEETMETAL.get())
                || state.is(ModBlocks.STEEL_SCAFFOLDING.get());
    }

    private static boolean isWrenchDismantleable(BlockState state) {
        return state.is(RealIndustry.OIL_PUMP.get())
                || state.is(ModBlocks.WATER_PUMP.get())
                || state.is(ModBlocks.IRON_PIPE.get())
                || state.is(ModBlocks.BRONZE_PIPE.get())
                || state.is(ModBlocks.STEEL_PIPE.get());
    }
}
