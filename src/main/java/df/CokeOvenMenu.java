package df;

import df.io.IPortConfigurableMenu;
import df.io.MachinePortConfig;
import df.io.MachinePortSlot;
import df.io.PortMode;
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
import org.jetbrains.annotations.Nullable;

/**
 * 焦炉容器菜单：左侧碳类输入槽 (56, 35) + 右侧焦煤输出槽 (116, 35) + 玩家物品栏 + 侧边接口配置。
 */
public class CokeOvenMenu extends AbstractContainerMenu implements IPortConfigurableMenu {

    private static final int SLOT_INPUT = CokeOvenBlockEntity.SLOT_INPUT;
    private static final int SLOT_OUTPUT = CokeOvenBlockEntity.SLOT_OUTPUT;
    private static final int INV_START = 2;
    private static final int INV_END = 29;
    private static final int HOTBAR_START = 29;
    private static final int HOTBAR_END = 38;

    private final Container container;
    private final ContainerData data;
    @Nullable
    private final CokeOvenBlockEntity blockEntity;

    /** 服务端构造 */
    public CokeOvenMenu(int containerId, Inventory playerInventory, Container container, ContainerData data) {
        super(RealIndustry.COKE_OVEN_MENU.get(), containerId);
        checkContainerSize(container, CokeOvenBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, 3);
        this.container = container;
        this.data = data;
        this.blockEntity = container instanceof CokeOvenBlockEntity be ? be : null;

        // 0: 输入槽（只接受 #realindustry:carbon）
        this.addSlot(new Slot(container, SLOT_INPUT, 56, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return CokeOvenBlockEntity.isCarbonInput(stack);
            }
        });

        // 1: 输出槽（仅取出，不可手动放入）
        this.addSlot(new Slot(container, SLOT_OUTPUT, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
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

    /** 客户端构造 */
    public CokeOvenMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, playerInventory, new SimpleContainer(CokeOvenBlockEntity.SLOT_COUNT), new SimpleContainerData(3));
    }

    public int getProgressScaled(int width) {
        int progress = this.data.get(0);
        int total = this.data.get(1);
        if (total <= 0 || progress <= 0) {
            return 0;
        }
        return Math.min(width, progress * width / total);
    }

    @Override
    public boolean supportsEnergyPort() {
        return false;
    }

    @Override
    public PortMode getPortMode(MachinePortSlot slot) {
        return MachinePortConfig.unpackMode(this.data.get(2), slot, false);
    }

    @Override
    public boolean isAutoEject() {
        return MachinePortConfig.unpackAutoEject(this.data.get(2));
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

            if (index == SLOT_OUTPUT) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(current, copy);
            } else if (index == SLOT_INPUT) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // 来自玩家背包：碳标签物品优先塞入输入槽
                if (CokeOvenBlockEntity.isCarbonInput(current)) {
                    if (!this.moveItemStackTo(current, SLOT_INPUT, SLOT_INPUT + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= INV_START && index < INV_END) {
                    if (!this.moveItemStackTo(current, HOTBAR_START, HOTBAR_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= HOTBAR_START && index < HOTBAR_END) {
                    if (!this.moveItemStackTo(current, INV_START, INV_END, false)) {
                        return ItemStack.EMPTY;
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
