package df.io;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/**
 * 蓄电池 6 个相对方位（面对正面视角的 上/下/前/后/左/右）的能源端口配置：
 * - 12-bit 紧凑打包（6 × 2-bit），直接通过 ContainerData 零自定义包同步；
 * - 默认配置：顶面、背面、左侧、右侧为输入（充电），正面与底面为输出（放电）。
 */
public final class BatterySideConfig {

    public enum RelativeSide {
        TOP(0, "top"),
        BOTTOM(1, "bottom"),
        FRONT(2, "front"),
        BACK(3, "back"),
        LEFT(4, "left"),
        RIGHT(5, "right");

        public static final int COUNT = 6;
        private final int index;
        private final String id;

        RelativeSide(int index, String id) {
            this.index = index;
            this.id = id;
        }

        public int index() {
            return this.index;
        }

        public String translationKey() {
            return "gui.realindustry.battery_port.side." + this.id;
        }

        public String shortTranslationKey() {
            return "gui.realindustry.battery_port.side_short." + this.id;
        }

        public static RelativeSide byIndex(int idx) {
            RelativeSide[] vals = values();
            return (idx >= 0 && idx < vals.length) ? vals[idx] : FRONT;
        }

        /**
         * 将蓄电池自身世界朝向（正面）与某世界方向映射为相对方位。
         * 注：站在蓄电池正面正对它看时，玩家的左手边即 facing.getClockWise()，右手边即 facing.getCounterClockWise()。
         */
        public static RelativeSide fromWorld(Direction blockFront, Direction worldSide) {
            if (worldSide == Direction.UP) return TOP;
            if (worldSide == Direction.DOWN) return BOTTOM;
            if (worldSide == blockFront) return FRONT;
            if (worldSide == blockFront.getOpposite()) return BACK;
            if (worldSide == blockFront.getClockWise()) return LEFT;
            return RIGHT;
        }

        public Direction toWorld(Direction blockFront) {
            return switch (this) {
                case TOP -> Direction.UP;
                case BOTTOM -> Direction.DOWN;
                case FRONT -> blockFront;
                case BACK -> blockFront.getOpposite();
                case LEFT -> blockFront.getClockWise();
                case RIGHT -> blockFront.getCounterClockWise();
            };
        }
    }

    public static final int BTN_CYCLE_NEXT_BASE = 0;   // 0..5：左键正序循环
    public static final int BTN_CYCLE_PREV_BASE = 10;  // 10..15：右键逆序循环
    public static final int BTN_SET_NONE_BASE = 20;    // 20..25：Shift+左键一键禁用
    public static final int BTN_RESET_DEFAULT = 31;

    private final BatterySideMode[] modes = new BatterySideMode[RelativeSide.COUNT];

    public BatterySideConfig() {
        resetDefaults();
    }

    public void resetDefaults() {
        this.modes[RelativeSide.TOP.index()] = BatterySideMode.INPUT;
        this.modes[RelativeSide.BACK.index()] = BatterySideMode.INPUT;
        this.modes[RelativeSide.LEFT.index()] = BatterySideMode.INPUT;
        this.modes[RelativeSide.RIGHT.index()] = BatterySideMode.INPUT;
        this.modes[RelativeSide.FRONT.index()] = BatterySideMode.OUTPUT;
        this.modes[RelativeSide.BOTTOM.index()] = BatterySideMode.OUTPUT;
    }

    public BatterySideMode getMode(RelativeSide side) {
        return this.modes[side.index()];
    }

    public BatterySideMode getWorldMode(Direction blockFront, Direction worldSide) {
        return getMode(RelativeSide.fromWorld(blockFront, worldSide));
    }

    public void setMode(RelativeSide side, BatterySideMode mode) {
        this.modes[side.index()] = mode;
    }

    public int pack() {
        int packed = 0;
        for (RelativeSide side : RelativeSide.values()) {
            packed |= (this.modes[side.index()].code() & 3) << (side.index() * 2);
        }
        return packed;
    }

    public void unpack(int packed) {
        for (RelativeSide side : RelativeSide.values()) {
            this.modes[side.index()] = BatterySideMode.byCode((packed >> (side.index() * 2)) & 3);
        }
    }

    public static BatterySideMode unpackMode(int packed, RelativeSide side) {
        return BatterySideMode.byCode((packed >> (side.index() * 2)) & 3);
    }

    public boolean applyMenuButton(int buttonId) {
        if (buttonId >= BTN_CYCLE_NEXT_BASE && buttonId < BTN_CYCLE_NEXT_BASE + RelativeSide.COUNT) {
            RelativeSide side = RelativeSide.byIndex(buttonId - BTN_CYCLE_NEXT_BASE);
            this.modes[side.index()] = this.modes[side.index()].next();
            return true;
        }
        if (buttonId >= BTN_CYCLE_PREV_BASE && buttonId < BTN_CYCLE_PREV_BASE + RelativeSide.COUNT) {
            RelativeSide side = RelativeSide.byIndex(buttonId - BTN_CYCLE_PREV_BASE);
            this.modes[side.index()] = this.modes[side.index()].previous();
            return true;
        }
        if (buttonId >= BTN_SET_NONE_BASE && buttonId < BTN_SET_NONE_BASE + RelativeSide.COUNT) {
            RelativeSide side = RelativeSide.byIndex(buttonId - BTN_SET_NONE_BASE);
            this.modes[side.index()] = BatterySideMode.NONE;
            return true;
        }
        if (buttonId == BTN_RESET_DEFAULT) {
            resetDefaults();
            return true;
        }
        return false;
    }

    public void save(CompoundTag tag) {
        tag.putInt("BatterySideCfg", pack());
    }

    public void load(CompoundTag tag) {
        if (tag.contains("BatterySideCfg")) {
            unpack(tag.getInt("BatterySideCfg"));
        } else {
            resetDefaults();
        }
    }
}
