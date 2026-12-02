package df.block;

import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * 创造电池方块实体：
 * - 对外暴露无限 FE 输出的 IEnergyStorage；
 * - 每 tick 主动向全部 6 个方向相邻 FE 设备或电线推送最高 100,000 FE/t，且电量永不消耗。
 */
public class CreativeBatteryBlockEntity extends BlockEntity {

    public static final int PUSH_PER_SIDE_PER_TICK = 100_000;

    /** 无损无限输出能源单例视图（方块与物品均可安全复用）。 */
    public static final IEnergyStorage INFINITE_ENERGY = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return Math.max(0, toExtract);
        }

        @Override
        public int getEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int getMaxEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    public CreativeBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CREATIVE_BATTERY_BE.get(), pos, state);
    }

    public IEnergyStorage getEnergyStorage() {
        return INFINITE_ENERGY;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CreativeBatteryBlockEntity be) {
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            BlockEntity neighborBe = level.getBlockEntity(neighborPos);
            if (neighborBe instanceof CreativeBatteryBlockEntity) {
                continue;
            }
            if (neighborBe instanceof ElectricWireBlockEntity wire) {
                // 直接经电线路由推向全连通电网，并顺带点亮整网线压
                wire.routeEnergyFromExternal(pos, PUSH_PER_SIDE_PER_TICK, false);
                continue;
            }
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, neighborPos, dir.getOpposite());
            if (target != null && target.canReceive()) {
                target.receiveEnergy(PUSH_PER_SIDE_PER_TICK, false);
            }
        }
    }
}
