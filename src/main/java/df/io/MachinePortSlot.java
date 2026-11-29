package df.io;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/**
 * 每台多方块机器的 3 个标准可配置接口方位（以玩家正对机器正面控制面板的视角定义）：
 * - LEFT：左侧接口（machineFacing 顺时针 90°）
 * - BACK：背面接口（machineFacing 反方向）
 * - RIGHT：右侧接口（machineFacing 逆时针 90°）
 */
public enum MachinePortSlot implements StringRepresentable {
    LEFT("left", 0, "L"),
    BACK("back", 1, "B"),
    RIGHT("right", 2, "R");

    private final String serializedName;
    private final int index;
    private final String shortLabel;

    MachinePortSlot(String serializedName, int index, String shortLabel) {
        this.serializedName = serializedName;
        this.index = index;
        this.shortLabel = shortLabel;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public int index() {
        return this.index;
    }

    public String shortLabel() {
        return this.shortLabel;
    }

    public String translationKey() {
        return "gui.realindustry.port_slot." + this.serializedName;
    }

    /** 计算该接口在世界空间中的外露法线朝向。 */
    public Direction outwardDirection(Direction machineFacing) {
        return switch (this) {
            case LEFT -> machineFacing.getClockWise();
            case BACK -> machineFacing.getOpposite();
            case RIGHT -> machineFacing.getCounterClockWise();
        };
    }

    public static MachinePortSlot byIndex(int idx) {
        return switch (idx) {
            case 0 -> LEFT;
            case 1 -> BACK;
            default -> RIGHT;
        };
    }

    public static MachinePortSlot byName(String name) {
        for (MachinePortSlot slot : values()) {
            if (slot.serializedName.equals(name)) {
                return slot;
            }
        }
        return LEFT;
    }
}
