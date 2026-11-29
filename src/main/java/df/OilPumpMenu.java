package df;

import df.item.BatteryItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 电动抽油机菜单（新版深钢控制台布局）：
 * - 左侧 FE 能量柱：(8, 17, 12x52)
 * - 槽 0：电池插槽 (28, 52)
 * - 右侧宽幅油田储量与抽采状态仪表区 (52, 17, 116x52)
 * - 下方玩家 3x9 背包 + 1x9 快捷栏
 */
public class OilPumpMenu extends AbstractContainerMenu {

    public static final int DATA_REMAINING_HI = 0;
    public static final int DATA_REMAINING_LO = 1;
    public static final int DATA_CAPACITY_HI = 2;
    public static final int DATA_CAPACITY_LO = 3;
    public static final int DATA_CHUNK_X_HI = 4;
    public static final int DATA_CHUNK_X_LO = 5;
    public static final int DATA_CHUNK_Z_HI = 6;
    public static final int DATA_CHUNK_Z_LO = 7;
    public static final int DATA_ENERGY = 8;
    public static final int DATA_MAX_ENERGY = 9;
    public static final int DATA_POWERED = 10;
    public static final int DATA_FLUID = 11;
    public static final int DATA_FLUID_CAPACITY = 12;
    public static final int DATA_COUNT = 13;

    private static final int INV_START = OilPumpBlockEntity.SLOT_COUNT;
    private static final int INV_END = INV_START + 27;
    private static final int HOTBAR_END = INV_END + 9;

    private final OilPumpBlockEntity blockEntity;
    private final Container container;
    private final ContainerData data;

    /** 服务端构造 */
    public OilPumpMenu(int containerId, Inventory inventory, OilPumpBlockEntity blockEntity) {
        this(containerId, inventory, blockEntity, blockEntity, new ContainerData() {
            @Override
            public int get(int index) {
                OilField field = blockEntity.oilField();
                net.minecraft.world.level.ChunkPos cp = blockEntity.chunkPos();
                return switch (index) {
                    case DATA_REMAINING_HI -> (field.remaining() >>> 16) & 0xFFFF;
                    case DATA_REMAINING_LO -> field.remaining() & 0xFFFF;
                    case DATA_CAPACITY_HI -> (field.capacity() >>> 16) & 0xFFFF;
                    case DATA_CAPACITY_LO -> field.capacity() & 0xFFFF;
                    case DATA_CHUNK_X_HI -> (cp.x >>> 16) & 0xFFFF;
                    case DATA_CHUNK_X_LO -> cp.x & 0xFFFF;
                    case DATA_CHUNK_Z_HI -> (cp.z >>> 16) & 0xFFFF;
                    case DATA_CHUNK_Z_LO -> cp.z & 0xFFFF;
                    case DATA_ENERGY -> blockEntity.getEnergyStored();
                    case DATA_MAX_ENERGY -> blockEntity.getMaxEnergyStored();
                    case DATA_POWERED -> blockEntity.isPowered() ? 1 : 0;
                    case DATA_FLUID -> blockEntity.getFluidAmount();
                    case DATA_FLUID_CAPACITY -> OilPumpBlockEntity.FLUID_CAPACITY;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        });
    }

    /** 客户端构造 */
    public OilPumpMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, null, new SimpleContainer(OilPumpBlockEntity.SLOT_COUNT), new SimpleContainerData(DATA_COUNT));
    }

    private OilPumpMenu(int containerId, Inventory playerInventory, OilPumpBlockEntity blockEntity,
                        Container container, ContainerData data) {
        super(RealIndustry.OIL_PUMP_MENU.get(), containerId);
        checkContainerSize(container, OilPumpBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, DATA_COUNT);
        this.blockEntity = blockEntity;
        this.container = container;
        this.data = data;

        // 0: 电池插槽
        this.addSlot(new Slot(container, OilPumpBlockEntity.SLOT_BATTERY, 28, 52) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BatteryItem.isDischargeableBattery(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // 玩家主背包 3x9
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        // 玩家快捷栏 1x9
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.blockEntity == null) {
            return true;
        }
        if (this.blockEntity.getLevel() == null) {
            return false;
        }
        return player.distanceToSqr(Vec3.atCenterOf(this.blockEntity.getBlockPos())) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack current = slot.getItem();
            copy = current.copy();
            if (index == OilPumpBlockEntity.SLOT_BATTERY) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (BatteryItem.isDischargeableBattery(current)) {
                    if (!this.moveItemStackTo(current, OilPumpBlockEntity.SLOT_BATTERY, OilPumpBlockEntity.SLOT_BATTERY + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= INV_START && index < INV_END) {
                    if (!this.moveItemStackTo(current, INV_END, HOTBAR_END, false)) return ItemStack.EMPTY;
                } else if (index >= INV_END && index < HOTBAR_END) {
                    if (!this.moveItemStackTo(current, INV_START, INV_END, false)) return ItemStack.EMPTY;
                }
            }
            if (current.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (current.getCount() == copy.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, current);
        }
        return copy;
    }

    private int readInt32(int hiIndex, int loIndex) {
        return ((this.data.get(hiIndex) & 0xFFFF) << 16) | (this.data.get(loIndex) & 0xFFFF);
    }

    public int remaining() {
        return readInt32(DATA_REMAINING_HI, DATA_REMAINING_LO);
    }

    public int capacity() {
        return readInt32(DATA_CAPACITY_HI, DATA_CAPACITY_LO);
    }

    public int chunkX() {
        return readInt32(DATA_CHUNK_X_HI, DATA_CHUNK_X_LO);
    }

    public int chunkZ() {
        return readInt32(DATA_CHUNK_Z_HI, DATA_CHUNK_Z_LO);
    }

    public int getEnergy() {
        return this.data.get(DATA_ENERGY);
    }

    public int getMaxEnergy() {
        int m = this.data.get(DATA_MAX_ENERGY);
        return m > 0 ? m : OilPumpBlockEntity.MAX_ENERGY;
    }

    public int getEnergyScaled(int height) {
        int e = getEnergy();
        int max = getMaxEnergy();
        if (e <= 0 || max <= 0) return 0;
        return Math.min(height, Math.max(1, e * height / max));
    }

    public boolean isPowered() {
        return this.data.get(DATA_POWERED) != 0;
    }

    public int getFluidAmount() {
        return this.data.get(DATA_FLUID);
    }

    public int getFluidCapacity() {
        int capacity = this.data.get(DATA_FLUID_CAPACITY);
        return capacity > 0 ? capacity : OilPumpBlockEntity.FLUID_CAPACITY;
    }

    public int getFluidScaled(int width) {
        int amount = getFluidAmount();
        int capacity = getFluidCapacity();
        return amount <= 0 || capacity <= 0 ? 0
                : Math.min(width, Math.max(1, (int) ((long) amount * width / capacity)));
    }

    public boolean isFluidFull() {
        return getFluidAmount() >= getFluidCapacity();
    }
}
