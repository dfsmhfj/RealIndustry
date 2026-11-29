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
 * 多方块高炉容器菜单（双产物升级版）：
 * - 槽 0、1：双原料槽 (34, 17)、(56, 17)
 * - 槽 2：焦煤燃料槽 (45, 53)
 * - 槽 3：主产物槽 (112, 35)
 * - 槽 4：矿渣副产槽 (139, 35)
 */
public class BlastFurnaceMenu extends AbstractContainerMenu implements IPortConfigurableMenu {

    private static final int SLOT_INPUT_1 = BlastFurnaceBlockEntity.SLOT_INPUT_1;
    private static final int SLOT_INPUT_2 = BlastFurnaceBlockEntity.SLOT_INPUT_2;
    private static final int SLOT_FUEL = BlastFurnaceBlockEntity.SLOT_FUEL;
    private static final int SLOT_OUTPUT = BlastFurnaceBlockEntity.SLOT_OUTPUT;
    private static final int SLOT_SLAG = BlastFurnaceBlockEntity.SLOT_SLAG;
    private static final int INV_START = BlastFurnaceBlockEntity.SLOT_COUNT;
    private static final int INV_END = INV_START + 27;
    private static final int HOTBAR_START = INV_END;
    private static final int HOTBAR_END = HOTBAR_START + 9;

    private final Container container;
    private final ContainerData data;
    @Nullable
    private final BlastFurnaceBlockEntity blockEntity;

    public BlastFurnaceMenu(int containerId, Inventory playerInventory, Container container, ContainerData data) {
        super(RealIndustry.BLAST_FURNACE_MENU.get(), containerId);
        checkContainerSize(container, BlastFurnaceBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, 5);
        this.container = container;
        this.data = data;
        this.blockEntity = container instanceof BlastFurnaceBlockEntity be ? be : null;

        this.addSlot(new Slot(container, SLOT_INPUT_1, 34, 17));
        this.addSlot(new Slot(container, SLOT_INPUT_2, 56, 17));

        this.addSlot(new Slot(container, SLOT_FUEL, 45, 53) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BlastFurnaceBlockEntity.isFuel(stack);
            }
        });

        this.addSlot(new Slot(container, SLOT_OUTPUT, 112, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        this.addSlot(new Slot(container, SLOT_SLAG, 139, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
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

    public BlastFurnaceMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(containerId, playerInventory, new SimpleContainer(BlastFurnaceBlockEntity.SLOT_COUNT), new SimpleContainerData(5));
    }

    public boolean isLit() {
        return this.data.get(0) > 0;
    }

    public int getLitProgressScaled(int height) {
        int burnTime = this.data.get(0);
        int burnDuration = this.data.get(1);
        if (burnDuration <= 0 || burnTime <= 0) return 0;
        return Math.min(height, Math.max(1, burnTime * height / burnDuration));
    }

    public int getBurnProgressScaled(int width) {
        int progress = this.data.get(2);
        int total = this.data.get(3);
        if (total <= 0 || progress <= 0) return 0;
        return Math.min(width, progress * width / total);
    }

    @Override
    public boolean supportsEnergyPort() {
        return false;
    }

    @Override
    public PortMode getPortMode(MachinePortSlot slot) {
        return MachinePortConfig.unpackMode(this.data.get(4), slot, false);
    }

    @Override
    public boolean isAutoEject() {
        return MachinePortConfig.unpackAutoEject(this.data.get(4));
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

            if (index == SLOT_OUTPUT || index == SLOT_SLAG) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(current, copy);
            } else if (index < INV_START) {
                if (!this.moveItemStackTo(current, INV_START, HOTBAR_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (BlastFurnaceBlockEntity.isFuel(current)) {
                    if (!this.moveItemStackTo(current, SLOT_FUEL, SLOT_FUEL + 1, false)
                            && !this.moveItemStackTo(current, SLOT_INPUT_1, SLOT_INPUT_2 + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(current, SLOT_INPUT_1, SLOT_INPUT_2 + 1, false)) {
                    if (index >= INV_START && index < INV_END) {
                        if (!this.moveItemStackTo(current, HOTBAR_START, HOTBAR_END, false)) return ItemStack.EMPTY;
                    } else if (index >= HOTBAR_START && index < HOTBAR_END) {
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
