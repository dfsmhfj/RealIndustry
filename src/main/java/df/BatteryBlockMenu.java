package df;

import df.block.BatteryBlockEntity;
import df.io.BatterySideConfig;
import df.io.BatterySideMode;
import df.item.BatteryItem;
import df.registry.ModBlocks;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * 10M FE 蓄电池控制台菜单：
 * - 槽 0 (142, 23)：蓝框放电入库槽（将电池/创造电池的能量导入蓄电池）；
 * - 槽 1 (142, 50)：橙框充电出库槽（用蓄电池为可充电电池或电动工具充电）；
 * - 5 项 16-bit ContainerData 完整无损同步 32-bit 电量、32-bit 实时净充放电速率（FE/t）及 12-bit 6 面端口配置。
 */
public class BatteryBlockMenu extends AbstractContainerMenu {

    public static final int DATA_ENERGY_HI = 0;
    public static final int DATA_ENERGY_LO = 1;
    public static final int DATA_FLOW_HI = 2;
    public static final int DATA_FLOW_LO = 3;
    public static final int DATA_SIDE_CFG = 4;
    public static final int DATA_COUNT = 5;

    public static final int SLOT_DISCHARGE = BatteryBlockEntity.SLOT_DISCHARGE;
    public static final int SLOT_CHARGE = BatteryBlockEntity.SLOT_CHARGE;
    private static final int PLAYER_INV_START = 2;
    private static final int PLAYER_INV_END = 29;
    private static final int HOTBAR_END = 38;

    private final BatteryBlockEntity blockEntity;
    private final Container container;
    private final ContainerData data;

    public BatteryBlockMenu(int containerId, Inventory inventory, BatteryBlockEntity blockEntity) {
        this(containerId, inventory, blockEntity, blockEntity, new ContainerData() {
            @Override
            public int get(int index) {
                int energy = blockEntity.getEnergyStored();
                int flow = blockEntity.getNetFlowPerTick();
                return switch (index) {
                    case DATA_ENERGY_HI -> (energy >>> 16) & 0xFFFF;
                    case DATA_ENERGY_LO -> energy & 0xFFFF;
                    case DATA_FLOW_HI -> (flow >>> 16) & 0xFFFF;
                    case DATA_FLOW_LO -> flow & 0xFFFF;
                    case DATA_SIDE_CFG -> blockEntity.getSideConfig().pack();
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

    public BatteryBlockMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, null, new SimpleContainer(BatteryBlockEntity.SLOT_COUNT), new SimpleContainerData(DATA_COUNT));
    }

    private BatteryBlockMenu(int containerId, Inventory playerInventory,
                             BatteryBlockEntity blockEntity, Container container, ContainerData data) {
        super(ModBlocks.BATTERY_BLOCK_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.container = container;
        this.data = data;

        // 0: 右上蓝框放电入库槽 (电池 -> 蓄电池)
        this.addSlot(new Slot(container, SLOT_DISCHARGE, 142, 23) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BatteryItem.isDischargeableBattery(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // 1: 右下橙框充电出库槽 (蓄电池 -> 电池)
        this.addSlot(new Slot(container, SLOT_CHARGE, 142, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isChargeableItem(stack);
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

    private static boolean isChargeableItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        IEnergyStorage storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return storage != null && storage.canReceive();
    }

    private int readInt32(int hi, int lo) {
        return ((this.data.get(hi) & 0xFFFF) << 16) | (this.data.get(lo) & 0xFFFF);
    }

    public int getEnergyStored() {
        return Math.max(0, Math.min(BatteryBlockEntity.CAPACITY, readInt32(DATA_ENERGY_HI, DATA_ENERGY_LO)));
    }

    public int getMaxEnergyStored() {
        return BatteryBlockEntity.CAPACITY;
    }

    public int getNetFlowPerTick() {
        return readInt32(DATA_FLOW_HI, DATA_FLOW_LO);
    }

    public int getEnergyScaled(int height) {
        int stored = getEnergyStored();
        if (stored <= 0) {
            return 0;
        }
        return Math.min(height, Math.max(1, (int) ((long) stored * height / BatteryBlockEntity.CAPACITY)));
    }

    public BatterySideMode getSideMode(BatterySideConfig.RelativeSide side) {
        return BatterySideConfig.unpackMode(this.data.get(DATA_SIDE_CFG), side);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.blockEntity != null && this.blockEntity.stillValid(player)) {
            return this.blockEntity.handleSideConfigButton(id);
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.blockEntity == null || this.blockEntity.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= HOTBAR_END) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < PLAYER_INV_START) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            IEnergyStorage storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            boolean moved = false;
            if (storage != null) {
                // 若电池满电或不可充电（如创造电池），优先送入蓝框放电槽；若空电且可充电，优先送入橙框充电槽
                boolean preferCharge = storage.canReceive() && storage.getEnergyStored() < storage.getMaxEnergyStored()
                        && (!storage.canExtract() || storage.getEnergyStored() == 0);
                if (preferCharge) {
                    moved = this.moveItemStackTo(stack, SLOT_CHARGE, SLOT_CHARGE + 1, false)
                            || (storage.canExtract() && this.moveItemStackTo(stack, SLOT_DISCHARGE, SLOT_DISCHARGE + 1, false));
                } else {
                    moved = (storage.canExtract() && this.moveItemStackTo(stack, SLOT_DISCHARGE, SLOT_DISCHARGE + 1, false))
                            || (storage.canReceive() && this.moveItemStackTo(stack, SLOT_CHARGE, SLOT_CHARGE + 1, false));
                }
            }
            if (!moved) {
                if (index < PLAYER_INV_END) {
                    if (!this.moveItemStackTo(stack, PLAYER_INV_END, HOTBAR_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }
}
