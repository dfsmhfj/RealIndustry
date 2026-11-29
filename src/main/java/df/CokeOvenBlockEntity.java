package df;

import df.io.MachinePortConfig;
import df.io.MachinePortSlot;
import df.io.PortItemHandler;
import df.io.PortMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 焦炉主控块实体：无燃料槽，输入 #minecraft:coals（煤炭、木炭），
 * 经过 20 秒（400 tick）干馏转化为焦煤（realindustry:coke_coal）。
 */
public class CokeOvenBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_COUNT = 2;
    public static final int PROCESS_TIME = 400; // 20 秒 * 20 tick/秒

    private static final int[] SLOTS_INPUT = new int[]{SLOT_INPUT};
    private static final int[] SLOTS_OUTPUT = new int[]{SLOT_OUTPUT};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final MachinePortConfig portConfig = new MachinePortConfig(false);
    private int progress = 0;
    private boolean portsSynced = false;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> CokeOvenBlockEntity.this.progress;
                case 1 -> PROCESS_TIME;
                case 2 -> CokeOvenBlockEntity.this.portConfig.pack();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                CokeOvenBlockEntity.this.progress = value;
            } else if (index == 2) {
                CokeOvenBlockEntity.this.portConfig.unpack(value);
            }
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public CokeOvenBlockEntity(BlockPos pos, BlockState state) {
        super(RealIndustry.COKE_OVEN_BE.get(), pos, state);
    }

    public MachinePortConfig getPortConfig() {
        return this.portConfig;
    }

    public boolean handlePortConfigButton(int buttonId) {
        if (!this.portConfig.handleButtonClick(buttonId)) {
            return false;
        }
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            Direction front = this.getBlockState().getValue(CokeOvenControllerBlock.FACING);
            CokeOvenMultiblock.syncPortBlocks(this.level, this.worldPosition, front, this.portConfig);
        }
        return true;
    }

    @Nullable
    public IItemHandler getPortItemHandler(MachinePortSlot slot) {
        PortMode mode = this.portConfig.getMode(slot);
        if (mode == PortMode.ITEM_INPUT) {
            return PortItemHandler.forInput(this, SLOTS_INPUT, (realSlot, stack) -> realSlot == SLOT_INPUT && isCarbonInput(stack));
        }
        if (mode == PortMode.ITEM_OUTPUT) {
            return PortItemHandler.forOutput(this, SLOTS_OUTPUT);
        }
        return null;
    }

    public static boolean isCarbonInput(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ItemTags.COALS);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CokeOvenBlockEntity be) {
        if (!be.portsSynced) {
            be.portsSynced = true;
            CokeOvenMultiblock.syncPortBlocks(level, pos, state.getValue(CokeOvenControllerBlock.FACING), be.portConfig);
        }
        boolean wasLit = state.getValue(CokeOvenControllerBlock.LIT);
        boolean dirty = false;
        boolean working = false;

        if (be.canProcess()) {
            working = true;
            be.progress++;
            if (be.progress >= PROCESS_TIME) {
                be.finishProcess();
                be.progress = 0;
            }
            dirty = true;
        } else if (be.progress != 0) {
            be.progress = 0;
            dirty = true;
        }

        if (wasLit != working) {
            level.setBlock(pos, state.setValue(CokeOvenControllerBlock.LIT, working), Block.UPDATE_ALL);
            dirty = true;
        }

        if (be.portConfig.isAutoEject() && level.getGameTime() % 10L == 0L) {
            Direction front = state.getValue(CokeOvenControllerBlock.FACING);
            for (MachinePortSlot slot : MachinePortSlot.values()) {
                if (be.portConfig.getMode(slot) == PortMode.ITEM_OUTPUT) {
                    BlockPos portPos = CokeOvenMultiblock.portWorldPos(pos, front, slot);
                    if (PortItemHandler.autoEjectFromSlots(level, portPos, slot.outwardDirection(front), be, SLOTS_OUTPUT)) {
                        dirty = true;
                    }
                }
            }
        }

        if (dirty) {
            be.setChanged();
        }
    }

    private boolean canProcess() {
        ItemStack input = this.items.get(SLOT_INPUT);
        if (!isCarbonInput(input)) {
            return false;
        }
        ItemStack output = this.items.get(SLOT_OUTPUT);
        if (output.isEmpty()) {
            return true;
        }
        return output.is(RealIndustry.COKE_COAL.get())
                && output.getCount() < Math.min(this.getMaxStackSize(), output.getMaxStackSize());
    }

    private void finishProcess() {
        ItemStack input = this.items.get(SLOT_INPUT);
        input.shrink(1);

        ItemStack output = this.items.get(SLOT_OUTPUT);
        if (output.isEmpty()) {
            this.items.set(SLOT_OUTPUT, new ItemStack(RealIndustry.COKE_COAL.get(), 1));
        } else {
            output.grow(1);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putInt("Progress", this.progress);
        this.portConfig.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
        this.progress = Math.max(0, Math.min(PROCESS_TIME, tag.getInt("Progress")));
        this.portConfig.load(tag);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.realindustry.coke_oven");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CokeOvenMenu(containerId, playerInventory, this, this.dataAccess);
    }

    // --- WorldlyContainer 实现 ---

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? SLOTS_OUTPUT : SLOTS_INPUT;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return index == SLOT_INPUT && isCarbonInput(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index == SLOT_OUTPUT;
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
        if (!result.isEmpty()) {
            this.setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        stack.limitSize(this.getMaxStackSize(stack));
        this.setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_INPUT && isCarbonInput(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.level != null
                && this.level.getBlockEntity(this.worldPosition) == this
                && player.distanceToSqr(
                        this.worldPosition.getX() + 0.5D,
                        this.worldPosition.getY() + 0.5D,
                        this.worldPosition.getZ() + 0.5D
                ) <= 64.0D;
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.setChanged();
    }
}
