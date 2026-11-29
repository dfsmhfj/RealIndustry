package df;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import df.block.IndustrialTankBlockEntity;

/** 储罐无物品槽监控菜单，六项 16-bit 数据同步流体类型、当前量和容量。 */
public class IndustrialTankMenu extends AbstractContainerMenu {
    public static final int DATA_AMOUNT_HI = 0;
    public static final int DATA_AMOUNT_LO = 1;
    public static final int DATA_CAPACITY_HI = 2;
    public static final int DATA_CAPACITY_LO = 3;
    public static final int DATA_FLUID_HI = 4;
    public static final int DATA_FLUID_LO = 5;
    public static final int DATA_COUNT = 6;

    private static final int INV_END = 27;
    private static final int HOTBAR_END = 36;

    private final IndustrialTankBlockEntity blockEntity;
    private final ContainerData data;

    public IndustrialTankMenu(int containerId, Inventory inventory, IndustrialTankBlockEntity blockEntity) {
        this(containerId, inventory, blockEntity, new ContainerData() {
            @Override
            public int get(int index) {
                FluidStackView fluid = new FluidStackView(blockEntity);
                return switch (index) {
                    case DATA_AMOUNT_HI -> (fluid.amount() >>> 16) & 0xFFFF;
                    case DATA_AMOUNT_LO -> fluid.amount() & 0xFFFF;
                    case DATA_CAPACITY_HI -> (IndustrialTankBlockEntity.CAPACITY >>> 16) & 0xFFFF;
                    case DATA_CAPACITY_LO -> IndustrialTankBlockEntity.CAPACITY & 0xFFFF;
                    case DATA_FLUID_HI -> (fluid.fluidId() >>> 16) & 0xFFFF;
                    case DATA_FLUID_LO -> fluid.fluidId() & 0xFFFF;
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

    public IndustrialTankMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, null, new SimpleContainerData(DATA_COUNT));
    }

    private IndustrialTankMenu(int containerId, Inventory playerInventory,
                               IndustrialTankBlockEntity blockEntity, ContainerData data) {
        super(df.registry.ModBlocks.INDUSTRIAL_TANK_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.data = data;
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

    private int readInt32(int hi, int lo) {
        return ((this.data.get(hi) & 0xFFFF) << 16) | (this.data.get(lo) & 0xFFFF);
    }

    public int getAmount() {
        return readInt32(DATA_AMOUNT_HI, DATA_AMOUNT_LO);
    }

    public int getCapacity() {
        return readInt32(DATA_CAPACITY_HI, DATA_CAPACITY_LO);
    }

    public Fluid getFluid() {
        return BuiltInRegistries.FLUID.byId(readInt32(DATA_FLUID_HI, DATA_FLUID_LO));
    }

    public int getAmountScaled(int height) {
        int amount = getAmount();
        int capacity = getCapacity();
        return amount <= 0 || capacity <= 0 ? 0
                : Math.min(height, Math.max(1, (int) ((long) amount * height / capacity)));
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
        ItemStack original = slot.getItem().copy();
        if (index < INV_END) {
            if (!this.moveItemStackTo(slot.getItem(), INV_END, HOTBAR_END, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(slot.getItem(), 0, INV_END, false)) {
            return ItemStack.EMPTY;
        }
        if (slot.getItem().isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, slot.getItem());
        return original;
    }

    private record FluidStackView(int amount, int fluidId) {
        private FluidStackView(IndustrialTankBlockEntity be) {
            this(be.getTank().getFluidAmount(), be.getTank().isEmpty()
                    ? 0 : BuiltInRegistries.FLUID.getId(be.getTank().getFluid().getFluid()));
        }
    }
}
