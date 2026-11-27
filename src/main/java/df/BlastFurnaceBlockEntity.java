package df;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 多方块高炉主控块实体：
 * - 槽 0、1：两个材料槽
 * - 槽 2：一个燃料槽（接受任意可燃烧燃料，包括煤炭、木炭、焦煤等）
 * - 槽 3：一个产物槽（仅可取出）
 * 工作点燃时同步点亮炉门与顶部烟囱火焰。
 */
public class BlastFurnaceBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {

    public static final TagKey<Item> COAL_COKE_TAG = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "coal_coke")
    );
    public static final TagKey<Item> COAL_COKE_BLOCK_TAG = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/coal_coke")
    );

    public static final int SLOT_INPUT_1 = 0;
    public static final int SLOT_INPUT_2 = 1;
    public static final int SLOT_FUEL = 2;
    public static final int SLOT_OUTPUT = 3;
    public static final int SLOT_COUNT = 4;
    public static final int DEFAULT_SMELT_TIME = 200;

    private static final int[] SLOTS_TOP = new int[]{SLOT_INPUT_1, SLOT_INPUT_2};
    private static final int[] SLOTS_SIDES = new int[]{SLOT_FUEL};
    private static final int[] SLOTS_BOTTOM = new int[]{SLOT_OUTPUT};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int burnTime = 0;
    private int burnDuration = 0;
    private int progress = 0;
    private int totalTime = DEFAULT_SMELT_TIME;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> BlastFurnaceBlockEntity.this.burnTime;
                case 1 -> BlastFurnaceBlockEntity.this.burnDuration;
                case 2 -> BlastFurnaceBlockEntity.this.progress;
                case 3 -> BlastFurnaceBlockEntity.this.totalTime;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> BlastFurnaceBlockEntity.this.burnTime = value;
                case 1 -> BlastFurnaceBlockEntity.this.burnDuration = value;
                case 2 -> BlastFurnaceBlockEntity.this.progress = value;
                case 3 -> BlastFurnaceBlockEntity.this.totalTime = value;
            }
        }

        @Override
        public int getCount() {
            return 4;
        }
    };

    public BlastFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(RealIndustry.BLAST_FURNACE_BE.get(), pos, state);
    }

    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && (
                stack.is(RealIndustry.COKE_COAL.get())
                || stack.is(RealIndustry.COKE_COAL_BLOCK_ITEM.get())
                || stack.is(COAL_COKE_TAG)
                || stack.is(COAL_COKE_BLOCK_TAG)
        );
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlastFurnaceBlockEntity be) {
        boolean wasLit = be.burnTime > 0;
        boolean dirty = false;

        if (be.burnTime > 0) {
            be.burnTime--;
            dirty = true;
        }

        ItemStack result = be.getRecipeResult();
        boolean canSmelt = !result.isEmpty() && be.canAcceptOutput(result);

        if (be.burnTime == 0 && canSmelt) {
            ItemStack fuel = be.items.get(SLOT_FUEL);
            int fuelTicks = fuel.getBurnTime(RecipeType.SMELTING);
            if (fuelTicks > 0) {
                be.burnTime = fuelTicks;
                be.burnDuration = fuelTicks;
                if (fuel.hasCraftingRemainingItem()) {
                    be.items.set(SLOT_FUEL, fuel.getCraftingRemainingItem());
                } else {
                    fuel.shrink(1);
                }
                dirty = true;
            }
        }

        if (be.burnTime > 0 && canSmelt) {
            be.progress++;
            if (be.progress >= be.totalTime) {
                be.consumeInputsAndProduce(result);
                be.progress = 0;
            }
            dirty = true;
        } else if (be.progress > 0) {
            be.progress = Math.max(0, be.progress - 2);
            dirty = true;
        }

        boolean isLit = be.burnTime > 0;
        if (wasLit != isLit || state.getValue(BlastFurnaceControllerBlock.LIT) != isLit) {
            level.setBlock(pos, state.setValue(BlastFurnaceControllerBlock.LIT, isLit), Block.UPDATE_ALL);
            syncChimneyLit(level, pos, state.getValue(BlastFurnaceControllerBlock.FACING), isLit);
            dirty = true;
        }

        if (dirty) {
            be.setChanged();
        }
    }

    /**
     * 同步更新高炉顶部烟囱（baseCenter.above(5)）的点燃状态，使其在工作时冒出熊熊火焰。
     */
    public static void syncChimneyLit(Level level, BlockPos controllerPos, Direction front, boolean lit) {
        BlockPos topChimneyPos = controllerPos.relative(front.getOpposite()).above(5);
        BlockState chimneyState = level.getBlockState(topChimneyPos);
        if (chimneyState.is(RealIndustry.BLAST_FURNACE_CHIMNEY.get())
                && chimneyState.getValue(BlastFurnaceChimneyBlock.LIT) != lit) {
            level.setBlock(topChimneyPos, chimneyState.setValue(BlastFurnaceChimneyBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    /**
     * 高炉双材料冶炼配方（两个材料槽不分顺序）：
     * - 1 铁锭 + 1 任意 #minecraft:coals（煤炭/木炭） -> 1 钢锭
     */
    private ItemStack getRecipeResult() {
        ItemStack a = this.items.get(SLOT_INPUT_1);
        ItemStack b = this.items.get(SLOT_INPUT_2);
        if (a.isEmpty() || b.isEmpty()) {
            return ItemStack.EMPTY;
        }
        boolean steelMatch = (a.is(Items.IRON_INGOT) && b.is(ItemTags.COALS))
                || (b.is(Items.IRON_INGOT) && a.is(ItemTags.COALS));
        if (steelMatch) {
            return new ItemStack(RealIndustry.STEEL_INGOT.get(), 1);
        }
        return ItemStack.EMPTY;
    }

    private boolean canAcceptOutput(ItemStack result) {
        ItemStack output = this.items.get(SLOT_OUTPUT);
        if (output.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(output, result)
                && output.getCount() + result.getCount() <= Math.min(this.getMaxStackSize(), output.getMaxStackSize());
    }

    private void consumeInputsAndProduce(ItemStack result) {
        if (!this.items.get(SLOT_INPUT_1).isEmpty()) {
            this.items.get(SLOT_INPUT_1).shrink(1);
        }
        if (!this.items.get(SLOT_INPUT_2).isEmpty()) {
            this.items.get(SLOT_INPUT_2).shrink(1);
        }
        ItemStack output = this.items.get(SLOT_OUTPUT);
        if (output.isEmpty()) {
            this.items.set(SLOT_OUTPUT, result.copy());
        } else {
            output.grow(result.getCount());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putInt("BurnTime", this.burnTime);
        tag.putInt("BurnDuration", this.burnDuration);
        tag.putInt("Progress", this.progress);
        tag.putInt("TotalTime", this.totalTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
        this.burnTime = tag.getInt("BurnTime");
        this.burnDuration = tag.getInt("BurnDuration");
        this.progress = tag.getInt("Progress");
        int savedTotal = tag.getInt("TotalTime");
        this.totalTime = savedTotal > 0 ? savedTotal : DEFAULT_SMELT_TIME;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.realindustry.blast_furnace");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new BlastFurnaceMenu(containerId, playerInventory, this, this.dataAccess);
    }

    // --- WorldlyContainer 实现 ---

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.DOWN) {
            return SLOTS_BOTTOM;
        }
        return side == Direction.UP ? SLOTS_TOP : SLOTS_SIDES;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return this.canPlaceItem(index, stack);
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
        if (slot == SLOT_OUTPUT) {
            return false;
        }
        if (slot == SLOT_FUEL) {
            return isFuel(stack);
        }
        return true;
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
