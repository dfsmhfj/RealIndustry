package df;

import df.block.BatteryBlockEntity;
import df.block.IndustrialPipeBlock;
import df.block.IndustrialPipeBlockEntity;
import df.block.PipeConnection;
import df.multiblock.MultiblockPattern;
import df.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
 * 通用扳手交互事件：
 * - 普通右键管道连接臂（Sub-hitbox 射线检测）：仅循环该方向接口状态（普通连接 -> 主动抽取 -> 主动推入 -> 断开连接），
 *   并在 ActionBar 显示 [方位]：[模式]；点击中心核心不触发模式切换；
 * - 普通右键多方块锚点：组装焦炉、高炉及全部 5 台电动工业多方块机器；
 * - 潜行右键：无损拆卸回收管道（任意部位）及单体机器（抽油机 / 抽水泵），连同管内暂存物品一并安全回收。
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

        // 1. 普通右键：分部位射线检测管道连接臂，或组装多方块结构
        if (!player.isShiftKeyDown()) {
            if (state.getBlock() instanceof IndustrialPipeBlock) {
                Direction targetArm = IndustrialPipeBlock.rayTraceArm(
                        state, level, pos, player, event.getHitVec().getLocation());
                // 点击中心核心 -> 绝对不触发模式切换
                if (targetArm == null) {
                    return;
                }
                if (level instanceof ServerLevel serverLevel
                        && serverLevel.getBlockEntity(pos) instanceof IndustrialPipeBlockEntity pipe) {
                    PipeConnection next = pipe.wrenchCycleArm(serverLevel, targetArm);
                    if (next != null) {
                        Component dirName = Component.translatable("direction.realindustry." + targetArm.getSerializedName());
                        Component modeName = Component.translatable(next.translationKey()).withStyle(next.chatColor());
                        player.displayClientMessage(Component.translatable(
                                "hint.realindustry.pipe_mode_changed", dirName, modeName), true);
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

        // 2. 潜行 + 右键任意部位：直接无损拆卸回收管道与单体机器
        if (!isWrenchDismantleable(state)) {
            return;
        }

        if (level instanceof ServerLevel serverLevel) {
            BlockEntity be = serverLevel.getBlockEntity(pos);
            if (be instanceof IndustrialPipeBlockEntity pipe) {
                ItemStack buffered = pipe.extractBufferedItemForDismantle();
                if (!buffered.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(buffered);
                }
            } else if (be instanceof BatteryBlockEntity battery) {
                for (ItemStack slotItem : battery.drainSlotItemsForDismantle()) {
                    if (!slotItem.isEmpty()) {
                        player.getInventory().placeItemBackInInventory(slotItem);
                    }
                }
            }
            if (!player.isCreative()) {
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
                || state.is(ModBlocks.STEEL_PIPE.get())
                || state.is(ModBlocks.CREATIVE_BATTERY.get())
                || state.is(ModBlocks.BATTERY_BLOCK.get())
                || state.is(ModBlocks.INSULATED_WIRE.get())
                || state.is(ModBlocks.BARE_WIRE.get());
    }
}
