package df.io;

import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * 面向物理接口方块的精准 NeoForge IItemHandler 包装器：
 * - 输入模式（ITEM_INPUT）：只进不出，并智能避免同类物料占满双原料槽；
 * - 输出模式（ITEM_OUTPUT）：只出不进，并配套自动弹出推送工具。
 */
public final class PortItemHandler implements IItemHandler {

    private final Container container;
    private final int[] exposedSlots;
    private final boolean allowInsert;
    private final boolean allowExtract;
    private final BiPredicate<Integer, ItemStack> validator;

    private PortItemHandler(Container container, int[] exposedSlots, boolean allowInsert,
                            boolean allowExtract, BiPredicate<Integer, ItemStack> validator) {
        this.container = container;
        this.exposedSlots = exposedSlots;
        this.allowInsert = allowInsert;
        this.allowExtract = allowExtract;
        this.validator = validator;
    }

    public static IItemHandler forInput(Container container, int[] inputSlots, BiPredicate<Integer, ItemStack> validator) {
        return new PortItemHandler(container, inputSlots, true, false, validator);
    }

    public static IItemHandler forOutput(Container container, int[] outputSlots) {
        return new PortItemHandler(container, outputSlots, false, true, (slot, stack) -> false);
    }

    @Override
    public int getSlots() {
        return this.exposedSlots.length;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        if (index < 0 || index >= this.exposedSlots.length) {
            return ItemStack.EMPTY;
        }
        return this.container.getItem(this.exposedSlots[index]);
    }

    @Override
    public ItemStack insertItem(int index, ItemStack stack, boolean simulate) {
        if (!this.allowInsert || stack.isEmpty() || index < 0 || index >= this.exposedSlots.length) {
            return stack;
        }
        int realSlot = this.exposedSlots[index];
        if (!this.validator.test(realSlot, stack)) {
            return stack;
        }
        ItemStack existing = this.container.getItem(realSlot);
        int limit = Math.min(getSlotLimit(index), stack.getMaxStackSize());

        // 若当前是空槽，且其他允许的输入槽中已经存在同种且未满的物品，则让管道优先落入已有同类槽位
        if (existing.isEmpty()) {
            for (int otherReal : this.exposedSlots) {
                if (otherReal == realSlot) continue;
                ItemStack other = this.container.getItem(otherReal);
                if (!other.isEmpty()
                        && ItemStack.isSameItemSameComponents(other, stack)
                        && other.getCount() < Math.min(this.container.getMaxStackSize(other), other.getMaxStackSize())
                        && this.validator.test(otherReal, stack)) {
                    return stack;
                }
            }
            int toInsert = Math.min(stack.getCount(), limit);
            if (!simulate) {
                this.container.setItem(realSlot, stack.copyWithCount(toInsert));
                this.container.setChanged();
            }
            return stack.getCount() == toInsert ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - toInsert);
        }

        if (!ItemStack.isSameItemSameComponents(existing, stack)) {
            return stack;
        }
        int space = limit - existing.getCount();
        if (space <= 0) {
            return stack;
        }
        int toInsert = Math.min(stack.getCount(), space);
        if (!simulate) {
            existing.grow(toInsert);
            this.container.setChanged();
        }
        return stack.getCount() == toInsert ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - toInsert);
    }

    @Override
    public ItemStack extractItem(int index, int amount, boolean simulate) {
        if (!this.allowExtract || amount <= 0 || index < 0 || index >= this.exposedSlots.length) {
            return ItemStack.EMPTY;
        }
        int realSlot = this.exposedSlots[index];
        ItemStack existing = this.container.getItem(realSlot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int toExtract = Math.min(amount, existing.getCount());
        ItemStack extracted = existing.copyWithCount(toExtract);
        if (!simulate) {
            existing.shrink(toExtract);
            if (existing.isEmpty()) {
                this.container.setItem(realSlot, ItemStack.EMPTY);
            } else {
                this.container.setChanged();
            }
        }
        return extracted;
    }

    @Override
    public int getSlotLimit(int index) {
        if (index < 0 || index >= this.exposedSlots.length) {
            return 0;
        }
        return this.container.getMaxStackSize();
    }

    @Override
    public boolean isItemValid(int index, ItemStack stack) {
        if (!this.allowInsert || index < 0 || index >= this.exposedSlots.length) {
            return false;
        }
        return this.validator.test(this.exposedSlots[index], stack);
    }

    /**
     * 自动弹出：将指定输出槽的产物尝试推送给接口外侧紧邻的任意容器或物品管道。
     * @return 若成功推出至少 1 件物品返回 true。
     */
    public static boolean autoEjectFromSlots(Level level, BlockPos portPos, Direction outwardDir,
                                             Container container, int[] outputSlots) {
        BlockPos targetPos = portPos.relative(outwardDir);
        IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, outwardDir.getOpposite());
        if (target == null) {
            return false;
        }
        boolean movedAny = false;
        for (int slot : outputSlots) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            // 每次弹出最多 16 件，兼顾吞吐量与平滑流水线节奏
            int tryCount = Math.min(stack.getCount(), 16);
            ItemStack probe = stack.copyWithCount(tryCount);
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(target, probe, false);
            int inserted = tryCount - remainder.getCount();
            if (inserted > 0) {
                stack.shrink(inserted);
                if (stack.isEmpty()) {
                    container.setItem(slot, ItemStack.EMPTY);
                } else {
                    container.setChanged();
                }
                movedAny = true;
            }
        }
        return movedAny;
    }
}
