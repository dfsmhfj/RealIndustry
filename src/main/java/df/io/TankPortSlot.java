package df.io;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

/**
 * 卧式工业储罐的 6 个独立物理流体接口槽位（以面对储罐正面时的空间视角定义）：
 * - FRONT_LEFT  (+1, 0, -1) 朝向正面
 * - FRONT_RIGHT (-1, 0, -1) 朝向正面
 * - BACK_LEFT   (+1, 0, +1) 朝向背面
 * - BACK_RIGHT  (-1, 0, +1) 朝向背面
 * - TOP         ( 0, 2,  0) 朝向正上
 * - BOTTOM      ( 0, 0,  0) 朝向正下
 */
public enum TankPortSlot implements StringRepresentable {
    FRONT_LEFT("front_left", 0, 1, 0, -1),
    FRONT_RIGHT("front_right", 1, -1, 0, -1),
    BACK_LEFT("back_left", 2, 1, 0, 1),
    BACK_RIGHT("back_right", 3, -1, 0, 1),
    TOP("top", 4, 0, 2, 0),
    BOTTOM("bottom", 5, 0, 0, 0);

    public static final int COUNT = 6;

    private final String id;
    private final int index;
    private final int rightOffset;
    private final int upOffset;
    private final int backOffset;

    TankPortSlot(String id, int index, int rightOffset, int upOffset, int backOffset) {
        this.id = id;
        this.index = index;
        this.rightOffset = rightOffset;
        this.upOffset = upOffset;
        this.backOffset = backOffset;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public int index() {
        return this.index;
    }

    /** 该接口在 5×3×3 储罐体积内对应的方块坐标（anchor 为底面中央主控格）。 */
    public BlockPos blockPos(BlockPos anchor, Direction facing) {
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        return anchor.relative(right, this.rightOffset).above(this.upOffset).relative(back, this.backOffset);
    }

    /** 该接口对外暴露的朝向（即外部管道/容器接入该接口的面）。 */
    public Direction outwardDirection(Direction facing) {
        return switch (this) {
            case FRONT_LEFT, FRONT_RIGHT -> facing;
            case BACK_LEFT, BACK_RIGHT -> facing.getOpposite();
            case TOP -> Direction.UP;
            case BOTTOM -> Direction.DOWN;
        };
    }

    /** 该接口外部直接相邻的方块坐标（用于自动排液推送目标）。 */
    public BlockPos externalNeighborPos(BlockPos anchor, Direction facing) {
        return blockPos(anchor, facing).relative(outwardDirection(facing));
    }

    public String translationKey() {
        return "gui.realindustry.tank_port.slot." + this.id;
    }

    public String shortTranslationKey() {
        return "gui.realindustry.tank_port.slot." + this.id + ".short";
    }

    /** 若指定方块坐标与访问面恰好匹配储罐 6 接口之一，返回对应槽位，否则返回 null。 */
    @Nullable
    public static TankPortSlot match(BlockPos anchor, Direction facing, BlockPos queryPos, Direction querySide) {
        for (TankPortSlot slot : values()) {
            if (slot.outwardDirection(facing) == querySide && slot.blockPos(anchor, facing).equals(queryPos)) {
                return slot;
            }
        }
        return null;
    }

    public static TankPortSlot byIndex(int index) {
        for (TankPortSlot slot : values()) {
            if (slot.index == index) {
                return slot;
            }
        }
        return FRONT_LEFT;
    }
}
