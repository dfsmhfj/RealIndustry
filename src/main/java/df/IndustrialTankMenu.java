package df;

import df.block.IndustrialTankBlockEntity;
import df.io.TankPortConfig;
import df.io.TankPortMode;
import df.io.TankPortSlot;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * 卧式工业储罐菜单：
 * - 内置 2 个流体容器槽：0 = 加注口（含液容器入罐），1 = 输出口（空容器接液出罐）；
 * - 7 项 16-bit 数据同步流体类型、当前量、容量以及 13-bit 打包的 6 接口配置与自动排液开关；
 * - 复用 clickMenuButton 零自定义发包协议完成 6 接口实时切换。
 */
public class IndustrialTankMenu extends AbstractContainerMenu {
    public static final int DATA_AMOUNT_HI = 0;
    public static final int DATA_AMOUNT_LO = 1;
    public static final int DATA_CAPACITY_HI = 2;
    public static final int DATA_CAPACITY_LO = 3;
    public static final int DATA_FLUID_HI = 4;
    public static final int DATA_FLUID_LO = 5;
    public static final int DATA_PORT_CFG = 6;
    public static final int DATA_COUNT = 7;

    public static final int SLOT_FILL = 0;
    public static final int SLOT_DRAIN = 1;
    private static final int PLAYER_INV_START = 2;
    private static final int PLAYER_INV_END = 29;
    private static final int HOTBAR_END = 38;

    private final IndustrialTankBlockEntity blockEntity;
    private final ContainerData data;

    public IndustrialTankMenu(int containerId, Inventory inventory, IndustrialTankBlockEntity blockEntity) {
        this(containerId, inventory, blockEntity, blockEntity.getContainerSlots(), new ContainerData() {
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
                    case DATA_PORT_CFG -> blockEntity.getPortConfig().pack();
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
        this(containerId, inventory, null, new ItemStackHandler(2), new SimpleContainerData(DATA_COUNT));
    }

    private IndustrialTankMenu(int containerId, Inventory playerInventory,
                               IndustrialTankBlockEntity blockEntity,
                               IItemHandler containerSlots, ContainerData data) {
        super(df.registry.ModBlocks.INDUSTRIAL_TANK_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.data = data;

        // 0: 右上加注口 (142, 23)
        this.addSlot(new SlotItemHandler(containerSlots, SLOT_FILL, 142, 23) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return FluidUtil.getFluidContained(stack).map(f -> !f.isEmpty()).orElse(false);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        // 1: 右下输出口 (142, 50)
        this.addSlot(new SlotItemHandler(containerSlots, SLOT_DRAIN, 142, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (stack.isEmpty() || FluidUtil.getFluidHandler(stack).isEmpty()) {
                    return false;
                }
                return FluidUtil.getFluidContained(stack).map(FluidStack::isEmpty).orElse(true);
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

    public TankPortMode getPortMode(TankPortSlot slot) {
        return TankPortConfig.unpackMode(this.data.get(DATA_PORT_CFG), slot);
    }

    public boolean isAutoEject() {
        return TankPortConfig.unpackAutoEject(this.data.get(DATA_PORT_CFG));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.blockEntity != null && this.blockEntity.stillValid(player)) {
            return this.blockEntity.handlePortConfigButton(id);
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
            // 从加注口 / 输出口收回玩家背包
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            boolean hasFluid = FluidUtil.getFluidContained(stack).map(f -> !f.isEmpty()).orElse(false);
            boolean isEmptyContainer = !hasFluid && FluidUtil.getFluidHandler(stack).isPresent();

            if (hasFluid && this.moveItemStackTo(stack, SLOT_FILL, SLOT_FILL + 1, false)) {
                moved = true;
            } else if (isEmptyContainer && this.moveItemStackTo(stack, SLOT_DRAIN, SLOT_DRAIN + 1, false)) {
                moved = true;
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
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    private record FluidStackView(int amount, int fluidId) {
        private FluidStackView(IndustrialTankBlockEntity be) {
            this(be.getTank().getFluidAmount(), be.getTank().isEmpty()
                    ? 0 : BuiltInRegistries.FLUID.getId(be.getTank().getFluid().getFluid()));
        }
    }
}
