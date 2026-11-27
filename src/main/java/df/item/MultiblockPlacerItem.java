package df.item;

import df.BlastFurnaceMultiblock;
import df.CokeOvenMultiblock;
import df.multiblock.MultiblockPattern;
import df.multiblock.MultiblockType;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * 创造模式专属多方块机器一键放置物品：
 * 右键地面直接生成已成型且可立刻打开界面使用的多方块机器，潜行右键可强行覆盖已有方块。
 */
public class MultiblockPlacerItem extends Item {

    private static final DustParticleOptions OBSTRUCTED_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0F, 0.22F, 0.12F), 1.4F);

    public enum Target {
        COKE_OVEN(null),
        BLAST_FURNACE(null),
        JAW_CRUSHER(MultiblockType.JAW_CRUSHER),
        ORE_WASHER(MultiblockType.ORE_WASHER),
        BOF_CONVERTER(MultiblockType.BOF_CONVERTER),
        ROLLING_MILL(MultiblockType.ROLLING_MILL),
        HYDRAULIC_PRESS(MultiblockType.HYDRAULIC_PRESS);

        @Nullable
        private final MultiblockType multiblockType;

        Target(@Nullable MultiblockType multiblockType) {
            this.multiblockType = multiblockType;
        }

        @Nullable
        public MultiblockType multiblockType() {
            return this.multiblockType;
        }
    }

    private final Target target;

    public MultiblockPlacerItem(Target target) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        this.target = target;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null || !player.isCreative()) {
            if (!level.isClientSide && player != null) {
                player.displayClientMessage(Component.translatable("hint.realindustry.creative_only"), true);
            }
            return InteractionResult.FAIL;
        }

        BlockPos clickedPos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        BlockPos basePos = level.getBlockState(clickedPos).canBeReplaced()
                ? clickedPos
                : clickedPos.relative(clickedFace);
        Direction facing = player.getDirection().getOpposite();

        if (!player.isShiftKeyDown()) {
            BlockPos obstructed = findObstruction(level, basePos, facing);
            if (obstructed != null) {
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(OBSTRUCTED_PARTICLE,
                            obstructed.getX() + 0.5, obstructed.getY() + 0.5, obstructed.getZ() + 0.5,
                            16, 0.25, 0.25, 0.25, 0.01);
                    serverLevel.playSound(null, obstructed, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6F, 0.75F);
                    player.displayClientMessage(Component.translatable("hint.realindustry.placer_obstructed"), true);
                }
                return InteractionResult.FAIL;
            }
        }

        if (level instanceof ServerLevel serverLevel) {
            placeMachine(serverLevel, basePos, facing);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    private BlockPos findObstruction(Level level, BlockPos basePos, Direction facing) {
        return switch (this.target) {
            case COKE_OVEN -> {
                BlockPos center = basePos.above().relative(facing.getOpposite());
                yield CokeOvenMultiblock.findFirstObstruction(level, center);
            }
            case BLAST_FURNACE -> {
                BlockPos baseCenter = basePos.relative(facing.getOpposite());
                yield BlastFurnaceMultiblock.findFirstObstruction(level, baseCenter);
            }
            default -> {
                MultiblockType type = this.target.multiblockType();
                yield type != null ? MultiblockPattern.findFirstObstruction(level, basePos, facing, type) : null;
            }
        };
    }

    private void placeMachine(ServerLevel level, BlockPos basePos, Direction facing) {
        switch (this.target) {
            case COKE_OVEN -> {
                BlockPos center = basePos.above().relative(facing.getOpposite());
                CokeOvenMultiblock.placeAssembled(level, center, facing);
            }
            case BLAST_FURNACE -> {
                BlockPos baseCenter = basePos.relative(facing.getOpposite());
                BlastFurnaceMultiblock.placeAssembled(level, baseCenter, facing);
            }
            default -> {
                MultiblockType type = this.target.multiblockType();
                if (type != null) {
                    MultiblockPattern.placeAssembled(level, basePos, facing, type);
                }
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.realindustry.creative_placer")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
