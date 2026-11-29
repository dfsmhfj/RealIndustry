package df;

import com.mojang.logging.LogUtils;
import df.block.KilnPortBlock;
import df.io.MachinePortConfig;
import df.io.MachinePortSlot;
import df.registry.ModBlocks;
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
     * 当玩家使用扳手右键最底层原版熔炉时，校验结构并组装高炉；
     * 若周围已摆放至少 10 块耐火砖但尚未完整，精准在缺失格释放红石粒子并在 ActionBar 提示。
     */
    public static boolean tryAssemble(ServerLevel level, BlockPos furnacePos, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.player.Player player) {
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
            if (player != null) {
                emitHintIfPartiallyBuilt(level, baseCenter, front, furnacePos, player);
            }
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
        syncPortBlocks(level, furnacePos, front, new MachinePortConfig(false));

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

    @org.jetbrains.annotations.Nullable
    public static BlockPos findFirstObstruction(Level level, BlockPos baseCenter) {
        for (int dy = 0; dy < 4; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = baseCenter.offset(dx, dy, dz);
                    if (!level.isInWorldBounds(p)) {
                        return p;
                    }
                    BlockState state = level.getBlockState(p);
                    if (!state.isAir() && !state.canBeReplaced()) {
                        return p;
                    }
                }
            }
        }
        for (int dy = 4; dy <= 5; dy++) {
            BlockPos cp = baseCenter.offset(0, dy, 0);
            if (!level.isInWorldBounds(cp)) {
                return cp;
            }
            BlockState state = level.getBlockState(cp);
            if (!state.isAir() && !state.canBeReplaced()) {
                return cp;
            }
        }
        return null;
    }

    /**
     * 创造模式一键放置已成型多方块高炉及 2 格顶部烟囱。
     */
    public static void placeAssembled(ServerLevel level, BlockPos baseCenter, Direction front) {
        BlockPos controllerPos = baseCenter.relative(front);
        BlockState controllerState = RealIndustry.BLAST_FURNACE_CONTROLLER.get().defaultBlockState()
                .setValue(BlastFurnaceControllerBlock.FACING, front)
                .setValue(BlastFurnaceControllerBlock.LIT, false);
        BlockState brickState = RealIndustry.BLAST_FURNACE_BRICK.get().defaultBlockState();
        BlockState chimneyState = RealIndustry.BLAST_FURNACE_CHIMNEY.get().defaultBlockState();

        for (int dy = 0; dy < 3; dy++) {
            level.setBlock(baseCenter.offset(0, dy, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int dy = 0; dy < 4; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0 && dy < 3) {
                        continue;
                    }
                    BlockPos p = baseCenter.offset(dx, dy, dz);
                    if (p.equals(controllerPos)) {
                        level.setBlock(p, controllerState, Block.UPDATE_ALL);
                    } else {
                        level.setBlock(p, brickState.setValue(BlastFurnaceBrickBlock.BASE, dy == 0), Block.UPDATE_ALL);
                    }
                }
            }
        }
        level.setBlock(baseCenter.offset(0, 4, 0), chimneyState, Block.UPDATE_ALL);
        level.setBlock(baseCenter.offset(0, 5, 0), chimneyState, Block.UPDATE_ALL);
        syncPortBlocks(level, controllerPos, front, new MachinePortConfig(false));

        level.playSound(null, controllerPos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 0.95F);
        level.sendParticles(
                ParticleTypes.FLAME,
                controllerPos.getX() + 0.5 + front.getStepX() * 0.55,
                controllerPos.getY() + 0.5,
                controllerPos.getZ() + 0.5 + front.getStepZ() * 0.55,
                14, 0.22, 0.22, 0.22, 0.02
        );
        level.sendParticles(
                ParticleTypes.CAMPFIRE_COSY_SMOKE,
                baseCenter.getX() + 0.5,
                baseCenter.getY() + 6.1,
                baseCenter.getZ() + 0.5,
                8, 0.15, 0.1, 0.15, 0.03
        );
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
                    } else if (s.is(RealIndustry.BLAST_FURNACE_BRICK.get()) || KilnPortBlock.isBlastFurnacePort(s)) {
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

    private static void emitHintIfPartiallyBuilt(ServerLevel level, BlockPos baseCenter, Direction front,
                                                 BlockPos furnacePos, net.minecraft.world.entity.player.Player player) {
        int matched = 0;
        BlockPos firstPos = null;
        Block firstExpected = null;
        for (int dy = 0; dy < 4; dy++) {
            if (dy < 3) {
                BlockPos airPos = baseCenter.offset(0, dy, 0);
                if (level.getBlockState(airPos).isAir()) {
                    matched++;
                } else if (firstPos == null) {
                    firstPos = airPos;
                    firstExpected = Blocks.AIR;
                }
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0 && dy < 3) continue;
                    BlockPos p = baseCenter.offset(dx, dy, dz);
                    if (p.equals(furnacePos)) {
                        matched++;
                        continue;
                    }
                    if (level.getBlockState(p).is(RealIndustry.FIREBRICK_BLOCK.get())) {
                        matched++;
                    } else if (firstPos == null) {
                        firstPos = p;
                        firstExpected = RealIndustry.FIREBRICK_BLOCK.get();
                    }
                }
            }
        }
        for (int dy = 4; dy <= 5; dy++) {
            BlockPos cp = baseCenter.offset(0, dy, 0);
            if (level.getBlockState(cp).is(Blocks.BRICKS)) {
                matched++;
            } else if (firstPos == null) {
                firstPos = cp;
                firstExpected = Blocks.BRICKS;
            }
        }
        if (matched >= 10 && firstPos != null && firstExpected != null) {
            level.sendParticles(
                    new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1.0F, 0.25F, 0.1F), 1.4F),
                    firstPos.getX() + 0.5, firstPos.getY() + 0.5, firstPos.getZ() + 0.5,
                    18, 0.28, 0.28, 0.28, 0.01);
            level.playSound(null, firstPos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6F, 0.75F);
            var expectedName = firstExpected == Blocks.AIR
                    ? net.minecraft.network.chat.Component.translatable("hint.realindustry.air")
                    : firstExpected.getName();
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("hint.realindustry.multiblock_missing",
                            net.minecraft.network.chat.Component.translatable("container.realindustry.blast_furnace"),
                            expectedName, firstPos.getX(), firstPos.getY(), firstPos.getZ()),
                    true);
        }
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
                        if (!s.is(RealIndustry.BLAST_FURNACE_BRICK.get()) && !KilnPortBlock.isBlastFurnacePort(s)) {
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

    public static BlockPos portWorldPos(BlockPos controllerPos, Direction front, MachinePortSlot slot) {
        BlockPos baseCenter = controllerPos.relative(front.getOpposite());
        return baseCenter.relative(slot.outwardDirection(front));
    }

    /**
     * 将高炉底层左/右/后 3 格耐火砖同步为带状态显示与纯物品 Capability 转发的窑炉接口方块（兼容旧存档热升级）。
     */
    public static void syncPortBlocks(Level level, BlockPos controllerPos, Direction front, MachinePortConfig config) {
        for (MachinePortSlot slot : MachinePortSlot.values()) {
            BlockPos wp = portWorldPos(controllerPos, front, slot);
            BlockState st = level.getBlockState(wp);
            if (!st.is(RealIndustry.BLAST_FURNACE_BRICK.get()) && !KilnPortBlock.isBlastFurnacePort(st)) {
                continue;
            }
            Direction outDir = slot.outwardDirection(front);
            KilnPortBlock.KilnMode km = KilnPortBlock.KilnMode.fromPortMode(config.getMode(slot));
            BlockState target = ModBlocks.KILN_PORT.get().defaultBlockState()
                    .setValue(KilnPortBlock.FACING, outDir)
                    .setValue(KilnPortBlock.MODE, km)
                    .setValue(KilnPortBlock.KIND, KilnPortBlock.KilnKind.BLAST_FURNACE);
            if (!st.equals(target)) {
                level.setBlock(wp, target, Block.UPDATE_ALL);
            }
            level.invalidateCapabilities(wp);
            level.updateNeighborsAt(wp, ModBlocks.KILN_PORT.get());
        }
    }

    public static boolean isBlastFurnacePart(BlockState state) {
        return state.is(RealIndustry.BLAST_FURNACE_CONTROLLER.get())
                || state.is(RealIndustry.BLAST_FURNACE_BRICK.get())
                || state.is(RealIndustry.BLAST_FURNACE_CHIMNEY.get())
                || KilnPortBlock.isBlastFurnacePort(state);
    }

    private record AssembledMatch(BlockPos baseCenter, Direction front) {
    }
}
