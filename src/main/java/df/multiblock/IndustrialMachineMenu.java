package df.multiblock;

import df.io.IPortConfigurableMenu;
import df.io.MachinePortConfig;
import df.io.MachinePortSlot;
import df.io.PortMode;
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
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * 通用多方块电动工业机器菜单（新版深钢对称工业控制台布局）：
 * - 左侧 FE 能量柱：(8, 17, 12x52)
 * - 槽 0,1,2：顶部三原料输入槽 (28,18), (47,18), (66,18)
 * - 槽 3：电池插槽 (28,52)（支持任意 FE 放电电池）
 * - 槽 4：辅助槽 (56,52)（冲压机永久模具 / 洗矿机水桶）
 * - 进度条箭头：(87, 35, 22x16)
 * - 槽 5,6：右侧主产物 (115,35) + 副产物 (137,35)
 * - 最右侧洗矿机玻璃水槽液位柱：(157, 17, 12x52)
 */
public class IndustrialMachineMenu extends AbstractContainerMenu implements IPortConfigurableMenu {

    private static final int INV_START = IndustrialMachineBlockEntity.SLOT_COUNT;
    private static final int INV_END = INV_START + 27;
    private static final int HOTBAR_END = INV_END + 9;

    private final Container container;
    private final ContainerData data;
    private final MultiblockType machineType;
    @Nullable
    private final IndustrialMachineBlockEntity blockEntity;

    public IndustrialMachineMenu(int containerId, Inventory playerInventory, Container container,
                                 ContainerData data, MultiblockType machineType) {
        super(ModBlocks.INDUSTRIAL_MACHINE_MENU.get(), containerId);
        checkContainerSize(container, IndustrialMachineBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, 7);
        this.container = container;
        this.data = data;
        this.machineType = machineType;
        this.blockEntity = container instanceof IndustrialMachineBlockEntity be ? be : null;

        // 0, 1, 2: 三原料输入槽
        this.addSlot(new Slot(container, IndustrialMachineBlockEntity.SLOT_IN_0, 28, 18));
        this.addSlot(new Slot(container, IndustrialMachineBlockEntity.SLOT_IN_1, 47, 18));
        this.addSlot(new Slot(container, IndustrialMachineBlockEntity.SLOT_IN_2, 66, 18));

        // 3: 电池插槽（全电动机器标配）
        this.addSlot(new Slot(container, IndustrialMachineBlockEntity.SLOT_BATTERY, 28, 52) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BatteryItem.isDischargeableBattery(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // 4: 模具 / 水桶辅助槽
        this.addSlot(new Slot(container, IndustrialMachineBlockEntity.SLOT_AUX, 56, 52) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (machineType.usesMold()) return IndustrialMachineBlockEntity.isMold(stack);
                if (machineType.usesWater()) return stack.is(Items.WATER_BUCKET);
                return false;
            }

            @Override
            public boolean isActive() {
                return machineType.usesMold() || machineType.usesWater();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // 5, 6: 主产物与副产物输出槽
        this.addSlot(new Slot(container, IndustrialMachineBlockEntity.SLOT_OUT_MAIN, 115, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        this.addSlot(new Slot(container, IndustrialMachineBlockEntity.SLOT_OUT_BY, 137, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // 玩家背包 3x9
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

    public IndustrialMachineMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, playerInventory,
                new SimpleContainer(IndustrialMachineBlockEntity.SLOT_COUNT),
                new SimpleContainerData(7),
                readTypeFromBuf(buf));
    }

    private static MultiblockType readTypeFromBuf(FriendlyByteBuf buf) {
        buf.readBlockPos();
        return MultiblockType.byId(buf.readUtf());
    }

    public MultiblockType getMachineType() {
        return this.machineType;
    }

    public int getEnergy() {
        return this.data.get(0);
    }

    public int getMaxEnergy() {
        int max = this.data.get(5);
        return max > 0 ? max : IndustrialMachineBlockEntity.MAX_ENERGY;
    }

    public int getEnergyScaled(int height) {
        int e = getEnergy();
        int max = getMaxEnergy();
        if (e <= 0 || max <= 0) return 0;
        return Math.min(height, Math.max(1, e * height / max));
    }

    public boolean isRunning() {
        return this.data.get(4) != 0;
    }

    public int getProgressScaled(int width) {
        int prog = this.data.get(1);
        int total = this.data.get(2);
        if (total <= 0 || prog <= 0) return 0;
        return Math.min(width, prog * width / total);
    }

    public int getWaterMb() {
        return this.data.get(3);
    }

    public int getWaterScaled(int height) {
        int w = this.data.get(3);
        if (w <= 0) return 0;
        return Math.min(height, Math.max(1, w * height / IndustrialMachineBlockEntity.MAX_WATER_MB));
    }

    @Override
    public boolean supportsEnergyPort() {
        return true;
    }

    @Override
    public PortMode getPortMode(MachinePortSlot slot) {
        return MachinePortConfig.unpackMode(this.data.get(6), slot, true);
    }

    @Override
    public boolean isAutoEject() {
        return MachinePortConfig.unpackAutoEject(this.data.get(6));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.blockEntity != null) {
            return this.blockEntity.handlePortConfigButton(id);
        }
        return false;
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

            if (index == IndustrialMachineBlockEntity.SLOT_OUT_MAIN || index == IndustrialMachineBlockEntity.SLOT_OUT_BY) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(current, copy);
            } else if (index < INV_START) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                boolean moved = false;
                if (BatteryItem.isDischargeableBattery(current)) {
                    moved = this.moveItemStackTo(current, IndustrialMachineBlockEntity.SLOT_BATTERY, IndustrialMachineBlockEntity.SLOT_BATTERY + 1, false);
                } else if (this.machineType.usesMold() && IndustrialMachineBlockEntity.isMold(current)) {
                    moved = this.moveItemStackTo(current, IndustrialMachineBlockEntity.SLOT_AUX, IndustrialMachineBlockEntity.SLOT_AUX + 1, false);
                } else if (this.machineType.usesWater() && current.is(Items.WATER_BUCKET)) {
                    moved = this.moveItemStackTo(current, IndustrialMachineBlockEntity.SLOT_AUX, IndustrialMachineBlockEntity.SLOT_AUX + 1, false);
                }
                if (!moved) {
                    moved = this.moveItemStackTo(current, IndustrialMachineBlockEntity.SLOT_IN_0, IndustrialMachineBlockEntity.SLOT_IN_2 + 1, false);
                }
                if (!moved) {
                    if (index >= INV_START && index < INV_END) {
                        if (!this.moveItemStackTo(current, INV_END, HOTBAR_END, false)) return ItemStack.EMPTY;
                    } else if (index >= INV_END && index < HOTBAR_END) {
                        if (!this.moveItemStackTo(current, INV_START, INV_END, false)) return ItemStack.EMPTY;
                    }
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
