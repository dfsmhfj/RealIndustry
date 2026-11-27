package df;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * 多方块高炉（Blast Furnace）检测、组装与解体工具：
 * - 主体：宽 3、深 3、高 4 的中空结构，第 1~3 层正中心为 3 格空气柱（dy = 0..2），第 4 层封顶（3x3 全为耐火砖块）
 * - 最底层（dy = 0）正面正中间为 1 块朝外的原版熔炉，其余 7 格为耐火砖块
 * - 第 2~3 层（dy = 1..2）外圈每层 8 块耐火砖块，中心留空
 * - 第 4 层（dy = 3）全部 9 格为耐火砖块（封顶承托烟囱）
 * - 第 4 层正中心上方（dy = 4, 5）竖直叠放 2 块原版砖块作为烟囱
 * 总计：1 熔炉 + 32 耐火砖块 + 2 原版砖块 = 35 块。
 */
public final class BlastFurnaceMultiblock {

    private static final Logger LOGGER = LogUtils.getLogger();

    private BlastFurnaceMultiblock() {
    }

    /**
     * 检查点击的原版熔炉是否满足完整的多方块高炉未组装结构。
     */
    public static boolean canAssembleAtFurnace(Level level, BlockPos furnacePos) {
        BlockState furnaceState = level.getBlockState(furnacePos);
        if (!furnaceState.is(Blocks.FURNACE)) {
            return false;
        }
        Direction front = furnaceState.getValue(FurnaceBlock.FACING);
        if (!front.getAxis().isHorizontal()) {
            return false;
        }
        BlockPos baseCenter = furnacePos.relative(front.getOpposite());
        return isValidUnassembledStructure(level, baseCenter, front);
    }

    /**
     * 当玩家使用扳手右键最底层原版熔炉时，校验结构并组装高炉、更新 34 块方块的纹理。
     */
    public static boolean tryAssemble(ServerLevel level, BlockPos furnacePos) {
        BlockState furnaceState = level.getBlockState(furnacePos);
        if (!furnaceState.is(Blocks.FURNACE)) {
            return false;
        }
        Direction front = furnaceState.getValue(FurnaceBlock.FACING);
        if (!front.getAxis().isHorizontal()) {
            return false;
        }
        BlockPos baseCenter = furnacePos.relative(front.getOpposite());
        if (!isValidUnassembledStructure(level, baseCenter, front)) {
            return false;
        }

        // 若原版熔炉内有未取出的物品，替换前先安全掉落，避免吞物品
        if (level.getBlockEntity(furnacePos) instanceof AbstractFurnaceBlockEntity furnaceBe) {
            Containers.dropContents(level, furnacePos, furnaceBe);
            furnaceBe.clearContent();
        }

        BlockState controllerState = RealIndustry.BLAST_FURNACE_CONTROLLER.get().defaultBlockState()
                .setValue(BlastFurnaceControllerBlock.FACING, front)
                .setValue(BlastFurnaceControllerBlock.LIT, false);
        BlockState brickState = RealIndustry.BLAST_FURNACE_BRICK.get().defaultBlockState();
        BlockState chimneyState = RealIndustry.BLAST_FURNACE_CHIMNEY.get().defaultBlockState();

        // 替换主体 4 层（1 主控块 + 32 高炉耐火砖；第 1~3 层中心留空，第 4 层中心封顶）
        for (int dy = 0; dy < 4; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0 && dy < 3) {
                        continue;
                    }
                    BlockPos p = baseCenter.offset(dx, dy, dz);
                    if (p.equals(furnacePos)) {
                        level.setBlock(p, controllerState, Block.UPDATE_ALL);
                    } else {
                        level.setBlock(p, brickState.setValue(BlastFurnaceBrickBlock.BASE, dy == 0), Block.UPDATE_ALL);
                    }
                }
            }
        }

        // 替换顶部 2 块烟囱砖（dy = 4, 5）
        level.setBlock(baseCenter.offset(0, 4, 0), chimneyState, Block.UPDATE_ALL);
        level.setBlock(baseCenter.offset(0, 5, 0), chimneyState, Block.UPDATE_ALL);

        level.playSound(null, furnacePos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 0.95F);
        level.sendParticles(
                ParticleTypes.FLAME,
                furnacePos.getX() + 0.5 + front.getStepX() * 0.55,
                furnacePos.getY() + 0.5,
                furnacePos.getZ() + 0.5 + front.getStepZ() * 0.55,
                14, 0.22, 0.22, 0.22, 0.02
        );
        level.sendParticles(
                ParticleTypes.CAMPFIRE_COSY_SMOKE,
                baseCenter.getX() + 0.5,
                baseCenter.getY() + 6.1,
                baseCenter.getZ() + 0.5,
                8, 0.15, 0.1, 0.15, 0.03
        );
        return true;
    }

    /**
     * 当已组装高炉的任意 1 块部件被破坏/移除时，将其余 33 块自动还原为原版熔炉、耐火砖块和原版砖块。
     */
    public static void disassembleAround(Level level, BlockPos brokenPos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        AssembledMatch match = findAssembledMatch(serverLevel, brokenPos);
        if (match == null) {
            return;
        }

        BlockPos baseCenter = match.baseCenter();
        Direction front = match.front();
        BlockPos controllerPos = baseCenter.relative(front);
        BlockState furnaceState = Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, front);
        BlockState firebrickState = RealIndustry.FIREBRICK_BLOCK.get().defaultBlockState();
        BlockState bricksState = Blocks.BRICKS.defaultBlockState();

        for (int dy = 0; dy < 4; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0 && dy < 3) {
                        continue;
                    }
                    BlockPos p = baseCenter.offset(dx, dy, dz);
                    if (p.equals(brokenPos)) {
                        continue;
                    }
                    BlockState s = serverLevel.getBlockState(p);
                    if (p.equals(controllerPos) && s.is(RealIndustry.BLAST_FURNACE_CONTROLLER.get())) {
                        serverLevel.setBlock(p, furnaceState, Block.UPDATE_ALL);
                    } else if (s.is(RealIndustry.BLAST_FURNACE_BRICK.get())) {
                        serverLevel.setBlock(p, firebrickState, Block.UPDATE_ALL);
                    }
                }
            }
        }

        for (int dy = 4; dy <= 5; dy++) {
            BlockPos p = baseCenter.offset(0, dy, 0);
            if (!p.equals(brokenPos) && serverLevel.getBlockState(p).is(RealIndustry.BLAST_FURNACE_CHIMNEY.get())) {
                serverLevel.setBlock(p, bricksState, Block.UPDATE_ALL);
            }
        }
    }

    private static boolean isValidUnassembledStructure(Level level, BlockPos baseCenter, Direction front) {
        BlockPos furnacePos = baseCenter.relative(front);
        boolean log = !level.isClientSide;

        // 1. 第 1~3 层中心 3 格空气柱 + 4 层主体（1 熔炉 + 32 耐火砖，第 4 层中心封顶）
        for (int dy = 0; dy < 4; dy++) {
            if (dy < 3) {
                BlockPos airPos = baseCenter.offset(0, dy, 0);
                BlockState airState = level.getBlockState(airPos);
                if (!airState.isAir()) {
                    if (log) LOGGER.info("高炉校验失败: 中心空气柱 (0,{},0) {} 实际为 {}", dy, airPos, airState.getBlock());
                    return false;
                }
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0 && dy < 3) {
                        continue;
                    }
                    BlockPos p = baseCenter.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (p.equals(furnacePos)) {
                        if (!s.is(Blocks.FURNACE) || s.getValue(FurnaceBlock.FACING) != front) {
                            if (log) LOGGER.info("高炉校验失败: 熔炉位 {} 实际为 {}", p, s);
                            return false;
                        }
                    } else {
                        if (!s.is(RealIndustry.FIREBRICK_BLOCK.get())) {
                            if (log) LOGGER.info("高炉校验失败: 炉壁 ({},{},{}) {} 期望耐火砖块，实际为 {}", dx, dy, dz, p, s.getBlock());
                            return false;
                        }
                    }
                }
            }
        }

        // 2. 第 4 层正中心上方 2 块原版砖块烟囱
        for (int dy = 4; dy <= 5; dy++) {
            BlockPos cp = baseCenter.offset(0, dy, 0);
            BlockState cs = level.getBlockState(cp);
            if (!cs.is(Blocks.BRICKS)) {
                if (log) LOGGER.info("高炉校验失败: 烟囱 (0,{},0) {} 期望原版砖块，实际为 {}", dy, cp, cs.getBlock());
                return false;
            }
        }
        return true;
    }

    private static AssembledMatch findAssembledMatch(Level level, BlockPos brokenPos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -5; dy <= 0; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos candidateCenter = brokenPos.offset(dx, dy, dz);
                    for (Direction front : Direction.Plane.HORIZONTAL) {
                        if (isAssembledExceptBroken(level, candidateCenter, front, brokenPos)) {
                            return new AssembledMatch(candidateCenter, front);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isAssembledExceptBroken(Level level, BlockPos baseCenter, Direction front, BlockPos brokenPos) {
        BlockPos controllerPos = baseCenter.relative(front);
        boolean brokenBelongsToStructure = false;

        for (int dy = 0; dy < 4; dy++) {
            if (dy < 3 && !level.getBlockState(baseCenter.offset(0, dy, 0)).isAir()) {
                return false;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0 && dy < 3) {
                        continue;
                    }
                    BlockPos p = baseCenter.offset(dx, dy, dz);
                    if (p.equals(brokenPos)) {
                        brokenBelongsToStructure = true;
                        continue;
                    }
                    BlockState s = level.getBlockState(p);
                    if (p.equals(controllerPos)) {
                        if (!s.is(RealIndustry.BLAST_FURNACE_CONTROLLER.get())
                                || s.getValue(BlastFurnaceControllerBlock.FACING) != front) {
                            return false;
                        }
                    } else {
                        if (!s.is(RealIndustry.BLAST_FURNACE_BRICK.get())) {
                            return false;
                        }
                    }
                }
            }
        }

        for (int dy = 4; dy <= 5; dy++) {
            BlockPos p = baseCenter.offset(0, dy, 0);
            if (p.equals(brokenPos)) {
                brokenBelongsToStructure = true;
                continue;
            }
            if (!level.getBlockState(p).is(RealIndustry.BLAST_FURNACE_CHIMNEY.get())) {
                return false;
            }
        }

        return brokenBelongsToStructure;
    }

    public static boolean isBlastFurnacePart(BlockState state) {
        return state.is(RealIndustry.BLAST_FURNACE_CONTROLLER.get())
                || state.is(RealIndustry.BLAST_FURNACE_BRICK.get())
                || state.is(RealIndustry.BLAST_FURNACE_CHIMNEY.get());
    }

    private record AssembledMatch(BlockPos baseCenter, Direction front) {
    }
}
