package df.multiblock;

import df.io.MachinePortConfig;
import df.io.MachinePortSlot;
import df.io.PortMode;
import df.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * 通用多方块 4 方向自动旋转匹配、组装成型、错位粒子指引与无损还原引擎。
 */
public final class MultiblockPattern {

    private static final DustParticleOptions MISMATCH_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0F, 0.22F, 0.12F), 1.4F);

    private static final ThreadLocal<Boolean> DISASSEMBLING = ThreadLocal.withInitial(() -> false);

    private MultiblockPattern() {
    }

    public static boolean isDisassembling() {
        return DISASSEMBLING.get();
    }

    public static boolean isMultiblockBlock(BlockState state) {
        return state.getBlock() instanceof MultiblockControllerBlock
                || state.getBlock() instanceof MultiblockPartBlock
                || state.getBlock() instanceof MultiblockPortBlock;
    }

    /**
     * 玩家用扳手右键任意潜在锚点方块时：
     * 1. 扫描所有锚点方块类型匹配的 MultiblockType；
     * 2. 若任意一台在 4 个水平方向中完全匹配，立即一键成型并返回 true；
     * 3. 若未完全匹配，但玩家确实已经摆出了至少 55% 以上结构（说明正在搭建该机器但漏/错了几块），
     *    在第一处缺失/错误的精确坐标释放醒目红石高亮粒子柱，并在快捷栏上方（ActionBar，不刷聊天栏）
     *    显示精确 1 行指引，返回 true 拦截其他操作。
     */
    public static boolean tryAssembleAny(ServerLevel level, BlockPos anchorPos, Direction clickedFace, Player player) {
        Block clickedBlock = level.getBlockState(anchorPos).getBlock();

        List<Direction> tryDirs = buildCandidateDirections(clickedFace, player);
        MismatchBest bestPartial = null;

        for (MultiblockType type : MultiblockType.values()) {
            if (type.anchorRequiredBlock() != clickedBlock) {
                continue;
            }
            for (Direction facing : tryDirs) {
                CheckResult res = checkStructure(level, anchorPos, facing, type);
                if (res.valid) {
                    assemble(level, anchorPos, facing, type);
                    return true;
                }
                if (res.matchedCount >= 4 && res.totalRequired > 0) {
                    float ratio = (float) res.matchedCount / (float) res.totalRequired;
                    if (ratio >= 0.45F && (bestPartial == null || ratio > bestPartial.ratio)) {
                        bestPartial = new MismatchBest(type, ratio, res.firstMismatchPos, res.expectedBlock);
                    }
                }
            }
        }

        if (bestPartial != null && bestPartial.mismatchPos != null) {
            BlockPos mp = bestPartial.mismatchPos;
            level.sendParticles(MISMATCH_PARTICLE,
                    mp.getX() + 0.5, mp.getY() + 0.5, mp.getZ() + 0.5,
                    18, 0.28, 0.28, 0.28, 0.01);
            level.playSound(null, mp, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6F, 0.75F);
            Component expectedName = bestPartial.expectedBlock == Blocks.AIR
                    ? Component.translatable("hint.realindustry.air")
                    : bestPartial.expectedBlock.getName();
            player.displayClientMessage(
                    Component.translatable("hint.realindustry.multiblock_missing",
                            Component.translatable(bestPartial.type.translationKey()),
                            expectedName,
                            mp.getX(), mp.getY(), mp.getZ()),
                    true
            );
            return true;
        }
        return false;
    }

    private static List<Direction> buildCandidateDirections(Direction clickedFace, Player player) {
        List<Direction> dirs = new ArrayList<>(4);
        if (clickedFace.getAxis().isHorizontal()) {
            dirs.add(clickedFace);
        }
        Direction playerOpposite = player.getDirection().getOpposite();
        if (playerOpposite.getAxis().isHorizontal() && !dirs.contains(playerOpposite)) {
            dirs.add(playerOpposite);
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!dirs.contains(d)) {
                dirs.add(d);
            }
        }
        return dirs;
    }

    public static BlockPos localToWorld(BlockPos anchorPos, Direction facing, MultiblockType type, int rx, int ry, int rz) {
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        int dx = rx - type.anchorX();
        int dy = ry - type.anchorY();
        int dz = rz - type.anchorZ();
        return anchorPos
                .relative(right, dx)
                .relative(Direction.UP, dy)
                .relative(back, dz);
    }

    private static CheckResult checkStructure(Level level, BlockPos anchorPos, Direction facing, MultiblockType type) {
        int matched = 0;
        int total = 0;
        BlockPos firstMismatch = null;
        Block firstExpected = null;

        for (int ry = 0; ry < type.height(); ry++) {
            for (int rz = 0; rz < type.depth(); rz++) {
                for (int rx = 0; rx < type.width(); rx++) {
                    char c = type.charAt(rx, ry, rz);
                    if (c == '.') {
                        continue;
                    }
                    total++;
                    BlockPos wp = localToWorld(anchorPos, facing, type, rx, ry, rz);
                    BlockState actual = level.getBlockState(wp);
                    Block expected = MultiblockType.blockForSymbol(c);
                    boolean ok = (expected == Blocks.AIR) ? actual.isAir() : actual.is(expected);
                    if (ok) {
                        matched++;
                    } else if (firstMismatch == null) {
                        firstMismatch = wp;
                        firstExpected = expected;
                    }
                }
            }
        }
        return new CheckResult(firstMismatch == null, matched, total, firstMismatch, firstExpected);
    }

    public static boolean canPlaceCleanly(Level level, BlockPos anchorPos, Direction facing, MultiblockType type) {
        return findFirstObstruction(level, anchorPos, facing, type) == null;
    }

    @Nullable
    public static BlockPos findFirstObstruction(Level level, BlockPos anchorPos, Direction facing, MultiblockType type) {
        for (int ry = 0; ry < type.height(); ry++) {
            for (int rz = 0; rz < type.depth(); rz++) {
                for (int rx = 0; rx < type.width(); rx++) {
                    char c = type.charAt(rx, ry, rz);
                    if (c == '.') {
                        continue;
                    }
                    BlockPos wp = localToWorld(anchorPos, facing, type, rx, ry, rz);
                    if (!level.isInWorldBounds(wp)) {
                        return wp;
                    }
                    BlockState state = level.getBlockState(wp);
                    if (!state.isAir() && !state.canBeReplaced()) {
                        return wp;
                    }
                }
            }
        }
        return null;
    }

    /**
     * 创造模式一键放置已成型多方块机器：清理内部留空腔体并生成完整主控与外壳部件。
     */
    public static void placeAssembled(ServerLevel level, BlockPos anchorPos, Direction facing, MultiblockType type) {
        for (int ry = 0; ry < type.height(); ry++) {
            for (int rz = 0; rz < type.depth(); rz++) {
                for (int rx = 0; rx < type.width(); rx++) {
                    if (type.charAt(rx, ry, rz) == ' ') {
                        BlockPos wp = localToWorld(anchorPos, facing, type, rx, ry, rz);
                        level.setBlock(wp, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        assemble(level, anchorPos, facing, type);
    }

    private static void assemble(ServerLevel level, BlockPos anchorPos, Direction facing, MultiblockType type) {
        BlockState ctrlState = type.controllerBlock().defaultBlockState()
                .setValue(MultiblockControllerBlock.FACING, facing)
                .setValue(MultiblockControllerBlock.LIT, false);
        MachinePortConfig defaultPorts = new MachinePortConfig(true);
        MultiblockPortBlock.PortStyle portStyle = MultiblockPortBlock.PortStyle.forMachine(type);

        for (int ry = 0; ry < type.height(); ry++) {
            for (int rz = 0; rz < type.depth(); rz++) {
                for (int rx = 0; rx < type.width(); rx++) {
                    char c = type.charAt(rx, ry, rz);
                    if (c == '.' || c == ' ') {
                        continue;
                    }
                    BlockPos wp = localToWorld(anchorPos, facing, type, rx, ry, rz);
                    if (type.isAnchor(rx, ry, rz)) {
                        level.setBlock(wp, ctrlState, Block.UPDATE_ALL);
                    } else {
                        Block origBlock = MultiblockType.blockForSymbol(c);
                        MachinePortSlot portSlot = type.portSlotAt(rx, ry, rz);
                        if (portSlot != null) {
                            BlockState portState = ModBlocks.MULTIBLOCK_PORT.get().defaultBlockState()
                                    .setValue(MultiblockPortBlock.FACING, portSlot.outwardDirection(facing))
                                    .setValue(MultiblockPortBlock.MODE, defaultPorts.getMode(portSlot))
                                    .setValue(MultiblockPortBlock.STYLE, portStyle);
                            level.setBlock(wp, portState, Block.UPDATE_ALL);
                            if (level.getBlockEntity(wp) instanceof MultiblockPartBlockEntity partBe && origBlock != null) {
                                partBe.configure(anchorPos, origBlock, portSlot);
                            }
                        } else {
                            MultiblockPartRole role = type.roleAt(rx, ry, rz);
                            Direction partFacing = type.partFacingAt(facing, rx, ry, rz);
                            BlockState partState = ModBlocks.MULTIBLOCK_PART.get().defaultBlockState()
                                    .setValue(MultiblockPartBlock.FACING, partFacing)
                                    .setValue(MultiblockPartBlock.LIT, false)
                                    .setValue(MultiblockPartBlock.ROLE, role);
                            level.setBlock(wp, partState, Block.UPDATE_ALL);
                            if (level.getBlockEntity(wp) instanceof MultiblockPartBlockEntity partBe && origBlock != null) {
                                partBe.configure(anchorPos, origBlock);
                            }
                        }
                    }
                }
            }
        }

        level.playSound(null, anchorPos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.85F, 0.9F);
        level.sendParticles(
                ParticleTypes.FLAME,
                anchorPos.getX() + 0.5 + facing.getStepX() * 0.6,
                anchorPos.getY() + 0.6,
                anchorPos.getZ() + 0.5 + facing.getStepZ() * 0.6,
                16, 0.35, 0.35, 0.35, 0.02
        );
        level.sendParticles(
                ParticleTypes.CAMPFIRE_COSY_SMOKE,
                anchorPos.getX() + 0.5,
                anchorPos.getY() + type.height() + 0.2,
                anchorPos.getZ() + 0.5,
                10, 0.4, 0.15, 0.4, 0.02
        );
    }

    /**
     * 同步刷新旧存档已成型多方块部件的 ROLE 外观角色与专属接口方块（绝不触发解体，保留原还原方块与数据）。
     */
    public static void syncPartsRoles(Level level, BlockPos controllerPos, Direction facing, MultiblockType type,
                                      MachinePortConfig portConfig) {
        MultiblockPortBlock.PortStyle portStyle = MultiblockPortBlock.PortStyle.forMachine(type);
        for (int ry = 0; ry < type.height(); ry++) {
            for (int rz = 0; rz < type.depth(); rz++) {
                for (int rx = 0; rx < type.width(); rx++) {
                    char c = type.charAt(rx, ry, rz);
                    if (c == '.' || c == ' ' || type.isAnchor(rx, ry, rz)) {
                        continue;
                    }
                    BlockPos wp = localToWorld(controllerPos, facing, type, rx, ry, rz);
                    BlockState st = level.getBlockState(wp);
                    MachinePortSlot portSlot = type.portSlotAt(rx, ry, rz);
                    if (portSlot != null) {
                        Block origBlock = MultiblockType.blockForSymbol(c);
                        Direction outDir = portSlot.outwardDirection(facing);
                        PortMode mode = portConfig.getMode(portSlot);
                        BlockState targetPort = ModBlocks.MULTIBLOCK_PORT.get().defaultBlockState()
                                .setValue(MultiblockPortBlock.FACING, outDir)
                                .setValue(MultiblockPortBlock.MODE, mode)
                                .setValue(MultiblockPortBlock.STYLE, portStyle);
                        if (st.is(ModBlocks.MULTIBLOCK_PART.get())) {
                            Block preserved = origBlock != null ? origBlock : Blocks.AIR;
                            if (level.getBlockEntity(wp) instanceof MultiblockPartBlockEntity oldBe && oldBe.getOriginalBlock() != Blocks.AIR) {
                                preserved = oldBe.getOriginalBlock();
                            }
                            level.setBlock(wp, targetPort, Block.UPDATE_ALL);
                            if (level.getBlockEntity(wp) instanceof MultiblockPartBlockEntity newBe) {
                                newBe.configure(controllerPos, preserved, portSlot);
                            }
                            level.invalidateCapabilities(wp);
                        } else if (st.is(ModBlocks.MULTIBLOCK_PORT.get())) {
                            if (st.getValue(MultiblockPortBlock.FACING) != outDir
                                    || st.getValue(MultiblockPortBlock.MODE) != mode
                                    || st.getValue(MultiblockPortBlock.STYLE) != portStyle) {
                                level.setBlock(wp, targetPort, Block.UPDATE_ALL);
                                level.invalidateCapabilities(wp);
                            }
                        }
                        continue;
                    }

                    MultiblockPartRole expected = type.roleAt(rx, ry, rz);
                    Direction expectedFacing = type.partFacingAt(facing, rx, ry, rz);
                    if (st.is(ModBlocks.MULTIBLOCK_PART.get())) {
                        if (st.getValue(MultiblockPartBlock.ROLE) != expected
                                || st.getValue(MultiblockPartBlock.FACING) != expectedFacing) {
                            level.setBlock(wp, st
                                    .setValue(MultiblockPartBlock.ROLE, expected)
                                    .setValue(MultiblockPartBlock.FACING, expectedFacing), Block.UPDATE_CLIENTS);
                        }
                    } else if (st.isAir() && type == MultiblockType.JAW_CRUSHER && expected == MultiblockPartRole.CRUSHER_JAW) {
                        BlockState jawState = ModBlocks.MULTIBLOCK_PART.get().defaultBlockState()
                                .setValue(MultiblockPartBlock.FACING, expectedFacing)
                                .setValue(MultiblockPartBlock.LIT, false)
                                .setValue(MultiblockPartBlock.ROLE, expected);
                        level.setBlock(wp, jawState, Block.UPDATE_ALL);
                        if (level.getBlockEntity(wp) instanceof MultiblockPartBlockEntity partBe) {
                            partBe.configure(controllerPos, Blocks.AIR);
                        }
                    }
                }
            }
        }
    }

    /**
     * 立即同步 3 个物理接口方块的显示模式并失效其 Capability 缓存，促使相邻管道/线缆实时重连或断开。
     */
    public static void syncPortBlocks(Level level, BlockPos controllerPos, Direction facing, MultiblockType type,
                                      MachinePortConfig portConfig) {
        MultiblockPortBlock.PortStyle portStyle = MultiblockPortBlock.PortStyle.forMachine(type);
        for (MachinePortSlot slot : MachinePortSlot.values()) {
            BlockPos wp = type.portWorldPos(controllerPos, facing, slot);
            BlockState st = level.getBlockState(wp);
            if (st.is(ModBlocks.MULTIBLOCK_PORT.get())) {
                PortMode mode = portConfig.getMode(slot);
                Direction outDir = slot.outwardDirection(facing);
                if (st.getValue(MultiblockPortBlock.MODE) != mode
                        || st.getValue(MultiblockPortBlock.FACING) != outDir
                        || st.getValue(MultiblockPortBlock.STYLE) != portStyle) {
                    level.setBlock(wp, st
                            .setValue(MultiblockPortBlock.FACING, outDir)
                            .setValue(MultiblockPortBlock.MODE, mode)
                            .setValue(MultiblockPortBlock.STYLE, portStyle), Block.UPDATE_ALL);
                }
                level.invalidateCapabilities(wp);
                level.updateNeighborsAt(wp, ModBlocks.MULTIBLOCK_PORT.get());
            }
        }
    }

    /**
     * 同步整台多方块全部部件的 LIT 点燃状态（驱动转炉炉口喷火、窑头炽红、洗矿槽激流等）。
     */
    public static void syncPartsLit(Level level, BlockPos controllerPos, Direction facing, MultiblockType type, boolean lit) {
        for (int ry = 0; ry < type.height(); ry++) {
            for (int rz = 0; rz < type.depth(); rz++) {
                for (int rx = 0; rx < type.width(); rx++) {
                    char c = type.charAt(rx, ry, rz);
                    if (c == '.' || c == ' ' || type.isAnchor(rx, ry, rz)) {
                        continue;
                    }
                    BlockPos wp = localToWorld(controllerPos, facing, type, rx, ry, rz);
                    BlockState s = level.getBlockState(wp);
                    if (s.is(ModBlocks.MULTIBLOCK_PART.get()) && s.getValue(MultiblockPartBlock.LIT) != lit) {
                        level.setBlock(wp, s.setValue(MultiblockPartBlock.LIT, lit), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    /**
     * 当任意外壳部件被破坏时，由主控位置触发整机无损还原。
     */
    public static void disassembleByController(ServerLevel level, BlockPos controllerPos, BlockPos brokenPos) {
        BlockState ctrlState = level.getBlockState(controllerPos);
        if (!(ctrlState.getBlock() instanceof MultiblockControllerBlock ctrlBlock)) {
            return;
        }
        Direction facing = ctrlState.getValue(MultiblockControllerBlock.FACING);
        disassembleUsingMachine(level, controllerPos, facing, ctrlBlock.getMachineType(), brokenPos);
    }

    public static void disassembleUsingMachine(ServerLevel level, BlockPos controllerPos, Direction facing,
                                               MultiblockType type, BlockPos brokenPos) {
        if (DISASSEMBLING.get()) {
            return;
        }
        DISASSEMBLING.set(true);
        try {
            for (int ry = 0; ry < type.height(); ry++) {
                for (int rz = 0; rz < type.depth(); rz++) {
                    for (int rx = 0; rx < type.width(); rx++) {
                        char c = type.charAt(rx, ry, rz);
                        if (c == '.' || c == ' ') {
                            continue;
                        }
                        BlockPos wp = localToWorld(controllerPos, facing, type, rx, ry, rz);
                        if (wp.equals(brokenPos)) {
                            continue;
                        }
                        Block orig = MultiblockType.blockForSymbol(c);
                        if (orig == null || orig == Blocks.AIR) {
                            continue;
                        }
                        BlockState current = level.getBlockState(wp);
                        if (wp.equals(controllerPos)) {
                            if (current.getBlock() instanceof MultiblockControllerBlock) {
                                level.setBlock(wp, orig.defaultBlockState(), Block.UPDATE_ALL);
                            }
                        } else if (current.is(ModBlocks.MULTIBLOCK_PART.get())
                                || current.is(ModBlocks.MULTIBLOCK_PORT.get())) {
                            if (level.getBlockEntity(wp) instanceof MultiblockPartBlockEntity partBe) {
                                if (!controllerPos.equals(partBe.getControllerPos())) {
                                    continue;
                                }
                            }
                            level.setBlock(wp, orig.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }
        } finally {
            DISASSEMBLING.set(false);
        }
    }

    private record CheckResult(boolean valid, int matchedCount, int totalRequired,
                               @Nullable BlockPos firstMismatchPos, @Nullable Block expectedBlock) {
    }

    private record MismatchBest(MultiblockType type, float ratio,
                                @Nullable BlockPos mismatchPos, @Nullable Block expectedBlock) {
    }
}
