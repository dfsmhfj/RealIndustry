package df.multiblock;

import net.minecraft.util.StringRepresentable;

/**
 * 成型多方块外壳部件的 3D 外观角色枚举。
 * 每个角色对应一套专属的沉浸工业风 3D 模型与贴图（底座钢架、滚筒、齿圈托轮、大飞轮、料斗、水槽、液压柱/缸、辊道、转炉口、窑头燃烧室等）。
 */
public enum MultiblockPartRole implements StringRepresentable {
    SCAFFOLD_BASE("scaffold_base"),
    HEAVY_FRAME("heavy_frame"),
    LIGHT_CASING("light_casing"),
    SHEETMETAL("sheetmetal"),
    DRUM_BARREL("drum_barrel"),
    DRUM_RING("drum_ring"),
    HOPPER_TOP("hopper_top"),
    HOPPER_CORNER("hopper_corner"),
    CRUSHER_JAW("crusher_jaw"),
    FLYWHEEL("flywheel"),
    WATER_BASIN("water_basin"),
    ROLLER_BED("roller_bed"),
    PRESS_PILLAR("press_pillar"),
    PRESS_HEAD("press_head"),
    CONVERTER_MOUTH("converter_mouth"),
    KILN_BURNER("kiln_burner"),
    CONVERTER_SHELL("converter_shell"),
    PRESS_CASING("press_casing"),
    WASHER_CASING("washer_casing");

    private final String serializedName;

    MultiblockPartRole(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public boolean isEmissiveWhenLit() {
        return this == CONVERTER_MOUTH || this == KILN_BURNER || this == DRUM_BARREL;
    }

    public boolean isNonFullCube() {
        return this == SCAFFOLD_BASE
                || this == DRUM_BARREL
                || this == DRUM_RING
                || this == HOPPER_TOP
                || this == HOPPER_CORNER
                || this == CRUSHER_JAW
                || this == WATER_BASIN
                || this == ROLLER_BED
                || this == PRESS_PILLAR
                || this == PRESS_HEAD
                || this == CONVERTER_MOUTH;
    }
}
