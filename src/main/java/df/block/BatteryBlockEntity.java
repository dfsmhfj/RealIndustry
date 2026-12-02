package df.block;

import df.BatteryBlockMenu;
import df.io.BatterySideConfig;
import df.io.BatterySideMode;
import df.item.BatteryItem;
import df.registry.ModBlocks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * 10M FE 重型工业蓄电池方块实体：
 * - 容量 10,000,000 FE，单面及单槽最高吞吐 20,000 FE/t；
 * - 支持 6 个相对方位独立配置输入 / 输出 / 禁用；
 * - 内置双电池槽：0 = 放电入库槽（外部电池向蓄电池供电），1 = 充电出库槽（蓄电池向物品充电）；
 * - 实时追踪每 tick 净充放电功率（FE/t）同步给客户端控制台显示。
 */
public class BatteryBlockEntity extends BlockEntity implements Container, MenuProvider {

    public static final int CAPACITY = 10_000_000;
    public static final int MAX_TRANSFER = 20_000;

    public static final int SLOT_DISCHARGE = 0; // 电池 -> 蓄电池（右上蓝槽）
    public static final int SLOT_CHARGE = 1;    // 蓄电池 -> 电池（右下橙槽）
    public static final int SLOT_COUNT = 2;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final BatterySideConfig sideConfig = new BatterySideConfig();
    private final Map<Direction, IEnergyStorage> sidedStorages = new EnumMap<>(Direction.class);

    private int energy = 0;
    private int lastTickEnergy = 0;
    private int netFlowPerTick = 0;

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.BATTERY_BLOCK_BE.get(), pos, state);
        for (Direction dir : Direction.values()) {
            this.sidedStorages.put(dir, new SidedEnergyView(dir));
        }
    }

    public int getEnergyStored() {
        return this.energy;
    }

    public void setEnergyStored(int value) {
        int clamped = Mth.clamp(value, 0, CAPACITY);
        if (this.energy != clamped) {
            this.energy = clamped;
            this.lastTickEnergy = clamped;
            setChanged();
        }
    }

    public int getNetFlowPerTick() {
        return this.netFlowPerTick;
    }

    public BatterySideConfig getSideConfig() {
        return this.sideConfig;
    }

    public BatterySideMode getWorldSideMode(Direction worldSide) {
        Direction front = getBlockState().hasProperty(BatteryBlock.FACING)
                ? getBlockState().getValue(BatteryBlock.FACING)
                : Direction.NORTH;
        return this.sideConfig.getWorldMode(front, worldSide);
    }

    @Nullable
    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        if (side == null) {
            return new InternalEnergyView();
        }
        BatterySideMode mode = getWorldSideMode(side);
        if (mode == BatterySideMode.NONE) {
            return null;
        }
        return this.sidedStorages.get(side);
    }

    public boolean handleSideConfigButton(int buttonId) {
        if (!this.sideConfig.applyMenuButton(buttonId)) {
            return false;
        }
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.invalidateCapabilities(this.worldPosition);
            Block self = getBlockState().getBlock();
            for (Direction dir : Direction.values()) {
                this.level.neighborChanged(this.worldPosition.relative(dir), self, this.worldPosition);
            }
        }
        return true;
    }

    public void syncChargeLevelState() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(BatteryBlock.CHARGE_LEVEL)) {
            int desired = BatteryBlock.computeChargeLevel(this.energy);
            if (state.getValue(BatteryBlock.CHARGE_LEVEL) != desired) {
                this.level.setBlock(this.worldPosition, state.setValue(BatteryBlock.CHARGE_LEVEL, desired), 3);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BatteryBlockEntity be) {
        boolean dirty = false;

        // 1. 右上放电入库槽：从电池/创造电池抽电灌入蓄电池
        ItemStack dischargeStack = be.items.get(SLOT_DISCHARGE);
        if (!dischargeStack.isEmpty() && be.energy < CAPACITY) {
            IEnergyStorage internal = new InternalEnergyViewProxy(be);
            int pulled = BatteryItem.drainIntoMachine(dischargeStack, internal, MAX_TRANSFER);
            if (pulled > 0) {
                dirty = true;
            }
        }

        // 2. 右下充电出库槽：由蓄电池向可充电电池/物品充电
        ItemStack chargeStack = be.items.get(SLOT_CHARGE);
        if (!chargeStack.isEmpty() && be.energy > 0) {
            IEnergyStorage itemEnergy = chargeStack.getCapability(Capabilities.EnergyStorage.ITEM);
            if (itemEnergy != null && itemEnergy.canReceive()) {
                int toSend = Math.min(MAX_TRANSFER, be.energy);
                int accepted = itemEnergy.receiveEnergy(toSend, false);
                if (accepted > 0) {
                    be.energy -= accepted;
                    dirty = true;
                }
            }
        }

        // 3. 所有设为 OUTPUT 的面主动向相邻电线/用电器推电
        if (be.energy > 0) {
            Direction front = state.hasProperty(BatteryBlock.FACING) ? state.getValue(BatteryBlock.FACING) : Direction.NORTH;
            for (Direction dir : Direction.values()) {
                if (be.energy <= 0) {
                    break;
                }
                if (be.sideConfig.getWorldMode(front, dir) != BatterySideMode.OUTPUT) {
                    continue;
                }
                BlockPos neighborPos = pos.relative(dir);
                BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                int toPush = Math.min(MAX_TRANSFER, be.energy);
                int sent = 0;
                if (neighborBe instanceof ElectricWireBlockEntity wire) {
                    // 传入蓄电池自身坐标，确保电网绝不会把同一份电再灌回蓄电池其他输入面形成自环
                    sent = wire.routeEnergyFromExternal(pos, toPush, false);
                } else {
                    IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, neighborPos, dir.getOpposite());
                    if (target != null && target.canReceive()) {
                        sent = target.receiveEnergy(toPush, false);
                    }
                }
                if (sent > 0) {
                    be.energy -= sent;
                    dirty = true;
                }
            }
        }

        // 4. 统计本 tick 净充放电速率并更新正面 5 档电量灯带
        be.netFlowPerTick = be.energy - be.lastTickEnergy;
        be.lastTickEnergy = be.energy;
        be.syncChargeLevelState();

        if (dirty) {
            be.setChanged();
        }
    }

    /** 潜行扳手无损拆卸前安全取出槽内物品（清空槽位防止 onRemove 二次掉落）。 */
    public NonNullList<ItemStack> drainSlotItemsForDismantle() {
        NonNullList<ItemStack> out = NonNullList.create();
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack s = this.items.get(i);
            if (!s.isEmpty()) {
                out.add(s.copy());
                this.items.set(i, ItemStack.EMPTY);
            }
        }
        setChanged();
        return out;
    }

    private int receiveInternal(int toReceive, boolean simulate) {
        if (toReceive <= 0) {
            return 0;
        }
        int accepted = Math.min(CAPACITY - this.energy, Math.min(MAX_TRANSFER, toReceive));
        if (!simulate && accepted > 0) {
            this.energy += accepted;
            setChanged();
        }
        return accepted;
    }

    private int extractInternal(int toExtract, boolean simulate) {
        if (toExtract <= 0) {
            return 0;
        }
        int extracted = Math.min(this.energy, Math.min(MAX_TRANSFER, toExtract));
        if (!simulate && extracted > 0) {
            this.energy -= extracted;
            setChanged();
        }
        return extracted;
    }

    private final class SidedEnergyView implements IEnergyStorage {
        private final Direction worldSide;

        private SidedEnergyView(Direction worldSide) {
            this.worldSide = worldSide;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return getWorldSideMode(this.worldSide) == BatterySideMode.INPUT
                    ? receiveInternal(toReceive, simulate) : 0;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return getWorldSideMode(this.worldSide) == BatterySideMode.OUTPUT
                    ? extractInternal(toExtract, simulate) : 0;
        }

        @Override
        public int getEnergyStored() {
            return BatteryBlockEntity.this.energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return getWorldSideMode(this.worldSide) == BatterySideMode.OUTPUT;
        }

        @Override
        public boolean canReceive() {
            return getWorldSideMode(this.worldSide) == BatterySideMode.INPUT;
        }
    }

    private final class InternalEnergyView implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return receiveInternal(toReceive, simulate);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return extractInternal(toExtract, simulate);
        }

        @Override
        public int getEnergyStored() {
            return BatteryBlockEntity.this.energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    private record InternalEnergyViewProxy(BatteryBlockEntity be) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return this.be.receiveInternal(toReceive, simulate);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return this.be.energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return CAPACITY;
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

    // ==================== Container ====================

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : this.items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(this.items, slot, amount);
        if (!res.isEmpty()) setChanged();
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        setChanged();
    }

    // ==================== MenuProvider ====================

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.realindustry.battery_block");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new BatteryBlockMenu(containerId, playerInventory, this);
    }

    // ==================== NBT ====================

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", this.energy);
        this.sideConfig.save(tag);
        ContainerHelper.saveAllItems(tag, this.items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.energy = Mth.clamp(tag.getInt("Energy"), 0, CAPACITY);
        this.lastTickEnergy = this.energy;
        this.sideConfig.load(tag);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
    }
}
