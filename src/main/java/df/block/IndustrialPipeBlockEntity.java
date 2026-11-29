package df.block;

import df.registry.ModBlocks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Mekanism 风格工业管道方块实体：
 * - 逐面维护 PipeConnection（NONE / NORMAL / PULL / PUSH）与手动断开标记（blocked）；
 * - PULL（抽取）：主动从相邻容器抽取流体；
 * - PUSH（注入）：主动向相邻容器注入流体；
 * - NORMAL（普通）：相邻管道间按液量差自动均衡，容器侧允许外部推入/被动流通；
 * - NONE（不连接）：彻底切断视觉连接臂、碰撞箱与流体 Capability。
 * 通过 ModelData 将 6 向精确连接形态同步至客户端动态管道模型，零 BlockState 状态爆炸。
 */
public class IndustrialPipeBlockEntity extends BlockEntity {

    public static final int CAPACITY = 2000;
    public static final int TRANSFER_INTERVAL = 5;

    /** 客户端动态模型数据键：6 个方向（按 Direction.ordinal()）的精确连接形态。 */
    public static final ModelProperty<PipeConnection[]> CONNECTIONS_PROPERTY = new ModelProperty<>();

    private final PipeConnection[] connections = new PipeConnection[6];
    private final boolean[] manuallyDisconnected = new boolean[6];
    private final Map<Direction, IFluidHandler> sidedHandlers = new EnumMap<>(Direction.class);
    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    public IndustrialPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INDUSTRIAL_PIPE_BE.get(), pos, state);
        for (Direction dir : Direction.values()) {
            connections[dir.ordinal()] = PipeConnection.NONE;
            manuallyDisconnected[dir.ordinal()] = false;
            sidedHandlers.put(dir, new SidedFluidHandler(dir));
        }
    }

    public int getTransferRate() {
        Block b = getBlockState().getBlock();
        if (b == ModBlocks.STEEL_PIPE.get()) return 1000;
        if (b == ModBlocks.BRONZE_PIPE.get()) return 500;
        return 250;
    }

    public PipeConnection getConnection(Direction dir) {
        return this.connections[dir.ordinal()];
    }

    public boolean isManuallyDisconnected(Direction dir) {
        return this.manuallyDisconnected[dir.ordinal()];
    }

    public PipeConnection[] copyConnections() {
        return this.connections.clone();
    }

    /**
     * 根据周边实际邻居方块自动刷新各方向的连接状态（不覆盖玩家已设置的 PULL/PUSH 或手动断开 NONE）。
     */
    public void refreshConnections(Level level) {
        boolean changed = false;
        BlockState state = getBlockState();
        BlockState updated = state;

        for (Direction dir : Direction.values()) {
            int idx = dir.ordinal();
            BlockPos neighborPos = this.worldPosition.relative(dir);
            boolean neighborIsPipe = level.getBlockState(neighborPos).getBlock() instanceof IndustrialPipeBlock;
            boolean neighborIsDevice = !neighborIsPipe && IndustrialPipeBlock.isFluidDevice(level, neighborPos, dir.getOpposite());

            PipeConnection cur = this.connections[idx];
            PipeConnection next = cur;

            if (neighborIsPipe) {
                boolean neighborBlocked = level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity nbe
                        && nbe.isManuallyDisconnected(dir.getOpposite());
                if (this.manuallyDisconnected[idx] || neighborBlocked) {
                    next = PipeConnection.NONE;
                } else {
                    next = PipeConnection.NORMAL;
                }
            } else if (neighborIsDevice) {
                if (this.manuallyDisconnected[idx]) {
                    next = PipeConnection.NONE;
                } else if (cur == PipeConnection.NONE) {
                    next = PipeConnection.NORMAL;
                }
            } else {
                // 邻居已移除，自动清掉旧模式与手动断开标记，方便以后放新机器重新自动连上
                next = PipeConnection.NONE;
                if (this.manuallyDisconnected[idx]) {
                    this.manuallyDisconnected[idx] = false;
                    changed = true;
                }
            }

            if (next != cur) {
                this.connections[idx] = next;
                changed = true;
            }
            updated = updated.setValue(IndustrialPipeBlock.propertyFor(dir), next.isConnected());
        }

        updated = IndustrialPipeBlock.computeJunction(level, this.worldPosition, updated, this.connections);

        if (changed) {
            setChanged();
            level.invalidateCapabilities(this.worldPosition);
        }
        if (!updated.equals(state)) {
            level.setBlock(this.worldPosition, updated, Block.UPDATE_ALL);
        } else if (changed) {
            level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    /**
     * 扳手右键连接处（或点核心对应面重连）时的 MEK 风格状态切换：
     * - 连机器/储罐/泵：NORMAL -> PULL（抽取，变大）-> PUSH（注入，变小）-> NONE（不连接，删除连接处）-> NORMAL（重连）；
     * - 连相邻管道：NORMAL <-> NONE（双向同步断开/恢复）。
     * @return 切换后的新状态；若该方向无相邻可连接对象返回 null。
     */
    @Nullable
    public PipeConnection wrenchToggleSide(Level level, Direction dir) {
        BlockPos neighborPos = this.worldPosition.relative(dir);
        boolean neighborIsPipe = level.getBlockState(neighborPos).getBlock() instanceof IndustrialPipeBlock;
        boolean neighborIsDevice = !neighborIsPipe && IndustrialPipeBlock.isFluidDevice(level, neighborPos, dir.getOpposite());

        if (!neighborIsPipe && !neighborIsDevice) {
            return null;
        }

        int idx = dir.ordinal();
        PipeConnection cur = this.connections[idx];
        PipeConnection next;

        if (neighborIsPipe) {
            next = cur.nextForPipe();
            this.connections[idx] = next;
            this.manuallyDisconnected[idx] = (next == PipeConnection.NONE);
            // 同步更新相邻管道的对面连接状态
            if (level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity nbe) {
                int oppIdx = dir.getOpposite().ordinal();
                nbe.connections[oppIdx] = next;
                nbe.manuallyDisconnected[oppIdx] = (next == PipeConnection.NONE);
                nbe.setChanged();
                nbe.syncStateAndClient(level);
            }
        } else {
            next = cur.nextForDevice();
            this.connections[idx] = next;
            this.manuallyDisconnected[idx] = (next == PipeConnection.NONE);
        }

        setChanged();
        syncStateAndClient(level);
        return next;
    }

    private void syncStateAndClient(Level level) {
        BlockState state = getBlockState();
        BlockState updated = state;
        for (Direction d : Direction.values()) {
            updated = updated.setValue(IndustrialPipeBlock.propertyFor(d), this.connections[d.ordinal()].isConnected());
        }
        updated = IndustrialPipeBlock.computeJunction(level, this.worldPosition, updated, this.connections);
        level.invalidateCapabilities(this.worldPosition);
        if (!updated.equals(state)) {
            level.setBlock(this.worldPosition, updated, Block.UPDATE_ALL);
        }
        level.sendBlockUpdated(this.worldPosition, updated, updated, Block.UPDATE_ALL);
        level.updateNeighborsAt(this.worldPosition, updated.getBlock());
    }

    @Nullable
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        if (side == null) {
            return this.tank;
        }
        return getConnection(side) == PipeConnection.NONE ? null : this.sidedHandlers.get(side);
    }

    public FluidTank getTank() {
        return this.tank;
    }

    public static <T extends BlockEntity> BlockEntityTicker<T> ticker() {
        return (level, pos, state, be) -> {
            if (!level.isClientSide && be instanceof IndustrialPipeBlockEntity pipe) {
                pipe.serverTick(level, pos);
            }
        };
    }

    private void serverTick(Level level, BlockPos pos) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), TRANSFER_INTERVAL) != 0) {
            return;
        }
        int rate = getTransferRate();

        // 1. PULL（抽取）：从相邻容器主动抽入本管道
        for (Direction dir : Direction.values()) {
            if (getConnection(dir) != PipeConnection.PULL || this.tank.getSpace() <= 0) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            if (level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity) {
                continue;
            }
            IFluidHandler source = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, dir.getOpposite());
            if (source != null && source != this.tank) {
                FluidUtil.tryFluidTransfer(this.tank, source, Math.min(rate, this.tank.getSpace()), true);
            }
        }

        // 2. 管网均衡：在已连接（NORMAL）的相邻管道间按液量差自动扩散，断开（NONE）方向严禁流通
        for (Direction dir : Direction.values()) {
            if (getConnection(dir) != PipeConnection.NORMAL) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            if (!(level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity neighbor)) {
                continue;
            }
            if (neighbor.getConnection(dir.getOpposite()) != PipeConnection.NORMAL) {
                continue;
            }
            int difference = this.tank.getFluidAmount() - neighbor.tank.getFluidAmount();
            if (difference <= 1) {
                continue;
            }
            FluidStack current = this.tank.getFluid();
            FluidStack other = neighbor.tank.getFluid();
            if (!other.isEmpty() && !FluidStack.isSameFluidSameComponents(current, other)) {
                continue;
            }
            int amount = Math.min(rate, Math.max(1, difference / 2));
            FluidUtil.tryFluidTransfer(neighbor.tank, this.tank, amount, true);
        }

        // 3. PUSH（注入）：向相邻容器主动高压推出流体
        for (Direction dir : Direction.values()) {
            if (getConnection(dir) != PipeConnection.PUSH || this.tank.isEmpty()) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            if (level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity) {
                continue;
            }
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, dir.getOpposite());
            if (target != null && target != this.tank) {
                FluidUtil.tryFluidTransfer(target, this.tank, rate, true);
            }
        }
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder()
                .with(CONNECTIONS_PROPERTY, copyConnections())
                .build();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        this.tank.writeToNBT(registries, tag);
        int packedConn = 0;
        int packedBlocked = 0;
        for (Direction dir : Direction.values()) {
            int i = dir.ordinal();
            packedConn |= (this.connections[i].code() & 3) << (i * 2);
            if (this.manuallyDisconnected[i]) {
                packedBlocked |= (1 << i);
            }
        }
        tag.putInt("PipeConns", packedConn);
        tag.putInt("PipeBlocked", packedBlocked);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tank.readFromNBT(registries, tag);
        if (tag.contains("PipeConns")) {
            int packedConn = tag.getInt("PipeConns");
            int packedBlocked = tag.getInt("PipeBlocked");
            for (Direction dir : Direction.values()) {
                int i = dir.ordinal();
                this.connections[i] = PipeConnection.byCode((packedConn >> (i * 2)) & 3);
                this.manuallyDisconnected[i] = ((packedBlocked >> i) & 1) != 0;
            }
        } else {
            // 兼容旧存档：依据方块状态自动初始化为 NORMAL / NONE
            BlockState st = getBlockState();
            for (Direction dir : Direction.values()) {
                int i = dir.ordinal();
                boolean connected = st.hasProperty(IndustrialPipeBlock.propertyFor(dir))
                        && st.getValue(IndustrialPipeBlock.propertyFor(dir));
                this.connections[i] = connected ? PipeConnection.NORMAL : PipeConnection.NONE;
                this.manuallyDisconnected[i] = false;
            }
        }
        if (this.level != null && this.level.isClientSide) {
            requestModelDataUpdate();
            BlockState st = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, st, st, Block.UPDATE_ALL);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        super.onDataPacket(net, pkt, registries);
        if (this.level != null && this.level.isClientSide) {
            requestModelDataUpdate();
            BlockState st = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, st, st, Block.UPDATE_ALL);
        }
    }

    private final class SidedFluidHandler implements IFluidHandler {
        private final Direction side;

        private SidedFluidHandler(Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return IndustrialPipeBlockEntity.this.tank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return IndustrialPipeBlockEntity.this.tank.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            PipeConnection conn = getConnection(this.side);
            return (conn == PipeConnection.NORMAL || conn == PipeConnection.PULL)
                    ? IndustrialPipeBlockEntity.this.tank.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            PipeConnection conn = getConnection(this.side);
            return (conn == PipeConnection.NORMAL || conn == PipeConnection.PUSH)
                    ? IndustrialPipeBlockEntity.this.tank.drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            PipeConnection conn = getConnection(this.side);
            return (conn == PipeConnection.NORMAL || conn == PipeConnection.PUSH)
                    ? IndustrialPipeBlockEntity.this.tank.drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }
}
