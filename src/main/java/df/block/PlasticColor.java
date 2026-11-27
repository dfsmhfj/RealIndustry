package df.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.MapColor;

/**
 * 64 色绝对纯平涂塑料块颜色配置表（16 种原版染料色系 × 4 档明暗度）。
 */
public enum PlasticColor implements StringRepresentable {
    // 1. 白色系
    PURE_WHITE("pure_white", DyeColor.WHITE, Shade.LIGHT, 0xFFFFFF, MapColor.SNOW),
    WHITE("white", DyeColor.WHITE, Shade.STANDARD, 0xEEF0F3, MapColor.SNOW),
    OFF_WHITE("off_white", DyeColor.WHITE, Shade.DARK, 0xDCE0E6, MapColor.QUARTZ),
    INDUSTRIAL_WHITE("industrial_white", DyeColor.WHITE, Shade.INDUSTRIAL, 0xC8CDD6, MapColor.COLOR_LIGHT_GRAY),

    // 2. 淡灰色系
    PALE_GRAY("pale_gray", DyeColor.LIGHT_GRAY, Shade.LIGHT, 0xB3B9C4, MapColor.COLOR_LIGHT_GRAY),
    LIGHT_GRAY("light_gray", DyeColor.LIGHT_GRAY, Shade.STANDARD, 0x9FA6B2, MapColor.COLOR_LIGHT_GRAY),
    MEDIUM_GRAY("medium_gray", DyeColor.LIGHT_GRAY, Shade.DARK, 0x8B929E, MapColor.STONE),
    INDUSTRIAL_LIGHT_GRAY("industrial_light_gray", DyeColor.LIGHT_GRAY, Shade.INDUSTRIAL, 0x777E8A, MapColor.COLOR_GRAY),

    // 3. 灰色系
    SILVER_GRAY("silver_gray", DyeColor.GRAY, Shade.LIGHT, 0x656B75, MapColor.STONE),
    GRAY("gray", DyeColor.GRAY, Shade.STANDARD, 0x555B64, MapColor.COLOR_GRAY),
    DARK_GRAY("dark_gray", DyeColor.GRAY, Shade.DARK, 0x464B53, MapColor.DEEPSLATE),
    INDUSTRIAL_GRAY("industrial_gray", DyeColor.GRAY, Shade.INDUSTRIAL, 0x383C42, MapColor.DEEPSLATE),

    // 4. 黑色系
    GRAPHITE_BLACK("graphite_black", DyeColor.BLACK, Shade.LIGHT, 0x2A2D32, MapColor.DEEPSLATE),
    BLACK("black", DyeColor.BLACK, Shade.STANDARD, 0x1D1F23, MapColor.COLOR_BLACK),
    DEEP_BLACK("deep_black", DyeColor.BLACK, Shade.DARK, 0x111215, MapColor.COLOR_BLACK),
    INDUSTRIAL_BLACK("industrial_black", DyeColor.BLACK, Shade.INDUSTRIAL, 0x060708, MapColor.COLOR_BLACK),

    // 5. 棕色系
    LIGHT_BROWN("light_brown", DyeColor.BROWN, Shade.LIGHT, 0xB8865C, MapColor.DIRT),
    BROWN("brown", DyeColor.BROWN, Shade.STANDARD, 0x855432, MapColor.COLOR_BROWN),
    DARK_BROWN("dark_brown", DyeColor.BROWN, Shade.DARK, 0x59351E, MapColor.TERRACOTTA_BROWN),
    INDUSTRIAL_BROWN("industrial_brown", DyeColor.BROWN, Shade.INDUSTRIAL, 0x362013, MapColor.TERRACOTTA_BROWN),

    // 6. 红色系
    LIGHT_RED("light_red", DyeColor.RED, Shade.LIGHT, 0xF27474, MapColor.TERRACOTTA_PINK),
    RED("red", DyeColor.RED, Shade.STANDARD, 0xD93232, MapColor.COLOR_RED),
    DARK_RED("dark_red", DyeColor.RED, Shade.DARK, 0x961B1B, MapColor.CRIMSON_NYLIUM),
    INDUSTRIAL_RED("industrial_red", DyeColor.RED, Shade.INDUSTRIAL, 0x521215, MapColor.NETHER),

    // 7. 橙色系
    LIGHT_ORANGE("light_orange", DyeColor.ORANGE, Shade.LIGHT, 0xFFB366, MapColor.TERRACOTTA_ORANGE),
    ORANGE("orange", DyeColor.ORANGE, Shade.STANDARD, 0xF27A1A, MapColor.COLOR_ORANGE),
    DARK_ORANGE("dark_orange", DyeColor.ORANGE, Shade.DARK, 0xB54E0C, MapColor.TERRACOTTA_ORANGE),
    INDUSTRIAL_ORANGE("industrial_orange", DyeColor.ORANGE, Shade.INDUSTRIAL, 0x692D0B, MapColor.TERRACOTTA_BROWN),

    // 8. 黄色系
    LIGHT_YELLOW("light_yellow", DyeColor.YELLOW, Shade.LIGHT, 0xFFF08A, MapColor.SAND),
    YELLOW("yellow", DyeColor.YELLOW, Shade.STANDARD, 0xF7D228, MapColor.COLOR_YELLOW),
    DARK_YELLOW("dark_yellow", DyeColor.YELLOW, Shade.DARK, 0xC49B12, MapColor.GOLD),
    INDUSTRIAL_YELLOW("industrial_yellow", DyeColor.YELLOW, Shade.INDUSTRIAL, 0x6E5610, MapColor.RAW_IRON),

    // 9. 黄绿色系
    LIGHT_LIME("light_lime", DyeColor.LIME, Shade.LIGHT, 0xC5F573, MapColor.COLOR_LIGHT_GREEN),
    LIME("lime", DyeColor.LIME, Shade.STANDARD, 0x82D924, MapColor.COLOR_LIGHT_GREEN),
    DARK_LIME("dark_lime", DyeColor.LIME, Shade.DARK, 0x539C14, MapColor.GRASS),
    INDUSTRIAL_LIME("industrial_lime", DyeColor.LIME, Shade.INDUSTRIAL, 0x2F5910, MapColor.TERRACOTTA_LIGHT_GREEN),

    // 10. 绿色系
    LIGHT_GREEN("light_green", DyeColor.GREEN, Shade.LIGHT, 0x6CD47A, MapColor.EMERALD),
    GREEN("green", DyeColor.GREEN, Shade.STANDARD, 0x2FA346, MapColor.COLOR_GREEN),
    DARK_GREEN("dark_green", DyeColor.GREEN, Shade.DARK, 0x1A692C, MapColor.TERRACOTTA_GREEN),
    INDUSTRIAL_GREEN("industrial_green", DyeColor.GREEN, Shade.INDUSTRIAL, 0x0F3D1C, MapColor.TERRACOTTA_GREEN),

    // 11. 青色系
    LIGHT_CYAN("light_cyan", DyeColor.CYAN, Shade.LIGHT, 0x6CE3E0, MapColor.DIAMOND),
    CYAN("cyan", DyeColor.CYAN, Shade.STANDARD, 0x16A6A8, MapColor.COLOR_CYAN),
    DARK_CYAN("dark_cyan", DyeColor.CYAN, Shade.DARK, 0x0D6B70, MapColor.WARPED_NYLIUM),
    INDUSTRIAL_CYAN("industrial_cyan", DyeColor.CYAN, Shade.INDUSTRIAL, 0x0B3D42, MapColor.TERRACOTTA_CYAN),

    // 12. 淡蓝色系
    PALE_BLUE("pale_blue", DyeColor.LIGHT_BLUE, Shade.LIGHT, 0x9EE2FF, MapColor.ICE),
    LIGHT_BLUE("light_blue", DyeColor.LIGHT_BLUE, Shade.STANDARD, 0x4BB4F5, MapColor.COLOR_LIGHT_BLUE),
    SKY_BLUE("sky_blue", DyeColor.LIGHT_BLUE, Shade.DARK, 0x257DC2, MapColor.TERRACOTTA_LIGHT_BLUE),
    INDUSTRIAL_LIGHT_BLUE("industrial_light_blue", DyeColor.LIGHT_BLUE, Shade.INDUSTRIAL, 0x1A4B75, MapColor.TERRACOTTA_BLUE),

    // 13. 蓝色系
    BRIGHT_BLUE("bright_blue", DyeColor.BLUE, Shade.LIGHT, 0x6D93FA, MapColor.COLOR_LIGHT_BLUE),
    BLUE("blue", DyeColor.BLUE, Shade.STANDARD, 0x2E58D9, MapColor.COLOR_BLUE),
    DARK_BLUE("dark_blue", DyeColor.BLUE, Shade.DARK, 0x1B3594, MapColor.LAPIS),
    INDUSTRIAL_BLUE("industrial_blue", DyeColor.BLUE, Shade.INDUSTRIAL, 0x101E52, MapColor.TERRACOTTA_BLUE),

    // 14. 紫色系
    LIGHT_PURPLE("light_purple", DyeColor.PURPLE, Shade.LIGHT, 0xBA85F7, MapColor.TERRACOTTA_PURPLE),
    PURPLE("purple", DyeColor.PURPLE, Shade.STANDARD, 0x833DD9, MapColor.COLOR_PURPLE),
    DARK_PURPLE("dark_purple", DyeColor.PURPLE, Shade.DARK, 0x522194, MapColor.TERRACOTTA_PURPLE),
    INDUSTRIAL_PURPLE("industrial_purple", DyeColor.PURPLE, Shade.INDUSTRIAL, 0x2D1352, MapColor.COLOR_BLACK),

    // 15. 品红色系
    LIGHT_MAGENTA("light_magenta", DyeColor.MAGENTA, Shade.LIGHT, 0xF28AE6, MapColor.TERRACOTTA_MAGENTA),
    MAGENTA("magenta", DyeColor.MAGENTA, Shade.STANDARD, 0xD13EC2, MapColor.COLOR_MAGENTA),
    DARK_MAGENTA("dark_magenta", DyeColor.MAGENTA, Shade.DARK, 0x8F1F82, MapColor.CRIMSON_STEM),
    INDUSTRIAL_MAGENTA("industrial_magenta", DyeColor.MAGENTA, Shade.INDUSTRIAL, 0x4F1248, MapColor.TERRACOTTA_MAGENTA),

    // 16. 粉红色系
    LIGHT_PINK("light_pink", DyeColor.PINK, Shade.LIGHT, 0xFFC2D6, MapColor.TERRACOTTA_PINK),
    PINK("pink", DyeColor.PINK, Shade.STANDARD, 0xF57AA8, MapColor.COLOR_PINK),
    DARK_PINK("dark_pink", DyeColor.PINK, Shade.DARK, 0xBD4272, MapColor.TERRACOTTA_PINK),
    INDUSTRIAL_PINK("industrial_pink", DyeColor.PINK, Shade.INDUSTRIAL, 0x6B213E, MapColor.TERRACOTTA_RED);

    public enum Shade {
        LIGHT,
        STANDARD,
        DARK,
        INDUSTRIAL
    }

    private final String id;
    private final DyeColor baseDye;
    private final Shade shade;
    private final int rgb;
    private final MapColor mapColor;

    PlasticColor(String id, DyeColor baseDye, Shade shade, int rgb, MapColor mapColor) {
        this.id = id;
        this.baseDye = baseDye;
        this.shade = shade;
        this.rgb = rgb;
        this.mapColor = mapColor;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public DyeColor getBaseDye() {
        return baseDye;
    }

    public Shade getShade() {
        return shade;
    }

    public int getRgb() {
        return rgb;
    }

    public int getArgb() {
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }

    public MapColor getMapColor() {
        return mapColor;
    }
}
