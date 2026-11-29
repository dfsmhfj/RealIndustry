package df;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 焦炉多方块结构（3x3x3 中空耐火砖块）的检测、组装与解体工具。
 */
public final class CokeOvenMultiblock {

    private CokeOvenMultiblock() {
    }

    /**
     * 当玩家使用扳手右键某块耐火砖块时，检测其是否属于一个完整的 3x3x3 中空耐火砖结构；
     * 若匹配则组装焦炉并更新 26 块砖的纹理（正面中心变为焦炉主控块，其余 25 块变为焦炉成型砖）。
     */
    public static boolean tryAssemble(ServerLevel level, BlockPos clickedPos, Direction clickedFace, Player player) {
        BlockPos center = findValidHollowCenter(level, clickedPos);
        if (center == null) {
            return false;
        }

        // 优先以点击的水平面作为焦炉朝向；若点击顶面/底面，则朝向玩家
        Direction front = clickedFace.getAxis().isHorizontal()
                ? clickedFace
                : player.getDirection().getOpposite();
        BlockPos controllerPos = center.relative(front);

        BlockState controllerState = RealIndustry.COKE_OVEN_CONTROLLER.get().defaultBlockState()
                .setValue(CokeOvenControllerBlock.FACING, front)
                .setValue(CokeOvenControllerBlock.LIT, false);
        BlockState shellState = RealIndustry.COKE_OVEN_BRICK.get().defaultBlockState();
        MachinePortConfig defaultCfg = new MachinePortConfig(false);

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos p = center.offset(dx, dy, dz);
                    if (p.equals(controllerPos)) {
                        level.setBlock(p, controllerState, Block.UPDATE_ALL);
                    } else {
                        level.setBlock(p, shellState, Block.UPDATE_ALL);
                    }
                }
            }
        }
        syncPortBlocks(level, controllerPos, front, defaultCfg);

        level.playSound(null, controllerPos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.05F);
        level.sendParticles(
                ParticleTypes.FLAME,
                controllerPos.getX() + 0.5 + front.getStepX() * 0.55,
                controllerPos.getY() + 0.5,
                controllerPos.getZ() + 0.5 + front.getStepZ() * 0.55,
                10, 0.2, 0.2, 0.2, 0.02
        );
        return true;
    }

    @org.jetbrains.annotations.Nullable
    public static BlockPos findFirstObstruction(Level level, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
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
        return null;
    }

    /**
     * 创造模式一键放置已成型 3x3x3 中空焦炉。
     */
    public static void placeAssembled(ServerLevel level, BlockPos center, Direction front) {
        BlockPos controllerPos = center.relative(front);
        BlockState controllerState = RealIndustry.COKE_OVEN_CONTROLLER.get().defaultBlockState()
                .setValue(CokeOvenControllerBlock.FACING, front)
                .setValue(CokeOvenControllerBlock.LIT, false);
        BlockState shellState = RealIndustry.COKE_OVEN_BRICK.get().defaultBlockState();

        level.setBlock(center, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos p = center.offset(dx, dy, dz);
                    level.setBlock(p, p.equals(controllerPos) ? controllerState : shellState, Block.UPDATE_ALL);
                }
            }
        }
        syncPortBlocks(level, controllerPos, front, new MachinePortConfig(false));

        level.playSound(null, controllerPos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.05F);
        level.sendParticles(
                ParticleTypes.FLAME,
                controllerPos.getX() + 0.5 + front.getStepX() * 0.55,
                controllerPos.getY() + 0.5,
                controllerPos.getZ() + 0.5 + front.getStepZ() * 0.55,
                10, 0.2, 0.2, 0.2, 0.02
        );
    }

    /**
     * 当焦炉的任意一块（主控块或成型砖）被破坏/移除时，将其所属 3x3x3 焦炉的其余 25 块全部还原为普通耐火砖块。
     */
    public static void disassembleAround(Level level, BlockPos brokenPos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos center = findAssembledCenter(serverLevel, brokenPos);
        if (center == null) {
            return;
        }

        BlockState firebrickState = RealIndustry.FIREBRICK_BLOCK.get().defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos p = center.offset(dx, dy, dz);
                    if (p.equals(brokenPos)) {
                        continue;
                    }
                    BlockState s = serverLevel.getBlockState(p);
                    if (isCokeOvenPart(s)) {
                        serverLevel.setBlock(p, firebrickState, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private static BlockPos findValidHollowCenter(Level level, BlockPos clickedPos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos candidate = clickedPos.offset(dx, dy, dz);
                    if (isValidUnassembledStructure(level, candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private static boolean isValidUnassembledStructure(Level level, BlockPos center) {
        if (!level.getBlockState(center).isAir()) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    if (!level.getBlockState(center.offset(dx, dy, dz)).is(RealIndustry.FIREBRICK_BLOCK.get())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static BlockPos findAssembledCenter(Level level, BlockPos brokenPos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos candidate = brokenPos.offset(dx, dy, dz);
                    if (isAssembledExceptBroken(level, candidate, brokenPos)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private static boolean isAssembledExceptBroken(Level level, BlockPos center, BlockPos brokenPos) {
        if (!level.getBlockState(center).isAir()) {
            return false;
        }
        int parts = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos p = center.offset(dx, dy, dz);
                    if (p.equals(brokenPos)) {
                        continue;
                    }
                    if (isCokeOvenPart(level.getBlockState(p))) {
                        parts++;
                    }
                }
            }
        }
        return parts == 25;
    }

    public static BlockPos portWorldPos(BlockPos controllerPos, Direction front, MachinePortSlot slot) {
        BlockPos center = controllerPos.relative(front.getOpposite());
        return center.relative(slot.outwardDirection(front));
    }

    /**
     * 将焦炉中层左/右/后 3 格耐火砖同步为带状态显示与物品 Capability 转发的窑炉接口方块（兼容旧存档热升级）。
     */
    public static void syncPortBlocks(Level level, BlockPos controllerPos, Direction front, MachinePortConfig config) {
        for (MachinePortSlot slot : MachinePortSlot.values()) {
            BlockPos wp = portWorldPos(controllerPos, front, slot);
            BlockState st = level.getBlockState(wp);
            if (!st.is(RealIndustry.COKE_OVEN_BRICK.get()) && !KilnPortBlock.isCokeOvenPort(st)) {
                continue;
            }
            Direction outDir = slot.outwardDirection(front);
            KilnPortBlock.KilnMode km = KilnPortBlock.KilnMode.fromPortMode(config.getMode(slot));
            BlockState target = ModBlocks.KILN_PORT.get().defaultBlockState()
                    .setValue(KilnPortBlock.FACING, outDir)
                    .setValue(KilnPortBlock.MODE, km)
                    .setValue(KilnPortBlock.KIND, KilnPortBlock.KilnKind.COKE_OVEN);
            if (!st.equals(target)) {
                level.setBlock(wp, target, Block.UPDATE_ALL);
            }
            level.invalidateCapabilities(wp);
            level.updateNeighborsAt(wp, ModBlocks.KILN_PORT.get());
        }
    }

    public static boolean isCokeOvenPart(BlockState state) {
        return state.is(RealIndustry.COKE_OVEN_CONTROLLER.get())
                || state.is(RealIndustry.COKE_OVEN_BRICK.get())
                || KilnPortBlock.isCokeOvenPort(state);
    }
}
