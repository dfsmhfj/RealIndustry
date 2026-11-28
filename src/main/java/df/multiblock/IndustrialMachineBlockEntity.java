package df.multiblock;

import df.registry.ModBlocks;
import df.registry.ModMaterials;
import df.registry.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * 8 台真实比例多方块工业机器的统一 BlockEntity：
 * - 槽 0, 1, 2：三个无序原料输入槽
 * - 槽 3：燃料槽（接受任意熔炉燃料 / 煤粉 / 焦煤 / 焦煤粉；转炉为放热吹炼免燃料）
 * - 槽 4：辅助槽（液压冲压机放永久模具 / 需水机器放水桶自动注水）
 * - 槽 5：主产物输出槽
 * - 槽 6：副产物输出槽
 * 内置 4000mB 储水槽：支持水桶右键注水、GUI 槽注水、以及紧邻水源方块自动补水。
 */
public class IndustrialMachineBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {

    public static final int SLOT_IN_0 = 0;
    public static final int SLOT_IN_1 = 1;
    public static final int SLOT_IN_2 = 2;
    public static final int SLOT_FUEL = 3;
    public static final int SLOT_AUX = 4;
    public static final int SLOT_OUT_MAIN = 5;
    public static final int SLOT_OUT_BY = 6;
    public static final int SLOT_COUNT = 7;

    public static final int MAX_WATER_MB = 4000;

    private static final int[] SLOTS_TOP = new int[]{SLOT_IN_0, SLOT_IN_1, SLOT_IN_2};
    private static final int[] SLOTS_SIDES = new int[]{SLOT_FUEL, SLOT_AUX};
    private static final int[] SLOTS_BOTTOM = new int[]{SLOT_OUT_MAIN, SLOT_OUT_BY};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int burnTime = 0;
    private int burnDuration = 0;
    private int progress = 0;
    private int totalTime = 80;
    private int waterMb = 0;
    private int waterScanCooldown = 0;
    private boolean rolesSynced = false;

    /**
     * 安全 16-bit 编码：
     * 0 = 燃烧比例 (0..1000)
     * 1 = 进度 (0..totalTime)
     * 2 = 总耗时
     * 3 = 水量 mB (0..4000)
     * 4 = 工作态标志 (0/1)
     */
    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> burnTime > 0 ? Math.max(1, (int) ((long) burnTime * 1000L / Math.max(1, burnDuration))) : 0;
                case 1 -> progress;
                case 2 -> totalTime;
                case 3 -> waterMb;
                case 4 -> isActiveRunning() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> {
                    burnTime = value;
                    burnDuration = 1000;
                }
                case 1 -> progress = value;
                case 2 -> totalTime = value;
                case 3 -> waterMb = value;
            }
        }

        @Override
        public int getCount() {
            return 5;
        }
    };

    public IndustrialMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INDUSTRIAL_MACHINE_BE.get(), pos, state);
    }

    public MultiblockType getMachineType() {
        if (this.getBlockState().getBlock() instanceof MultiblockControllerBlock ctrl) {
            return ctrl.getMachineType();
        }
        return MultiblockType.JAW_CRUSHER;
    }

    public static boolean isMold(ItemStack stack) {
        return stack.is(ModMaterials.MOLD_PLATE.get())
                || stack.is(ModMaterials.MOLD_GEAR.get())
                || stack.is(ModMaterials.MOLD_PIPE.get())
                || stack.is(ModMaterials.MOLD_CASING.get());
    }

    public static boolean isFuelStack(ItemStack stack) {
        return !stack.isEmpty() && stack.getBurnTime(RecipeType.SMELTING) > 0;
    }

    public boolean tryFillWaterBucket(Player player, InteractionHand hand, ItemStack stack) {
        if (!getMachineType().usesWater() || this.waterMb >= MAX_WATER_MB) {
            return false;
        }
        if (this.level != null && !this.level.isClientSide) {
            this.waterMb = Math.min(MAX_WATER_MB, this.waterMb + 1000);
            if (!player.isCreative()) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }
            this.level.playSound(null, this.worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8F, 1.0F);
            this.setChanged();
        }
        return true;
    }

    private boolean isActiveRunning() {
        MultiblockType type = getMachineType();
        if (type.usesFuel()) {
            return this.burnTime > 0;
        }
        return this.progress > 0;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, IndustrialMachineBlockEntity be) {
        MultiblockType type = be.getMachineType();
        if (!be.rolesSynced) {
            be.rolesSynced = true;
            MultiblockPattern.syncPartsRoles(level, pos, state.getValue(MultiblockControllerBlock.FACING), type);
        }
        boolean wasActive = state.getValue(MultiblockControllerBlock.LIT);
        boolean dirty = false;

        // 1. 需水机器：GUI 水桶槽抽水 + 紧邻水源自动取水
        if (type.usesWater()) {
            ItemStack aux = be.items.get(SLOT_AUX);
            if (aux.is(Items.WATER_BUCKET) && be.waterMb <= MAX_WATER_MB - 1000) {
                be.waterMb = Math.min(MAX_WATER_MB, be.waterMb + 1000);
                be.items.set(SLOT_AUX, new ItemStack(Items.BUCKET));
                dirty = true;
            }
            if (be.waterMb < MAX_WATER_MB) {
                be.waterScanCooldown++;
                if (be.waterScanCooldown >= 20) {
                    be.waterScanCooldown = 0;
                    if (be.hasAdjacentWaterSource(level, pos, state.getValue(MultiblockControllerBlock.FACING), type)) {
                        be.waterMb = Math.min(MAX_WATER_MB, be.waterMb + 250);
                        dirty = true;
                    }
                }
            }
        }

        // 2. 燃烧燃料消耗
        if (type.usesFuel() && be.burnTime > 0) {
            be.burnTime--;
            dirty = true;
        }

        // 3. 匹配配方
        ItemStack[] ins = new ItemStack[]{
                be.items.get(SLOT_IN_0),
                be.items.get(SLOT_IN_1),
                be.items.get(SLOT_IN_2)
        };
        ModRecipes.MatchResult match = ModRecipes.matchMachine(type, ins, be.items.get(SLOT_AUX), be.waterMb);
        boolean canProcess = match != null && be.canAcceptOutputs(match.recipe());

        if (canProcess) {
            be.totalTime = match.recipe().processTime();
            // 需燃料机器尝试点火
            if (type.usesFuel() && be.burnTime == 0) {
                ItemStack fuel = be.items.get(SLOT_FUEL);
                int fuelTicks = fuel.getBurnTime(RecipeType.SMELTING);
                if (fuelTicks > 0) {
                    // 工业高效率：机械原动机燃效放大 2 倍，减少频繁添煤
                    int boosted = fuelTicks * 2;
                    be.burnTime = boosted;
                    be.burnDuration = boosted;
                    if (fuel.hasCraftingRemainingItem()) {
                        be.items.set(SLOT_FUEL, fuel.getCraftingRemainingItem());
                    } else {
                        fuel.shrink(1);
                    }
                    dirty = true;
                }
            }

            if (!type.usesFuel() || be.burnTime > 0) {
                be.progress++;
                if (be.progress >= be.totalTime) {
                    be.finishRecipe(level, match);
                    be.progress = 0;
                }
                dirty = true;
            } else if (be.progress > 0) {
                be.progress = Math.max(0, be.progress - 2);
                dirty = true;
            }
        } else if (be.progress > 0) {
            be.progress = Math.max(0, be.progress - 2);
            dirty = true;
        }

        // 4. 同步整台多方块点燃/运行状态（驱动发光、火焰与水流粒子）
        boolean nowActive = type.usesFuel() ? (be.burnTime > 0 && canProcess) : (be.progress > 0);
        if (wasActive != nowActive) {
            Direction facing = state.getValue(MultiblockControllerBlock.FACING);
            level.setBlock(pos, state.setValue(MultiblockControllerBlock.LIT, nowActive), Block.UPDATE_ALL);
            MultiblockPattern.syncPartsLit(level, pos, facing, type, nowActive);
            dirty = true;
        }

        if (dirty) {
            be.setChanged();
        }
    }

    private boolean hasAdjacentWaterSource(Level level, BlockPos ctrlPos, Direction facing, MultiblockType type) {
        // 检查机器底面四周是否有原版水源方块
        for (int rz = -1; rz <= type.depth(); rz++) {
            for (int rx = -1; rx <= type.width(); rx++) {
                if (rx >= 0 && rx < type.width() && rz >= 0 && rz < type.depth()) {
                    continue;
                }
                BlockPos check = MultiblockPattern.localToWorld(ctrlPos, facing, type, rx, 0, rz);
                FluidState fs = level.getFluidState(check);
                if (fs.is(FluidTags.WATER) && fs.isSource()) {
                    return true;
                }
                FluidState fsBelow = level.getFluidState(check.below());
                if (fsBelow.is(FluidTags.WATER) && fsBelow.isSource()) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canAcceptOutputs(ModRecipes.MachineRecipe recipe) {
        if (!canMergeInto(SLOT_OUT_MAIN, recipe.output())) {
            return false;
        }
        if (!recipe.byproduct().isEmpty() && recipe.byproductChance() >= 1.0F) {
            return canMergeInto(SLOT_OUT_BY, recipe.byproduct());
        }
        return true;
    }

    private boolean canMergeInto(int slot, ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        ItemStack existing = this.items.get(slot);
        if (existing.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(existing, stack)
                && existing.getCount() + stack.getCount() <= Math.min(this.getMaxStackSize(), existing.getMaxStackSize());
    }

    private void finishRecipe(Level level, ModRecipes.MatchResult match) {
        ModRecipes.MachineRecipe r = match.recipe();
        // 扣除原料
        for (int i = 0; i < r.inputs().size(); i++) {
            int slotIdx = match.slotIndices()[i];
            this.items.get(slotIdx).shrink(r.inputs().get(i).count());
        }
        // 扣水
        if (r.waterCost() > 0) {
            this.waterMb = Math.max(0, this.waterMb - r.waterCost());
        }
        // 产出主产物
        insertOutput(SLOT_OUT_MAIN, r.output());
        // 概率产出副产物
        if (!r.byproduct().isEmpty()) {
            if (r.byproductChance() >= 1.0F || level.random.nextFloat() < r.byproductChance()) {
                insertOutput(SLOT_OUT_BY, r.byproduct());
            }
        }
    }

    private void insertOutput(int slot, ItemStack produced) {
        if (produced.isEmpty()) {
            return;
        }
        ItemStack existing = this.items.get(slot);
        if (existing.isEmpty()) {
            this.items.set(slot, produced.copy());
        } else if (ItemStack.isSameItemSameComponents(existing, produced)) {
            int space = Math.min(this.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
            if (space > 0) {
                existing.grow(Math.min(space, produced.getCount()));
            }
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
        tag.putInt("WaterMb", this.waterMb);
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
        this.totalTime = savedTotal > 0 ? savedTotal : 80;
        this.waterMb = Math.min(MAX_WATER_MB, Math.max(0, tag.getInt("WaterMb")));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getMachineType().translationKey());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new IndustrialMachineMenu(containerId, playerInventory, this, this.dataAccess, getMachineType());
    }

    // --- WorldlyContainer ---

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.DOWN) return SLOTS_BOTTOM;
        return side == Direction.UP ? SLOTS_TOP : SLOTS_SIDES;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index == SLOT_OUT_MAIN || index == SLOT_OUT_BY;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : this.items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(this.items, slot, amount);
        if (!res.isEmpty()) this.setChanged();
        return res;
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
        if (slot == SLOT_OUT_MAIN || slot == SLOT_OUT_BY) return false;
        MultiblockType type = getMachineType();
        if (slot == SLOT_FUEL) return type.usesFuel() && isFuelStack(stack);
        if (slot == SLOT_AUX) {
            if (type.usesMold()) return isMold(stack);
            if (type.usesWater()) return stack.is(Items.WATER_BUCKET);
            return false;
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
                ) <= 144.0D;
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.setChanged();
    }
}
