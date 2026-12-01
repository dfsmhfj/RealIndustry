package df.block;

import df.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Mekanism 风格工业管网方块实体（流体 + 物品双通道，支持全连通管网 BFS 路由）：
 * - 普通连接 (NORMAL)：默认被动传输通道，允许物料沿连通管网自由穿过，并允许外部设备被动写入/读取，但绝不主动向容器抽/推；
 * - 主动抽取 (PULL)：蓝色套环，主动从相邻容器/机器/管道抽取流体或物品进入管网；
 * - 主动推入 (PUSH)：橙红色套环，主动将管网内流体或物品公平轮询推入相邻容器/机器/管道；
 * - 断开连接 (NONE)：连接臂完全缩回隐藏，彻底切断该侧连接、碰撞箱与 Capability（相邻管道双向同步切断）。
 */
public class IndustrialPipeBlockEntity extends BlockEntity {

    public static final int FLUID_CAPACITY = 2000;
    public static final int FLUID_INTERVAL = 5;
    public static final int ITEM_INTERVAL = 8;
    private static final int MAX_NETWORK_SCAN = 192;

    /** 客户端动态模型数据键：6 个方向（按 Direction.ordinal()）的精确连接形态。 */
    public static final ModelProperty<PipeConnection[]> CONNECTIONS_PROPERTY = new ModelProperty<>();

    private final PipeConnection[] connections = new PipeConnection[6];
    private final boolean[] manuallyDisconnected = new boolean[6];
    private final Map<Direction, IFluidHandler> sidedFluidHandlers = new EnumMap<>(Direction.class);
    private final Map<Direction, IItemHandler> sidedItemHandlers = new EnumMap<>(Direction.class);

    private final FluidTank fluidTank = new FluidTank(FLUID_CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    private final ItemStackHandler itemBuffer = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private int roundRobinCursor = 0;

    public IndustrialPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INDUSTRIAL_PIPE_BE.get(), pos, state);
        for (Direction dir : Direction.values()) {
            connections[dir.ordinal()] = PipeConnection.NONE;
            manuallyDisconnected[dir.ordinal()] = false;
            sidedFluidHandlers.put(dir, new SidedFluidHandler(dir));
            sidedItemHandlers.put(dir, new SidedItemHandler(dir));
        }
    }

    public int getFluidRate() {
        Block b = getBlockState().getBlock();
        if (b == ModBlocks.STEEL_PIPE.get()) return 1000;
        if (b == ModBlocks.BRONZE_PIPE.get()) return 500;
        return 250;
    }

    public int getItemRate() {
        Block b = getBlockState().getBlock();
        if (b == ModBlocks.STEEL_PIPE.get()) return 16;
        if (b == ModBlocks.BRONZE_PIPE.get()) return 4;
        return 1;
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

    public ItemStack extractBufferedItemForDismantle() {
        ItemStack stack = this.itemBuffer.getStackInSlot(0);
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        this.itemBuffer.setStackInSlot(0, ItemStack.EMPTY);
        setChanged();
        return copy;
    }

    public void dropBufferedItems(Level level, BlockPos pos) {
        ItemStack stack = extractBufferedItemForDismantle();
        if (!stack.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        }
    }

    /**
     * 根据周边实际邻居方块自动刷新各方向的连接状态：
     * - 不覆盖已设置的 PULL / PUSH 或手动断开 NONE；
     * - 当相邻方块被拆除时自动清除旧状态与手动断开锁，方便重新放置方块时恢复自动连接。
     */
    public void refreshConnections(Level level) {
        boolean changed = false;
        BlockState state = getBlockState();
        BlockState updated = state;

        for (Direction dir : Direction.values()) {
            int idx = dir.ordinal();
            BlockPos neighborPos = this.worldPosition.relative(dir);
            boolean neighborIsPipe = level.getBlockState(neighborPos).getBlock() instanceof IndustrialPipeBlock;
            boolean neighborIsEndpoint = !neighborIsPipe
                    && IndustrialPipeBlock.isExternalEndpoint(level, neighborPos, dir.getOpposite());

            PipeConnection cur = this.connections[idx];
            PipeConnection next = cur;

            if (neighborIsPipe) {
                boolean neighborBlocked = level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity nbe
                        && nbe.isManuallyDisconnected(dir.getOpposite());
                if (this.manuallyDisconnected[idx] || neighborBlocked) {
                    next = PipeConnection.NONE;
                } else if (cur == PipeConnection.NONE) {
                    next = PipeConnection.NORMAL;
                }
            } else if (neighborIsEndpoint) {
                if (this.manuallyDisconnected[idx]) {
                    next = PipeConnection.NONE;
                } else if (cur == PipeConnection.NONE) {
                    next = PipeConnection.NORMAL;
                }
            } else {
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
     * 手持扳手右键某个方向的连接臂（接口端）时的四态循环切换：
     * 普通连接 (NORMAL) -> 主动抽取 (PULL) -> 主动推入 (PUSH) -> 断开连接 (NONE)
     * 当切至 NONE 且相邻为同类管道时，强制双向切断并同步隐藏双方连接臂。
     */
    @Nullable
    public PipeConnection wrenchCycleArm(Level level, Direction dir) {
        int idx = dir.ordinal();
        PipeConnection cur = this.connections[idx];
        if (!cur.isConnected()) {
            return null;
        }

        BlockPos neighborPos = this.worldPosition.relative(dir);
        boolean neighborIsPipe = level.getBlockState(neighborPos).getBlock() instanceof IndustrialPipeBlock;

        PipeConnection next = cur.next();
        this.connections[idx] = next;
        this.manuallyDisconnected[idx] = (next == PipeConnection.NONE);

        if (neighborIsPipe && level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity neighbor) {
            int oppIdx = dir.getOpposite().ordinal();
            if (next == PipeConnection.NONE) {
                // 强制双向断开同类管道连接，彻底隐藏双方连接臂
                neighbor.connections[oppIdx] = PipeConnection.NONE;
                neighbor.manuallyDisconnected[oppIdx] = true;
                neighbor.setChanged();
                neighbor.syncStateAndClient(level);
            } else if (neighbor.connections[oppIdx] != PipeConnection.NORMAL) {
                // 本侧设为主动抽/推时，对侧归位为普通通道，保证单向导流无对抗
                neighbor.connections[oppIdx] = PipeConnection.NORMAL;
                neighbor.manuallyDisconnected[oppIdx] = false;
                neighbor.setChanged();
                neighbor.syncStateAndClient(level);
            }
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
            return this.fluidTank;
        }
        return getConnection(side) == PipeConnection.NONE ? null : this.sidedFluidHandlers.get(side);
    }

    @Nullable
    public IItemHandler getItemHandler(@Nullable Direction side) {
        if (side == null) {
            return this.itemBuffer;
        }
        return getConnection(side) == PipeConnection.NONE ? null : this.sidedItemHandlers.get(side);
    }

    public FluidTank getTank() {
        return this.fluidTank;
    }

    public static <T extends BlockEntity> BlockEntityTicker<T> ticker() {
        return (level, pos, state, be) -> {
            if (!level.isClientSide && be instanceof IndustrialPipeBlockEntity pipe) {
                pipe.serverTick(level, pos);
            }
        };
    }

    private void serverTick(Level level, BlockPos pos) {
        long tickKey = level.getGameTime() + pos.asLong();
        if (Math.floorMod(tickKey, FLUID_INTERVAL) == 0) {
            tickFluids(level, pos);
        }
        if (Math.floorMod(tickKey, ITEM_INTERVAL) == 0) {
            tickItems(level, pos);
        }
    }

    /** 流体管网逻辑：PULL 主动抽入 -> 全管网 BFS 路由至 PUSH 接口推入 -> 管网内部被动均衡。 */
    private void tickFluids(Level level, BlockPos pos) {
        int rate = getFluidRate();

        // 1. PULL（主动抽取）：从相邻容器/机器/相邻管道主动抽取流体进入管网
        for (Direction dir : Direction.values()) {
            if (getConnection(dir) != PipeConnection.PULL || this.fluidTank.getSpace() <= 0) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            if (level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity neighborPipe) {
                if (neighborPipe.getConnection(dir.getOpposite()).isConnected() && !neighborPipe.fluidTank.isEmpty()) {
                    FluidUtil.tryFluidTransfer(this.fluidTank, neighborPipe.fluidTank,
                            Math.min(rate, this.fluidTank.getSpace()), true);
                }
                continue;
            }
            IFluidHandler source = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, dir.getOpposite());
            if (source != null && source != this.fluidTank) {
                FluidUtil.tryFluidTransfer(this.fluidTank, source, Math.min(rate, this.fluidTank.getSpace()), true);
            }
        }

        if (this.fluidTank.isEmpty()) {
            return;
        }

        // 2. 全连通管网 BFS 路由：将流体直接送往管网内所有 PUSH（橙红套环）接口端
        List<PushTarget> pushTargets = collectNetworkPushTargets(level, pos);
        if (!pushTargets.isEmpty()) {
            int n = pushTargets.size();
            int start = Math.floorMod(this.roundRobinCursor, n);
            int remaining = Math.min(rate, this.fluidTank.getFluidAmount());
            for (int i = 0; i < n && remaining > 0 && !this.fluidTank.isEmpty(); i++) {
                PushTarget target = pushTargets.get((start + i) % n);
                if (target.isPipeTarget) {
                    if (level.getBlockEntity(target.targetPos) instanceof IndustrialPipeBlockEntity destPipe
                            && destPipe != this
                            && destPipe.getConnection(target.sideOnTarget).isConnected()) {
                        FluidStack moved = FluidUtil.tryFluidTransfer(destPipe.fluidTank, this.fluidTank, remaining, true);
                        if (!moved.isEmpty()) {
                            remaining -= moved.getAmount();
                            this.roundRobinCursor = (start + i + 1) % n;
                        }
                    }
                } else {
                    IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, target.targetPos, target.sideOnTarget);
                    if (handler != null && handler != this.fluidTank) {
                        FluidStack moved = FluidUtil.tryFluidTransfer(handler, this.fluidTank, remaining, true);
                        if (!moved.isEmpty()) {
                            remaining -= moved.getAmount();
                            this.roundRobinCursor = (start + i + 1) % n;
                        }
                    }
                }
            }
        }

        // 3. 管网内被动流体均衡（仅在已连接 NORMAL 管道间扩散，绝不跨越 NONE 也不主动注入 NORMAL 容器）
        if (this.fluidTank.isEmpty()) {
            return;
        }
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
            int difference = this.fluidTank.getFluidAmount() - neighbor.fluidTank.getFluidAmount();
            if (difference <= 1) {
                continue;
            }
            FluidStack current = this.fluidTank.getFluid();
            FluidStack other = neighbor.fluidTank.getFluid();
            if (!other.isEmpty() && !FluidStack.isSameFluidSameComponents(current, other)) {
                continue;
            }
            int amount = Math.min(rate, Math.max(1, difference / 2));
            FluidUtil.tryFluidTransfer(neighbor.fluidTank, this.fluidTank, amount, true);
        }
    }

    /** 物品管网逻辑：PULL 主动抽入 -> 全管网 BFS 路由至 PUSH 接口公平轮询推入目标容器/机器。 */
    private void tickItems(Level level, BlockPos pos) {
        int rate = getItemRate();

        // 1. PULL（主动抽取）：从相邻容器/机器/相邻管道抽取物品进入缓冲
        for (Direction dir : Direction.values()) {
            if (getConnection(dir) != PipeConnection.PULL) {
                continue;
            }
            ItemStack curBuf = this.itemBuffer.getStackInSlot(0);
            if (!curBuf.isEmpty() && curBuf.getCount() >= curBuf.getMaxStackSize()) {
                break;
            }
            BlockPos neighborPos = pos.relative(dir);
            IItemHandler source = null;
            if (level.getBlockEntity(neighborPos) instanceof IndustrialPipeBlockEntity neighborPipe) {
                if (neighborPipe.getConnection(dir.getOpposite()).isConnected()) {
                    source = neighborPipe.itemBuffer;
                }
            } else {
                source = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, dir.getOpposite());
            }
            if (source == null || source == this.itemBuffer) {
                continue;
            }
            if (pullFromItemHandler(source, rate)) {
                break;
            }
        }

        // 2. 全连通管网 BFS 路由：仅向 PUSH（橙红套环）端主动推入物品，NORMAL 端保持纯被动通道
        ItemStack buffered = this.itemBuffer.getStackInSlot(0);
        if (buffered.isEmpty()) {
            return;
        }
        List<PushTarget> pushTargets = collectNetworkPushTargets(level, pos);
        if (pushTargets.isEmpty()) {
            return;
        }

        int n = pushTargets.size();
        int start = Math.floorMod(this.roundRobinCursor, n);
        int toSend = Math.min(rate, buffered.getCount());

        for (int i = 0; i < n && toSend > 0; i++) {
            buffered = this.itemBuffer.getStackInSlot(0);
            if (buffered.isEmpty()) {
                break;
            }
            PushTarget target = pushTargets.get((start + i) % n);
            IItemHandler dest = null;
            if (target.isPipeTarget) {
                if (level.getBlockEntity(target.targetPos) instanceof IndustrialPipeBlockEntity destPipe
                        && destPipe != this
                        && destPipe.getConnection(target.sideOnTarget).isConnected()) {
                    dest = destPipe.itemBuffer;
                }
            } else {
                dest = level.getCapability(Capabilities.ItemHandler.BLOCK, target.targetPos, target.sideOnTarget);
            }
            if (dest == null || dest == this.itemBuffer) {
                continue;
            }
            ItemStack candidate = buffered.copyWithCount(Math.min(toSend, buffered.getCount()));
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(dest, candidate, false);
            int inserted = candidate.getCount() - remainder.getCount();
            if (inserted > 0) {
                buffered.shrink(inserted);
                this.itemBuffer.setStackInSlot(0, buffered.isEmpty() ? ItemStack.EMPTY : buffered);
                toSend -= inserted;
                this.roundRobinCursor = (start + i + 1) % n;
            }
        }
    }

    private boolean pullFromItemHandler(IItemHandler source, int maxCount) {
        int slots = source.getSlots();
        for (int s = 0; s < slots; s++) {
            ItemStack sim = source.extractItem(s, maxCount, true);
            if (sim.isEmpty()) {
                continue;
            }
            ItemStack rem = ItemHandlerHelper.insertItemStacked(this.itemBuffer, sim, true);
            int canAccept = sim.getCount() - rem.getCount();
            if (canAccept <= 0) {
                continue;
            }
            ItemStack extracted = source.extractItem(s, canAccept, false);
            if (!extracted.isEmpty()) {
                ItemHandlerHelper.insertItemStacked(this.itemBuffer, extracted, false);
                return true;
            }
        }
        return false;
    }

    private record PushTarget(BlockPos targetPos, Direction sideOnTarget, boolean isPipeTarget) {
    }

    /**
     * BFS 遍历整个连通管网，收集所有设置为 PUSH（主动推入）的出口目标。
     * 严守连通约束：绝不穿越 NONE 断开边，绝不逆向穿越对向 PUSH 边。
     */
    private List<PushTarget> collectNetworkPushTargets(Level level, BlockPos origin) {
        List<PushTarget> targets = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Queue<IndustrialPipeBlockEntity> queue = new ArrayDeque<>();
        visited.add(origin);
        queue.add(this);

        while (!queue.isEmpty() && visited.size() < MAX_NETWORK_SCAN) {
            IndustrialPipeBlockEntity current = queue.poll();
            BlockPos curPos = current.worldPosition;
            for (Direction dir : Direction.values()) {
                PipeConnection mode = current.getConnection(dir);
                if (!mode.isConnected()) {
                    continue;
                }
                BlockPos nextPos = curPos.relative(dir);
                BlockEntity nextBe = level.getBlockEntity(nextPos);
                if (nextBe instanceof IndustrialPipeBlockEntity nextPipe) {
                    PipeConnection opp = nextPipe.getConnection(dir.getOpposite());
                    if (!opp.isConnected()) {
                        continue;
                    }
                    if (mode == PipeConnection.PUSH) {
                        // 管道间单向 PUSH 端直接视为推送终点，强制沿设定方向推进
                        targets.add(new PushTarget(nextPos, dir.getOpposite(), true));
                    } else if (mode == PipeConnection.NORMAL && opp != PipeConnection.PUSH && visited.add(nextPos)) {
                        queue.add(nextPipe);
                    }
                } else if (mode == PipeConnection.PUSH) {
                    targets.add(new PushTarget(nextPos, dir.getOpposite(), false));
                }
            }
        }
        return targets;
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
        this.fluidTank.writeToNBT(registries, tag);
        tag.put("PipeItemBuf", this.itemBuffer.serializeNBT(registries));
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
        this.fluidTank.readFromNBT(registries, tag);
        if (tag.contains("PipeItemBuf")) {
            this.itemBuffer.deserializeNBT(registries, tag.getCompound("PipeItemBuf"));
        }
        if (tag.contains("PipeConns")) {
            int packedConn = tag.getInt("PipeConns");
            int packedBlocked = tag.getInt("PipeBlocked");
            for (Direction dir : Direction.values()) {
                int i = dir.ordinal();
                this.connections[i] = PipeConnection.byCode((packedConn >> (i * 2)) & 3);
                this.manuallyDisconnected[i] = ((packedBlocked >> i) & 1) != 0;
            }
        } else {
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
            return IndustrialPipeBlockEntity.this.fluidTank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return FLUID_CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return IndustrialPipeBlockEntity.this.fluidTank.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            PipeConnection conn = getConnection(this.side);
            return (conn == PipeConnection.NORMAL || conn == PipeConnection.PULL)
                    ? IndustrialPipeBlockEntity.this.fluidTank.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            PipeConnection conn = getConnection(this.side);
            return (conn == PipeConnection.NORMAL || conn == PipeConnection.PUSH)
                    ? IndustrialPipeBlockEntity.this.fluidTank.drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            PipeConnection conn = getConnection(this.side);
            return (conn == PipeConnection.NORMAL || conn == PipeConnection.PUSH)
                    ? IndustrialPipeBlockEntity.this.fluidTank.drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }

    private final class SidedItemHandler implements IItemHandler {
        private final Direction side;

        private SidedItemHandler(Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return IndustrialPipeBlockEntity.this.itemBuffer.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            PipeConnection conn = getConnection(this.side);
            if (conn != PipeConnection.NORMAL && conn != PipeConnection.PULL) {
                return stack;
            }
            return IndustrialPipeBlockEntity.this.itemBuffer.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            PipeConnection conn = getConnection(this.side);
            if (conn != PipeConnection.NORMAL && conn != PipeConnection.PUSH) {
                return ItemStack.EMPTY;
            }
            return IndustrialPipeBlockEntity.this.itemBuffer.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return IndustrialPipeBlockEntity.this.itemBuffer.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }
}
