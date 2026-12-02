package df.block;

import df.RealIndustry;
import df.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * 工业电网导线方块实体（绝缘电线与裸导线共享）：
 * 1. 零滞留高带宽直通 BFS 电网路由（单次最高 20,000 FE/t，覆盖 192 格连通线网，跨绝缘/裸导线无缝互通）；
 * 2. 电源探活广播机制：凡连通网接有活跃外部电源（哪怕末端空载），整段电网实时维持带电线压（liveTicks = 20）；
 *    一旦断开电源、蓄电池放空或关闭输出面，1 秒后自动失电安全；
 * 3. 裸导线高压触电：通电中的裸导线每 5 tick 主动扫描导线周边 AABB（静止站立亦可靠触发），
 *    造成 4.0F 高压电击伤害、蓝白电火花与电弧爆裂声，触发自定义死亡消息 realindustry:electrocution。
 */
public class ElectricWireBlockEntity extends BlockEntity {

    public static final int MAX_TRANSFER = 20_000;
    private static final int MAX_NETWORK_SCAN = 192;
    private static final int LIVE_HOLD_TICKS = 20;
    private static final float ELECTROCUTION_DAMAGE = 4.0F;

    private static final ResourceKey<DamageType> ELECTROCUTION_DAMAGE_TYPE = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "electrocution")
    );

    private int liveTicks = 0;
    private long lastProbeGameTime = -1L;
    private boolean routing = false;
    private int roundRobinCursor = 0;

    private final IEnergyStorage[] sidedHandlers = new IEnergyStorage[6];

    public ElectricWireBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ELECTRIC_WIRE_BE.get(), pos, state);
        for (Direction dir : Direction.values()) {
            this.sidedHandlers[dir.ordinal()] = new WireInputView(dir);
        }
    }

    public boolean isInsulated() {
        return !(getBlockState().getBlock() instanceof ElectricWireBlock wire) || wire.isInsulated();
    }

    public boolean isLive() {
        return this.liveTicks > 0;
    }

    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return side == null ? this.sidedHandlers[0] : this.sidedHandlers[side.ordinal()];
    }

    /**
     * 接收外部电源输入并即时沿全连通电网路由至所有有需求的用电器，返回实际送达的 FE。
     * 绝不在导线内滞留“死电”，避免拆除丢电与能量自环。
     */
    public int routeEnergyFromExternal(@Nullable BlockPos sourcePos, int maxEnergy, boolean simulate) {
        if (this.level == null || this.level.isClientSide || maxEnergy <= 0 || this.routing) {
            return 0;
        }
        int budget = Math.min(maxEnergy, MAX_TRANSFER);
        this.routing = true;
        try {
            List<ElectricWireBlockEntity> networkWires = new ArrayList<>();
            List<IEnergyStorage> sinks = new ArrayList<>();
            collectNetworkAndSinks(this.level, this.worldPosition, sourcePos, networkWires, sinks);

            // 收到真实通电推送时立即刷新全网带电状态
            if (!simulate) {
                long now = this.level.getGameTime();
                for (ElectricWireBlockEntity w : networkWires) {
                    w.refreshLive(now);
                }
            }

            if (sinks.isEmpty()) {
                return 0;
            }

            int remaining = budget;
            int totalAccepted = 0;
            int count = sinks.size();
            int startIdx = Math.floorMod(this.roundRobinCursor, count);
            int share = Math.max(1, remaining / count);

            // 第一轮公平均分，防止单个近端设备独占全部供电
            for (int i = 0; i < count && remaining > 0; i++) {
                IEnergyStorage sink = sinks.get((startIdx + i) % count);
                int toGive = Math.min(share, remaining);
                int acc = sink.receiveEnergy(toGive, simulate);
                if (acc > 0) {
                    remaining -= acc;
                    totalAccepted += acc;
                }
            }
            // 第二轮余量补满仍未饱和的设备
            if (remaining > 0) {
                for (int i = 0; i < count && remaining > 0; i++) {
                    IEnergyStorage sink = sinks.get((startIdx + i) % count);
                    int acc = sink.receiveEnergy(remaining, simulate);
                    if (acc > 0) {
                        remaining -= acc;
                        totalAccepted += acc;
                    }
                }
            }
            if (!simulate && totalAccepted > 0) {
                this.roundRobinCursor = (startIdx + 1) % count;
            }
            return totalAccepted;
        } finally {
            this.routing = false;
        }
    }

    private void collectNetworkAndSinks(Level level, BlockPos startPos, @Nullable BlockPos excludedSourcePos,
                                        List<ElectricWireBlockEntity> outWires, List<IEnergyStorage> outSinks) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visitedWires = new HashSet<>();
        Set<Long> visitedSinkKeys = new HashSet<>();

        queue.add(startPos);
        visitedWires.add(startPos);

        while (!queue.isEmpty() && visitedWires.size() < MAX_NETWORK_SCAN) {
            BlockPos cur = queue.poll();
            BlockEntity curBe = level.getBlockEntity(cur);
            if (!(curBe instanceof ElectricWireBlockEntity wireBe)) {
                continue;
            }
            outWires.add(wireBe);

            for (Direction dir : Direction.values()) {
                BlockPos np = cur.relative(dir);
                if (visitedWires.contains(np)) {
                    continue;
                }
                BlockEntity nbe = level.getBlockEntity(np);
                if (nbe instanceof ElectricWireBlockEntity) {
                    visitedWires.add(np);
                    queue.add(np);
                    continue;
                }
                // 跳过本次供电来源方块本身，杜绝蓄电池自输出又自回灌死循环
                if (excludedSourcePos != null && np.equals(excludedSourcePos)) {
                    continue;
                }
                if (nbe instanceof CreativeBatteryBlockEntity) {
                    continue;
                }
                IEnergyStorage sink = level.getCapability(Capabilities.EnergyStorage.BLOCK, np, dir.getOpposite());
                if (sink != null && sink.canReceive()) {
                    long key = np.asLong() ^ ((long) dir.getOpposite().ordinal() << 58);
                    if (visitedSinkKeys.add(key)) {
                        outSinks.add(sink);
                    }
                }
            }
        }
    }

    private void refreshLive(long gameTime) {
        this.liveTicks = LIVE_HOLD_TICKS;
        this.lastProbeGameTime = gameTime;
        syncPoweredState(true);
    }

    private void syncPoweredState(boolean powered) {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(ElectricWireBlock.POWERED) && state.getValue(ElectricWireBlock.POWERED) != powered) {
            this.level.setBlock(this.worldPosition, state.setValue(ElectricWireBlock.POWERED, powered), 3);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ElectricWireBlockEntity be) {
        long gameTime = level.getGameTime();

        // 1. 兼容第三方不主动 push 的外部发电机：每 2 tick 拉电直通全网
        if ((gameTime & 1L) == 0L) {
            be.pullFromPassiveExternalSources(level, pos);
        }

        // 2. 电源线压探活：每 5 tick 检测紧邻活跃外部电源并一次广播点亮整张连通电网（空载同样带高压电！）
        if (gameTime % 5L == 0L && be.lastProbeGameTime != gameTime && be.hasLiveExternalSourceNeighbor(level, pos)) {
            be.broadcastLiveVoltage(level, pos, gameTime);
        }

        // 3. 维护断电自动失电倒计时
        if (be.liveTicks > 0) {
            be.liveTicks--;
            if (be.liveTicks == 0) {
                be.syncPoweredState(false);
            }
        } else if (state.hasProperty(ElectricWireBlock.POWERED) && state.getValue(ElectricWireBlock.POWERED)) {
            be.syncPoweredState(false);
        }

        // 4. 通电裸导线主动服务端触电检测（每 5 tick 扫描紧贴导线的 AABB，静止站立同样可靠电击！）
        if (!be.isInsulated() && be.liveTicks > 0 && gameTime % 5L == 0L) {
            be.tickBareWireElectrocution(level, pos, state);
        }
    }

    private void pullFromPassiveExternalSources(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos np = pos.relative(dir);
            BlockEntity nbe = level.getBlockEntity(np);
            // 排除导线以及本模组自身已主动推送的电源，避免重复扫描
            if (nbe instanceof ElectricWireBlockEntity
                    || nbe instanceof CreativeBatteryBlockEntity
                    || nbe instanceof BatteryBlockEntity) {
                continue;
            }
            IEnergyStorage source = level.getCapability(Capabilities.EnergyStorage.BLOCK, np, dir.getOpposite());
            if (source != null && source.canExtract() && source.getEnergyStored() > 0) {
                int avail = source.extractEnergy(MAX_TRANSFER, true);
                if (avail > 0) {
                    int routed = routeEnergyFromExternal(np, avail, false);
                    if (routed > 0) {
                        source.extractEnergy(routed, false);
                    }
                }
            }
        }
    }

    private boolean hasLiveExternalSourceNeighbor(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos np = pos.relative(dir);
            BlockEntity nbe = level.getBlockEntity(np);
            if (nbe instanceof ElectricWireBlockEntity) {
                continue;
            }
            if (nbe instanceof CreativeBatteryBlockEntity) {
                return true;
            }
            IEnergyStorage src = level.getCapability(Capabilities.EnergyStorage.BLOCK, np, dir.getOpposite());
            if (src != null && src.canExtract() && src.getEnergyStored() > 0) {
                return true;
            }
        }
        return false;
    }

    private void broadcastLiveVoltage(Level level, BlockPos startPos, long gameTime) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(startPos);
        visited.add(startPos);

        while (!queue.isEmpty() && visited.size() < MAX_NETWORK_SCAN) {
            BlockPos cur = queue.poll();
            if (!(level.getBlockEntity(cur) instanceof ElectricWireBlockEntity w)) {
                continue;
            }
            if (w.lastProbeGameTime == gameTime) {
                continue;
            }
            w.refreshLive(gameTime);
            for (Direction dir : Direction.values()) {
                BlockPos np = cur.relative(dir);
                if (!visited.contains(np) && level.getBlockEntity(np) instanceof ElectricWireBlockEntity) {
                    visited.add(np);
                    queue.add(np);
                }
            }
        }
    }

    private void tickBareWireElectrocution(Level level, BlockPos pos, BlockState state) {
        // 按导线实际碰撞外包盒微扩 0.08 格（贴身经过、踩在上方、紧贴侧面均稳定命中，不会隔空误伤）
        double minX = state.getValue(ElectricWireBlock.WEST) ? 0.0D : 6.5D / 16.0D;
        double maxX = state.getValue(ElectricWireBlock.EAST) ? 1.0D : 9.5D / 16.0D;
        double minY = state.getValue(ElectricWireBlock.DOWN) ? 0.0D : 6.5D / 16.0D;
        double maxY = state.getValue(ElectricWireBlock.UP) ? 1.0D : 9.5D / 16.0D;
        double minZ = state.getValue(ElectricWireBlock.NORTH) ? 0.0D : 6.5D / 16.0D;
        double maxZ = state.getValue(ElectricWireBlock.SOUTH) ? 1.0D : 9.5D / 16.0D;

        AABB shockBox = new AABB(
                pos.getX() + minX - 0.08D, pos.getY() + minY - 0.08D, pos.getZ() + minZ - 0.08D,
                pos.getX() + maxX + 0.08D, pos.getY() + maxY + 0.08D, pos.getZ() + maxZ + 0.08D
        );
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, shockBox, LivingEntity::isAlive);
        for (LivingEntity victim : victims) {
            tryElectrocuteEntity(level, pos, victim);
        }
    }

    public void tryElectrocuteEntity(Level level, BlockPos pos, LivingEntity living) {
        if (level.isClientSide || isInsulated() || this.liveTicks <= 0 || !living.isAlive()) {
            return;
        }
        DamageSource source = level.registryAccess().registry(Registries.DAMAGE_TYPE)
                .flatMap(reg -> reg.getHolder(ELECTROCUTION_DAMAGE_TYPE))
                .map(DamageSource::new)
                .orElseGet(() -> level.damageSources().lightningBolt());
        if (living.hurt(source, ELECTROCUTION_DAMAGE) && level instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.55F, 2.0F);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    living.getX(), living.getY() + living.getBbHeight() * 0.5D, living.getZ(),
                    10, 0.28D, 0.35D, 0.28D, 0.12D);
        }
    }

    private final class WireInputView implements IEnergyStorage {
        private final Direction side;

        private WireInputView(Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            BlockPos sourcePos = ElectricWireBlockEntity.this.worldPosition.relative(this.side);
            return routeEnergyFromExternal(sourcePos, toReceive, simulate);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return MAX_TRANSFER;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
