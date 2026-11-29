package df.io;

import net.minecraft.nbt.CompoundTag;

/**
 * 统一的机器接口配置状态对象：
 * 负责管理 3 个物理接口的模式、自动弹出（Auto-Eject）开关、NBT 持久化、
 * 7-bit ContainerData 紧凑位同步，以及 MEK 侧边面板按钮点击协议。
 */
public final class MachinePortConfig {

    public static final int BTN_CYCLE_NEXT_BASE = 100; // 100 + slot.index()
    public static final int BTN_CYCLE_PREV_BASE = 110; // 110 + slot.index()
    public static final int BTN_CLEAR_BASE = 120;      // 120 + slot.index()
    public static final int BTN_TOGGLE_EJECT = 130;
    public static final int BTN_RESET_DEFAULT = 131;

    private final boolean allowEnergy;
    private final PortMode[] modes = new PortMode[MachinePortSlot.values().length];
    private boolean autoEject;

    public MachinePortConfig(boolean allowEnergy) {
        this.allowEnergy = allowEnergy;
        resetDefaults();
    }

    public boolean allowsEnergy() {
        return this.allowEnergy;
    }

    public void resetDefaults() {
        this.modes[MachinePortSlot.LEFT.index()] = PortMode.ITEM_INPUT;
        this.modes[MachinePortSlot.RIGHT.index()] = PortMode.ITEM_OUTPUT;
        this.modes[MachinePortSlot.BACK.index()] = this.allowEnergy ? PortMode.ENERGY_INPUT : PortMode.NONE;
        this.autoEject = true;
    }

    public PortMode getMode(MachinePortSlot slot) {
        return this.modes[slot.index()];
    }

    public void setMode(MachinePortSlot slot, PortMode mode) {
        if (mode == PortMode.ENERGY_INPUT && !this.allowEnergy) {
            mode = PortMode.NONE;
        }
        this.modes[slot.index()] = mode;
    }

    public boolean isAutoEject() {
        return this.autoEject;
    }

    public void setAutoEject(boolean autoEject) {
        this.autoEject = autoEject;
    }

    /**
     * 打包为 7-bit 非负整数以通过原生 ContainerData（short）实时同步至客户端：
     * bits 0..1 = LEFT, bits 2..3 = BACK, bits 4..5 = RIGHT, bit 6 = autoEject
     */
    public int pack() {
        int v = (this.modes[0].id() & 3)
                | ((this.modes[1].id() & 3) << 2)
                | ((this.modes[2].id() & 3) << 4);
        if (this.autoEject) {
            v |= (1 << 6);
        }
        return v;
    }

    public void unpack(int packed) {
        this.modes[0] = PortMode.byId(packed & 3, this.allowEnergy);
        this.modes[1] = PortMode.byId((packed >> 2) & 3, this.allowEnergy);
        this.modes[2] = PortMode.byId((packed >> 4) & 3, this.allowEnergy);
        this.autoEject = ((packed >> 6) & 1) != 0;
    }

    public static PortMode unpackMode(int packed, MachinePortSlot slot, boolean allowEnergy) {
        int shift = slot.index() * 2;
        return PortMode.byId((packed >> shift) & 3, allowEnergy);
    }

    public static boolean unpackAutoEject(int packed) {
        return ((packed >> 6) & 1) != 0;
    }

    /**
     * 处理来自 AbstractContainerMenu.clickMenuButton 的配置指令。
     * @return 若发生配置变更返回 true，调用方应同步世界方块状态并刷新相邻 Capability。
     */
    public boolean handleButtonClick(int buttonId) {
        if (buttonId >= BTN_CYCLE_NEXT_BASE && buttonId < BTN_CYCLE_NEXT_BASE + 3) {
            MachinePortSlot slot = MachinePortSlot.byIndex(buttonId - BTN_CYCLE_NEXT_BASE);
            setMode(slot, getMode(slot).next(this.allowEnergy));
            return true;
        }
        if (buttonId >= BTN_CYCLE_PREV_BASE && buttonId < BTN_CYCLE_PREV_BASE + 3) {
            MachinePortSlot slot = MachinePortSlot.byIndex(buttonId - BTN_CYCLE_PREV_BASE);
            setMode(slot, getMode(slot).prev(this.allowEnergy));
            return true;
        }
        if (buttonId >= BTN_CLEAR_BASE && buttonId < BTN_CLEAR_BASE + 3) {
            MachinePortSlot slot = MachinePortSlot.byIndex(buttonId - BTN_CLEAR_BASE);
            if (getMode(slot) != PortMode.NONE) {
                setMode(slot, PortMode.NONE);
                return true;
            }
            return false;
        }
        if (buttonId == BTN_TOGGLE_EJECT) {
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
        tag.putInt("PortCfg", pack());
    }

    public void load(CompoundTag tag) {
        if (tag.contains("PortCfg")) {
            unpack(tag.getInt("PortCfg"));
        } else {
            resetDefaults();
        }
    }
}
