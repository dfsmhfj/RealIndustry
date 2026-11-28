package df.item;

import df.RealIndustry;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * 基础工业电池（1,000 FE / 1 KFE）：
 * - 采用 NeoForge 1.21.1 原生 DataComponent 与 Capabilities.EnergyStorage.ITEM 标准；
 * - 默认满电（1,000 / 1,000 FE）便于测试，可放入所有电动机器与抽油机的电池插槽持续供电；
 * - 支持外部充电机回充，并在物品栏显示动态电量进度条与精确 FE 提示。
 */
public class BatteryItem extends Item {

    public static final int CAPACITY = 1_000;
    public static final int MAX_TRANSFER = 100;

    private final int capacity;
    private final int maxTransfer;

    public BatteryItem(Properties properties, int capacity, int maxTransfer) {
        super(properties.stacksTo(1));
        this.capacity = capacity;
        this.maxTransfer = maxTransfer;
    }

    public int getCapacity() {
        return this.capacity;
    }

    public int getMaxTransfer() {
        return this.maxTransfer;
    }

    public static int getEnergy(ItemStack stack) {
        return Math.max(0, stack.getOrDefault(RealIndustry.ENERGY_COMPONENT.get(), 0));
    }

    public static void setEnergy(ItemStack stack, int energy, int capacity) {
        stack.set(RealIndustry.ENERGY_COMPONENT.get(), Mth.clamp(energy, 0, capacity));
    }

    public ItemStack createFullStack() {
        ItemStack stack = new ItemStack(this);
        setEnergy(stack, this.capacity, this.capacity);
        return stack;
    }

    public ItemStack createEmptyStack() {
        ItemStack stack = new ItemStack(this);
        setEnergy(stack, 0, this.capacity);
        return stack;
    }

    @Override
    public ItemStack getDefaultInstance() {
        return createFullStack();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int stored = getEnergy(stack);
        if (this.capacity <= 0) {
            return 0;
        }
        return Math.round(13.0F * stored / this.capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = this.capacity <= 0 ? 0.0F : (float) getEnergy(stack) / (float) this.capacity;
        if (ratio >= 0.55F) {
            return 0x34D399; // 满电工业青绿
        }
        if (ratio >= 0.22F) {
            return 0xFBBF24; // 半电工业琥珀
        }
        return 0xEF4444;     // 低电警示赤红
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int stored = getEnergy(stack);
        ChatFormatting color = stored > 0 ? ChatFormatting.AQUA : ChatFormatting.RED;
        tooltip.add(Component.translatable(
                "tooltip.realindustry.battery_energy",
                String.format(Locale.ROOT, "%,d", stored),
                String.format(Locale.ROOT, "%,d", this.capacity)
        ).withStyle(color));
        tooltip.add(Component.translatable("tooltip.realindustry.battery_hint")
                .withStyle(ChatFormatting.GRAY));
    }

    /**
     * 判断任意物品是否为可向机器放电的 FE 电池（兼容本模组及全生态 NeoForge FE 电池）。
     */
    public static boolean isDischargeableBattery(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        IEnergyStorage storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return storage != null && storage.canExtract();
    }

    /**
     * 每 tick 尝试从电池物品槽向机器内部 FE 缓存充入能量，返回实际传输的 FE 数值。
     */
    public static int drainIntoMachine(ItemStack batteryStack, IEnergyStorage machineEnergy, int maxPerTick) {
        if (batteryStack.isEmpty() || machineEnergy == null || !machineEnergy.canReceive()) {
            return 0;
        }
        int needed = machineEnergy.getMaxEnergyStored() - machineEnergy.getEnergyStored();
        if (needed <= 0) {
            return 0;
        }
        IEnergyStorage itemEnergy = batteryStack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (itemEnergy == null || !itemEnergy.canExtract() || itemEnergy.getEnergyStored() <= 0) {
            return 0;
        }
        int limit = Math.min(maxPerTick, needed);
        int simExtracted = itemEnergy.extractEnergy(limit, true);
        if (simExtracted <= 0) {
            return 0;
        }
        int accepted = machineEnergy.receiveEnergy(simExtracted, false);
        if (accepted > 0) {
            itemEnergy.extractEnergy(accepted, false);
        }
        return accepted;
    }

    /**
     * 绑定到具体 ItemStack 的标准 NeoForge IEnergyStorage 适配器。
     */
    public static final class StackEnergyStorage implements IEnergyStorage {

        private final ItemStack stack;
        private final int capacity;
        private final int maxTransfer;

        public StackEnergyStorage(ItemStack stack, int capacity, int maxTransfer) {
            this.stack = stack;
            this.capacity = capacity;
            this.maxTransfer = maxTransfer;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            if (!canReceive() || toReceive <= 0) {
                return 0;
            }
            int stored = getEnergy(this.stack);
            int received = Math.min(this.capacity - stored, Math.min(this.maxTransfer, toReceive));
            if (received > 0 && !simulate) {
                setEnergy(this.stack, stored + received, this.capacity);
            }
            return received;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            if (!canExtract() || toExtract <= 0) {
                return 0;
            }
            int stored = getEnergy(this.stack);
            int extracted = Math.min(stored, Math.min(this.maxTransfer, toExtract));
            if (extracted > 0 && !simulate) {
                setEnergy(this.stack, stored - extracted, this.capacity);
            }
            return extracted;
        }

        @Override
        public int getEnergyStored() {
            return getEnergy(this.stack);
        }

        @Override
        public int getMaxEnergyStored() {
            return this.capacity;
        }

        @Override
        public boolean canExtract() {
            return this.maxTransfer > 0;
        }

        @Override
        public boolean canReceive() {
            return this.maxTransfer > 0;
        }
    }
}
