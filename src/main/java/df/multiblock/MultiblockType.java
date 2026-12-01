package df.multiblock;

import df.RealIndustry;
import df.io.MachinePortSlot;
import df.registry.ModBlocks;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * 第一阶段 5 台真实比例沉浸多方块工业机器的“单一真相源”定义：
 * 统一驱动结构校验、4 向旋转组装、定制 3D 外观映射、无损解体还原、以及《真实工业工程指南》交互蓝图。
 *
 * 字符图例：
 *  '.' = 任意方块（不参与结构与替换）
 *  ' ' = 必须为空气（内部反应腔 / 冲压空腔）
 *  'S' = 工业钢架 (steel_scaffolding)
 *  'M' = 工业钢板壳 (steel_sheetmetal)
 *  'L' = 轻型工程块 (light_engineering_block)
 *  'H' = 重型工程块 (heavy_engineering_block)
 *  'F' = 耐火砖块 (firebrick_block)
 */
public enum MultiblockType {

    JAW_CRUSHER(
            "jaw_crusher",
            3, 3, 3,
            1, 0, 0,
            4, false, false,
            () -> ModBlocks.JAW_CRUSHER_CONTROLLER.get(),
            new String[][]{
                    // y = 0 (rz = 0..2, 左侧 rx=0 到右侧 rx=2)
                    {"SLS", "LLL", "SLS"},
                    // y = 1
                    {"MMM", "L L", "MMM"},
                    // y = 2（外圈 8 格向中心倾斜的大料盘，正中为轻型零件块成型的 3D 颚板方块）
                    {"MMM", "MLM", "MMM"}
            }
    ),

    ORE_WASHER(
            "ore_washer",
            4, 3, 3,
            1, 0, 0,
            4, true, false,
            () -> ModBlocks.ORE_WASHER_CONTROLLER.get(),
            new String[][]{
                    // y = 0
                    {"SLLS", "SSSS", "SLLS"},
                    // y = 1
                    {"LMMM", "LMMM", "LMMM"},
                    // y = 2
                    {".MM.", ".MM.", ".MM."}
            }
    ),

    ARC_FURNACE(
            "arc_furnace",
            3, 4, 3,
            1, 0, 0,
            8, false, false,
            () -> ModBlocks.ARC_FURNACE_CONTROLLER.get(),
            new String[][]{
                    // y = 0：重型倾动底座与四角钢架
                    {"SHS", "HSH", "SHS"},
                    // y = 1：耐火水冷炉门与左右接口（中空电弧熔池）
                    {"MFM", "H H", "MFM"},
                    // y = 2：水冷钢炉体上壳（中空高温熔膛）
                    {"MMM", "M M", "MMM"},
                    // y = 3：双侧电极升降龙门架 + 居中三根石墨电极炉盖
                    {"...", "MHM", "..."}
            }
    ),

    ROLLING_MILL(
            "rolling_mill",
            5, 3, 3,
            2, 0, 0,
            5, false, false,
            () -> ModBlocks.ROLLING_MILL_CONTROLLER.get(),
            new String[][]{
                    // y = 0
                    {"SSHSS", "SLHLS", "SSHSS"},
                    // y = 1
                    {"..H..", "LLMLL", "..H.."},
                    // y = 2
                    {"..H..", "..H..", "..H.."}
            }
    ),

    HYDRAULIC_PRESS(
            "hydraulic_press",
            3, 4, 3,
            1, 0, 0,
            6, false, true,
            () -> ModBlocks.HYDRAULIC_PRESS_CONTROLLER.get(),
            new String[][]{
                    // y = 0
                    {"SHS", "HHH", "SHS"},
                    // y = 1
                    {"...", "H H", "..."},
                    // y = 2
                    {"...", "HHH", "..."},
                    // y = 3
                    {".M.", "HMH", ".M."}
            }
    );

    private final String id;
    private final int width;
    private final int height;
    private final int depth;
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final int fePerTick;
    private final boolean usesWater;
    private final boolean usesMold;
    private final Supplier<Block> controllerSupplier;
    private final String[][] layers;

    MultiblockType(
            String id,
            int width, int height, int depth,
            int anchorX, int anchorY, int anchorZ,
            int fePerTick, boolean usesWater, boolean usesMold,
            Supplier<Block> controllerSupplier,
            String[][] layers
    ) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.fePerTick = fePerTick;
        this.usesWater = usesWater;
        this.usesMold = usesMold;
        this.controllerSupplier = controllerSupplier;
        this.layers = layers;
    }

    public String id() {
        return id;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int depth() {
        return depth;
    }

    public int anchorX() {
        return anchorX;
    }

    public int anchorY() {
        return anchorY;
    }

    public int anchorZ() {
        return anchorZ;
    }

    public int fePerTick() {
        return fePerTick;
    }

    public boolean usesEnergy() {
        return fePerTick > 0;
    }

    public boolean usesWater() {
        return usesWater;
    }

    public boolean usesMold() {
        return usesMold;
    }

    public Block controllerBlock() {
        return controllerSupplier.get();
    }

    public String translationKey() {
        return "container.realindustry." + id;
    }

    public char charAt(int rx, int ry, int rz) {
        return layers[ry][rz].charAt(rx);
    }

    public boolean isAnchor(int rx, int ry, int rz) {
        return rx == anchorX && ry == anchorY && rz == anchorZ;
    }

    public static Block blockForSymbol(char c) {
        return switch (c) {
            case 'S' -> ModBlocks.STEEL_SCAFFOLDING.get();
            case 'M' -> ModBlocks.STEEL_SHEETMETAL.get();
            case 'L' -> ModBlocks.LIGHT_ENGINEERING_BLOCK.get();
            case 'H' -> ModBlocks.HEAVY_ENGINEERING_BLOCK.get();
            case 'F' -> RealIndustry.FIREBRICK_BLOCK.get();
            case ' ' -> Blocks.AIR;
            default -> null;
        };
    }

    public Block anchorRequiredBlock() {
        return blockForSymbol(charAt(anchorX, anchorY, anchorZ));
    }

    /**
     * 计算某台机器完整建造所需的各建筑方块精确统计数量（供工程指南展示）。
     */
    public Map<Block, Integer> materialCounts() {
        Map<Block, Integer> counts = new LinkedHashMap<>();
        for (int ry = 0; ry < height; ry++) {
            for (int rz = 0; rz < depth; rz++) {
                for (int rx = 0; rx < width; rx++) {
                    char c = charAt(rx, ry, rz);
                    if (c == '.' || c == ' ') continue;
                    Block b = blockForSymbol(c);
                    if (b != null) {
                        counts.merge(b, 1, Integer::sum);
                    }
                }
            }
        }
        return counts;
    }

    /**
     * 为每台多方块机器的每一格坐标分配专属 3D 外观角色，形成高辨识度沉浸工业轮廓。
     */
    public MultiblockPartRole roleAt(int rx, int ry, int rz) {
        char c = charAt(rx, ry, rz);
        return switch (this) {
            case JAW_CRUSHER -> {
                if (ry == 2) {
                    if (rx == 1 && rz == 1) yield MultiblockPartRole.CRUSHER_JAW;
                    if (rx != 1 && rz != 1) yield MultiblockPartRole.HOPPER_CORNER;
                    yield MultiblockPartRole.HOPPER_TOP;
                }
                if (ry == 1 && rz == 1 && (rx == 0 || rx == 2)) yield MultiblockPartRole.FLYWHEEL;
                if (c == 'M' || c == 'L') yield MultiblockPartRole.SHEETMETAL;
                yield defaultRoleForChar(c);
            }
            case ORE_WASHER -> {
                if (ry == 2) yield MultiblockPartRole.WATER_BASIN;
                if (c == 'M' || c == 'L') yield MultiblockPartRole.WASHER_CASING;
                yield defaultRoleForChar(c);
            }
            case ARC_FURNACE -> {
                if (ry == 3) {
                    yield (rx == 1) ? MultiblockPartRole.ARC_FURNACE_ELECTRODE : MultiblockPartRole.ARC_FURNACE_GANTRY;
                }
                if (ry == 1 && c == 'F') yield MultiblockPartRole.ARC_FURNACE_DOOR;
                if (c == 'M' || c == 'H') yield MultiblockPartRole.ARC_FURNACE_SHELL;
                yield defaultRoleForChar(c);
            }
            case ROLLING_MILL -> {
                if (ry == 1 && rz == 1 && (rx == 0 || rx == 1 || rx == 3 || rx == 4)) yield MultiblockPartRole.ROLLER_BED;
                if (ry == 1 && rx == 2 && rz == 1) yield MultiblockPartRole.DRUM_RING;
                if (c == 'H' || c == 'L' || c == 'M') yield MultiblockPartRole.HEAVY_FRAME;
                yield defaultRoleForChar(c);
            }
            case HYDRAULIC_PRESS -> {
                if ((ry == 1 || ry == 2) && rz == 1 && (rx == 0 || rx == 2)) yield MultiblockPartRole.PRESS_PILLAR;
                if (ry == 2 && rx == 1 && rz == 1) yield MultiblockPartRole.PRESS_HEAD;
                if (c == 'H' || c == 'M') yield MultiblockPartRole.PRESS_CASING;
                yield defaultRoleForChar(c);
            }
        };
    }

    /**
     * 计算指定局部坐标处部件的实际水平朝向：
     * 粉碎机顶层 8 格斜坡料盘全部朝向中心颚板倾斜（直边与转角按顺时针 0°/90°/180°/270° 自动旋转），其余部件保持与整机一致。
     */
    public Direction partFacingAt(Direction machineFacing, int rx, int ry, int rz) {
        if (this == JAW_CRUSHER && ry == 2) {
            int cwSteps = 0;
            if (rx == 1 && rz == 0) cwSteps = 0;       // 北边（前边）向中心倾斜
            else if (rx == 2 && rz == 1) cwSteps = 1;  // 东边（右边）向中心倾斜
            else if (rx == 1 && rz == 2) cwSteps = 2;  // 南边（后边）向中心倾斜
            else if (rx == 0 && rz == 1) cwSteps = 3;  // 西边（左边）向中心倾斜
            else if (rx == 0 && rz == 0) cwSteps = 0;  // 西北角（左前角）向中心倾斜
            else if (rx == 2 && rz == 0) cwSteps = 1;  // 东北角（右前角）向中心倾斜
            else if (rx == 2 && rz == 2) cwSteps = 2;  // 东南角（右后角）向中心倾斜
            else if (rx == 0 && rz == 2) cwSteps = 3;  // 西南角（左后角）向中心倾斜
            Direction dir = machineFacing;
            for (int i = 0; i < cwSteps; i++) {
                dir = dir.getClockWise();
            }
            return dir;
        }
        if (this == ARC_FURNACE && ry == 3 && rx == 2) {
            return machineFacing.getOpposite();
        }
        return machineFacing;
    }

    private static MultiblockPartRole defaultRoleForChar(char c) {
        return switch (c) {
            case 'S' -> MultiblockPartRole.SCAFFOLD_BASE;
            case 'H' -> MultiblockPartRole.HEAVY_FRAME;
            case 'L' -> MultiblockPartRole.LIGHT_CASING;
            case 'F' -> MultiblockPartRole.KILN_BURNER;
            default -> MultiblockPartRole.SHEETMETAL;
        };
    }

    /**
     * 返回每台电动机器 3 个可配置接口槽位（左 / 后 / 右）的局部坐标 {rx, ry, rz}：
     * - 粉碎机：左 (2,1,1)、右 (0,1,1) 为两侧中层正中，后 (1,0,2) 为背面底层两钢架之间；
     * - 洗矿机：左 (3,1,1)、右 (0,1,1) 为两侧中层正中，后 (1,0,2) 为背面底层主控正后方；
     * - 电弧炉：左 (2,1,1)、右 (0,1,1) 为两侧中层正中，后 (1,0,2) 为背面底层正中（避开中层炉门）；
     * - 工业轧钢机：左 (4,0,1)、右 (0,0,1) 为传送带两端正下方底座，后 (2,0,2) 为主控正后方底座；
     * - 冲压机：左 (2,0,1)、右 (0,0,1)、后 (1,0,2) 为底层重型基座三侧正中（保持立柱空腔完整）。
     */
    public int[] portLocalCoords(MachinePortSlot slot) {
        return switch (this) {
            case JAW_CRUSHER -> switch (slot) {
                case LEFT -> new int[]{2, 1, 1};
                case BACK -> new int[]{1, 0, 2};
                case RIGHT -> new int[]{0, 1, 1};
            };
            case ORE_WASHER -> switch (slot) {
                case LEFT -> new int[]{3, 1, 1};
                case BACK -> new int[]{1, 0, 2};
                case RIGHT -> new int[]{0, 1, 1};
            };
            case ARC_FURNACE -> switch (slot) {
                case LEFT -> new int[]{2, 1, 1};
                case BACK -> new int[]{1, 0, 2};
                case RIGHT -> new int[]{0, 1, 1};
            };
            case ROLLING_MILL -> switch (slot) {
                case LEFT -> new int[]{4, 0, 1};
                case BACK -> new int[]{2, 0, 2};
                case RIGHT -> new int[]{0, 0, 1};
            };
            case HYDRAULIC_PRESS -> switch (slot) {
                case LEFT -> new int[]{2, 0, 1};
                case BACK -> new int[]{1, 0, 2};
                case RIGHT -> new int[]{0, 0, 1};
            };
        };
    }

    @Nullable
    public MachinePortSlot portSlotAt(int rx, int ry, int rz) {
        for (MachinePortSlot slot : MachinePortSlot.values()) {
            int[] c = portLocalCoords(slot);
            if (c[0] == rx && c[1] == ry && c[2] == rz) {
                return slot;
            }
        }
        return null;
    }

    public BlockPos portWorldPos(BlockPos controllerPos, Direction facing, MachinePortSlot slot) {
        int[] c = portLocalCoords(slot);
        return MultiblockPattern.localToWorld(controllerPos, facing, this, c[0], c[1], c[2]);
    }

    public static MultiblockType byId(String id) {
        for (MultiblockType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return JAW_CRUSHER;
    }
}
