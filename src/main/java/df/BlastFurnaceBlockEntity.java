package df;

import df.io.MachinePortConfig;
import df.io.MachinePortSlot;
import df.io.PortItemHandler;
import df.io.PortMode;
import df.registry.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 多方块高炉主控块实体（升级真实冶金双产物版）：
 * - 槽 0、1：两个材料槽（铁矿/铁精矿 + 石灰石熔剂/煤炭 -> 铁锭/钢锭 + 高炉矿渣）
 * - 槽 2：焦煤燃料槽（仅接受焦煤 / 焦煤块 / 焦煤粉）
 * - 槽 3：主产物槽（铁锭 / 钢锭）
 * - 槽 4：副产物矿渣槽（高炉矿渣）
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
    public static final int SLOT_SLAG = 4;
    public static final int SLOT_COUNT = 5;
    public static final int DEFAULT_SMELT_TIME = 160;

    private static final int[] SLOTS_TOP = new int[]{SLOT_INPUT_1, SLOT_INPUT_2};
    private static final int[] SLOTS_SIDES = new int[]{SLOT_FUEL};
    private static final int[] SLOTS_BOTTOM = new int[]{SLOT_OUTPUT, SLOT_SLAG};
    private static final int[] SLOTS_PORT_INPUT = new int[]{SLOT_FUEL, SLOT_INPUT_1, SLOT_INPUT_2};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final MachinePortConfig portConfig = new MachinePortConfig(false);
    private int burnTime = 0;
    private int burnDuration = 0;
    private int progress = 0;
    private int totalTime = DEFAULT_SMELT_TIME;
    private boolean portsSynced = false;

    // 燃烧比例以 0..1000 同步，彻底避免焦煤块 64000t 触发 ContainerData 16-bit 溢出
    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> burnTime > 0 ? Math.max(1, (int) ((long) burnTime * 1000L / Math.max(1, burnDuration))) : 0;
                case 1 -> 1000;
                case 2 -> BlastFurnaceBlockEntity.this.progress;
                case 3 -> BlastFurnaceBlockEntity.this.totalTime;
                case 4 -> BlastFurnaceBlockEntity.this.portConfig.pack();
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
                case 4 -> BlastFurnaceBlockEntity.this.portConfig.unpack(value);
            }
        }

        @Override
        public int getCount() {
            return 5;
        }
    };

    public BlastFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(RealIndustry.BLAST_FURNACE_BE.get(), pos, state);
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
            Direction front = this.getBlockState().getValue(BlastFurnaceControllerBlock.FACING);
            BlastFurnaceMultiblock.syncPortBlocks(this.level, this.worldPosition, front, this.portConfig);
        }
        return true;
    }

    @Nullable
    public IItemHandler getPortItemHandler(MachinePortSlot slot) {
        PortMode mode = this.portConfig.getMode(slot);
        if (mode == PortMode.ITEM_INPUT) {
            return PortItemHandler.forInput(this, SLOTS_PORT_INPUT, (realSlot, stack) -> {
                if (realSlot == SLOT_FUEL) return isFuel(stack);
                if (realSlot == SLOT_INPUT_1 || realSlot == SLOT_INPUT_2) return !isFuel(stack);
                return false;
            });
        }
        if (mode == PortMode.ITEM_OUTPUT) {
            return PortItemHandler.forOutput(this, SLOTS_BOTTOM);
        }
        return null;
    }

    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && (
                stack.is(RealIndustry.COKE_COAL.get())
                || stack.is(RealIndustry.COKE_COAL_BLOCK_ITEM.get())
                || stack.is(df.registry.ModMaterials.COKE_DUST.get())
                || stack.is(COAL_COKE_TAG)
                || stack.is(COAL_COKE_BLOCK_TAG)
        );
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlastFurnaceBlockEntity be) {
        if (!be.portsSynced) {
            be.portsSynced = true;
            BlastFurnaceMultiblock.syncPortBlocks(level, pos, state.getValue(BlastFurnaceControllerBlock.FACING), be.portConfig);
        }
        boolean wasLit = be.burnTime > 0;
        boolean dirty = false;

        if (be.burnTime > 0) {
            be.burnTime--;
            dirty = true;
        }

        ModRecipes.BlastRecipe recipe = ModRecipes.matchBlastFurnace(be.items.get(SLOT_INPUT_1), be.items.get(SLOT_INPUT_2));
        boolean canSmelt = recipe != null && be.canAcceptOutputs(recipe);
        if (recipe != null) {
            be.totalTime = recipe.processTime();
        }

        if (be.burnTime == 0 && canSmelt) {
            ItemStack fuel = be.items.get(SLOT_FUEL);
            int fuelTicks = fuel.getBurnTime(RecipeType.SMELTING);
            if (fuelTicks > 0 && isFuel(fuel)) {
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
                be.consumeInputsAndProduce(recipe);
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

        if (be.portConfig.isAutoEject() && level.getGameTime() % 10L == 0L) {
            Direction front = state.getValue(BlastFurnaceControllerBlock.FACING);
            for (MachinePortSlot slot : MachinePortSlot.values()) {
                if (be.portConfig.getMode(slot) == PortMode.ITEM_OUTPUT) {
                    BlockPos portPos = BlastFurnaceMultiblock.portWorldPos(pos, front, slot);
                    if (PortItemHandler.autoEjectFromSlots(level, portPos, slot.outwardDirection(front), be, SLOTS_BOTTOM)) {
                        dirty = true;
                    }
                }
            }
        }

        if (dirty) {
            be.setChanged();
        }
    }

    public static void syncChimneyLit(Level level, BlockPos controllerPos, Direction front, boolean lit) {
        BlockPos topChimneyPos = controllerPos.relative(front.getOpposite()).above(5);
        BlockState chimneyState = level.getBlockState(topChimneyPos);
        if (chimneyState.is(RealIndustry.BLAST_FURNACE_CHIMNEY.get())
                && chimneyState.getValue(BlastFurnaceChimneyBlock.LIT) != lit) {
            level.setBlock(topChimneyPos, chimneyState.setValue(BlastFurnaceChimneyBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private boolean canAcceptOutputs(ModRecipes.BlastRecipe recipe) {
        return canMerge(SLOT_OUTPUT, recipe.output()) && canMerge(SLOT_SLAG, recipe.slagOutput());
    }

    private boolean canMerge(int slot, ItemStack result) {
        if (result.isEmpty()) return true;
        ItemStack existing = this.items.get(slot);
        if (existing.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(existing, result)
                && existing.getCount() + result.getCount() <= Math.min(this.getMaxStackSize(), existing.getMaxStackSize());
    }

    private void consumeInputsAndProduce(ModRecipes.BlastRecipe recipe) {
        if (!this.items.get(SLOT_INPUT_1).isEmpty()) {
            this.items.get(SLOT_INPUT_1).shrink(1);
        }
        if (!this.items.get(SLOT_INPUT_2).isEmpty()) {
            this.items.get(SLOT_INPUT_2).shrink(1);
        }
        insertResult(SLOT_OUTPUT, recipe.output());
        insertResult(SLOT_SLAG, recipe.slagOutput());
    }

    private void insertResult(int slot, ItemStack result) {
        if (result.isEmpty()) return;
        ItemStack existing = this.items.get(slot);
        if (existing.isEmpty()) {
            this.items.set(slot, result.copy());
        } else {
            existing.grow(result.getCount());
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
        this.portConfig.save(tag);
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
        this.portConfig.load(tag);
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

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.DOWN) return SLOTS_BOTTOM;
        return side == Direction.UP ? SLOTS_TOP : SLOTS_SIDES;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return this.canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index == SLOT_OUTPUT || index == SLOT_SLAG;
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) return false;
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
        if (!result.isEmpty()) this.setChanged();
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
        if (slot == SLOT_OUTPUT || slot == SLOT_SLAG) return false;
        if (slot == SLOT_FUEL) return isFuel(stack);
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
