package df.io;

import net.minecraft.nbt.CompoundTag;

/**
 * 储罐 6 接口配置数据结构：
 * - 使用 13-bit 紧凑打包（6 × 2-bit 接口模式 + 1-bit 自动排液），直接通过 ContainerData 零自定义包同步；
 * - 默认配置：正面左右与顶部为流体输入，背面左右与底部为流体输出，自动排液开启。
 */
public final class TankPortConfig {

    public static final int BTN_CYCLE_NEXT_BASE = 0;   // 0..5：左键正序循环
    public static final int BTN_CYCLE_PREV_BASE = 10;  // 10..15：右键逆序循环
    public static final int BTN_SET_NONE_BASE = 20;    // 20..25：Shift+左键一键禁用
    public static final int BTN_TOGGLE_AUTO_EJECT = 30;
    public static final int BTN_RESET_DEFAULT = 31;

    private final TankPortMode[] modes = new TankPortMode[TankPortSlot.COUNT];
    private boolean autoEject = true;

    public TankPortConfig() {
        resetDefaults();
    }

    public void resetDefaults() {
        this.modes[TankPortSlot.FRONT_LEFT.index()] = TankPortMode.INPUT;
        this.modes[TankPortSlot.FRONT_RIGHT.index()] = TankPortMode.INPUT;
        this.modes[TankPortSlot.BACK_LEFT.index()] = TankPortMode.OUTPUT;
        this.modes[TankPortSlot.BACK_RIGHT.index()] = TankPortMode.OUTPUT;
        this.modes[TankPortSlot.TOP.index()] = TankPortMode.INPUT;
        this.modes[TankPortSlot.BOTTOM.index()] = TankPortMode.OUTPUT;
        this.autoEject = true;
    }

    public TankPortMode getMode(TankPortSlot slot) {
        return this.modes[slot.index()];
    }

    public void setMode(TankPortSlot slot, TankPortMode mode) {
        this.modes[slot.index()] = mode;
    }

    public boolean isAutoEject() {
        return this.autoEject;
    }

    public void setAutoEject(boolean autoEject) {
        this.autoEject = autoEject;
    }

    public int pack() {
        int packed = 0;
        for (TankPortSlot slot : TankPortSlot.values()) {
            packed |= (this.modes[slot.index()].code() & 3) << (slot.index() * 2);
        }
        if (this.autoEject) {
            packed |= (1 << 12);
        }
        return packed;
    }

    public void unpack(int packed) {
        for (TankPortSlot slot : TankPortSlot.values()) {
            int code = (packed >> (slot.index() * 2)) & 3;
            this.modes[slot.index()] = TankPortMode.byCode(code);
        }
        this.autoEject = ((packed >> 12) & 1) != 0;
    }

    public static TankPortMode unpackMode(int packed, TankPortSlot slot) {
        return TankPortMode.byCode((packed >> (slot.index() * 2)) & 3);
    }

    public static boolean unpackAutoEject(int packed) {
        return ((packed >> 12) & 1) != 0;
    }

    public boolean applyMenuButton(int buttonId) {
        if (buttonId >= BTN_CYCLE_NEXT_BASE && buttonId < BTN_CYCLE_NEXT_BASE + TankPortSlot.COUNT) {
            TankPortSlot slot = TankPortSlot.byIndex(buttonId - BTN_CYCLE_NEXT_BASE);
            this.modes[slot.index()] = this.modes[slot.index()].next();
            return true;
        }
        if (buttonId >= BTN_CYCLE_PREV_BASE && buttonId < BTN_CYCLE_PREV_BASE + TankPortSlot.COUNT) {
            TankPortSlot slot = TankPortSlot.byIndex(buttonId - BTN_CYCLE_PREV_BASE);
            this.modes[slot.index()] = this.modes[slot.index()].previous();
            return true;
        }
        if (buttonId >= BTN_SET_NONE_BASE && buttonId < BTN_SET_NONE_BASE + TankPortSlot.COUNT) {
            TankPortSlot slot = TankPortSlot.byIndex(buttonId - BTN_SET_NONE_BASE);
            this.modes[slot.index()] = TankPortMode.NONE;
            return true;
        }
        if (buttonId == BTN_TOGGLE_AUTO_EJECT) {
            this.autoEject = !this.autoEject;
            return true;
        }
        if (buttonId == BTN_RESET_DEFAULT) {
            resetDefaults();
            return true;
        }
        return false;
    }

    public void save(CompoundTag tag) {
        tag.putInt("TankPortCfg", pack());
    }

    public void load(CompoundTag tag) {
        if (tag.contains("TankPortCfg")) {
            unpack(tag.getInt("TankPortCfg"));
        } else {
            resetDefaults();
        }
    }
}
