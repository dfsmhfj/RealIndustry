package df.io;

import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/**
 * 10M FE 蓄电池六个相对方位的能源端口模式：
 * - NONE：禁用（断开电线连接，不收不放）
 * - INPUT：能源输入（蓝框，仅接收外部电线或电源充入蓄电池）
 * - OUTPUT：能源输出（橙框，主动向相邻电线/用电器推送最高 20,000 FE/t）
 */
public enum BatterySideMode implements StringRepresentable {
    NONE("none", 0, "×", 0xFF3E4551, 0xFF6B7280, ChatFormatting.GRAY),
    INPUT("input", 1, "I", 0xFF1F5D99, 0xFF60A5FA, ChatFormatting.AQUA),
    OUTPUT("output", 2, "O", 0xFFB45309, 0xFFF59E0B, ChatFormatting.GOLD);

    private final String id;
    private final int code;
    private final String shortSymbol;
    private final int fillColor;
    private final int borderColor;
    private final ChatFormatting chatColor;

    BatterySideMode(String id, int code, String shortSymbol, int fillColor, int borderColor, ChatFormatting chatColor) {
        this.id = id;
        this.code = code;
        this.shortSymbol = shortSymbol;
        this.fillColor = fillColor;
        this.borderColor = borderColor;
        this.chatColor = chatColor;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public int code() {
        return this.code;
    }

    public String shortSymbol() {
        return this.shortSymbol;
    }

    public int fillColor() {
        return this.fillColor;
    }

    public int borderColor() {
        return this.borderColor;
    }

    public ChatFormatting chatColor() {
        return this.chatColor;
    }

    public BatterySideMode next() {
        return switch (this) {
            case NONE -> INPUT;
            case INPUT -> OUTPUT;
            case OUTPUT -> NONE;
        };
    }

    public BatterySideMode previous() {
        return switch (this) {
            case NONE -> OUTPUT;
            case INPUT -> NONE;
            case OUTPUT -> INPUT;
        };
    }

    public String translationKey() {
        return "gui.realindustry.battery_port.mode." + this.id;
    }

    public static BatterySideMode byCode(int code) {
        return switch (code) {
            case 1 -> INPUT;
            case 2 -> OUTPUT;
            default -> NONE;
        };
    }
}
