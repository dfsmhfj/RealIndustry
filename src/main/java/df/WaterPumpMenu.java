package df;

import df.block.WaterPumpBlockEntity;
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

/**
 * 电动工业抽水泵菜单：电池插槽 (28, 52) + 玩家 36 格背包 + 5 项同步数据（电量/最大电量/水量/运转/水源）。
 */
public class WaterPumpMenu extends AbstractContainerMenu {

    private static final int SLOT_BATTERY = WaterPumpBlockEntity.SLOT_BATTERY;
    private static final int INV_START = WaterPumpBlockEntity.SLOT_COUNT;
    private static final int INV_END = INV_START + 27;
    private static final int HOTBAR_END = INV_END + 9;

    private final Container container;
    private final ContainerData data;

    public WaterPumpMenu(int containerId, Inventory playerInventory, Container container, ContainerData data) {
        super(ModBlocks.WATER_PUMP_MENU.get(), containerId);
        checkContainerSize(container, WaterPumpBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, 5);
        this.container = container;
        this.data = data;

        this.addSlot(new Slot(container, SLOT_BATTERY, 28, 52) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BatteryItem.isDischargeableBattery(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public WaterPumpMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, playerInventory, new SimpleContainer(WaterPumpBlockEntity.SLOT_COUNT), new SimpleContainerData(5));
    }

    public int getEnergy() {
        return this.data.get(0);
    }

    public int getMaxEnergy() {
        int max = this.data.get(1);
        return max > 0 ? max : WaterPumpBlockEntity.MAX_ENERGY;
    }

    public int getEnergyScaled(int height) {
        int e = getEnergy();
        int max = getMaxEnergy();
        return e <= 0 || max <= 0 ? 0 : Math.min(height, Math.max(1, e * height / max));
    }

    public int getWaterMb() {
        return this.data.get(2);
    }

    public int getWaterScaled(int height) {
        int w = getWaterMb();
        return w <= 0 ? 0 : Math.min(height, Math.max(1, w * height / WaterPumpBlockEntity.FLUID_CAPACITY));
    }

    public boolean isRunning() {
        return this.data.get(3) != 0;
    }

    public boolean hasWaterSource() {
        return this.data.get(4) != WaterPumpBlockEntity.SOURCE_NONE;
    }

    public int getWaterSourceState() {
        return this.data.get(4);
    }

    public boolean isInfiniteWaterSource() {
        return this.data.get(4) == WaterPumpBlockEntity.SOURCE_INFINITE;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack current = slot.getItem();
            copy = current.copy();
            if (index == SLOT_BATTERY) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (BatteryItem.isDischargeableBattery(current)) {
                if (!this.moveItemStackTo(current, SLOT_BATTERY, SLOT_BATTERY + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= INV_START && index < INV_END) {
                if (!this.moveItemStackTo(current, INV_END, HOTBAR_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= INV_END && index < HOTBAR_END) {
                if (!this.moveItemStackTo(current, INV_START, INV_END, false)) {
                    return ItemStack.EMPTY;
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
}
