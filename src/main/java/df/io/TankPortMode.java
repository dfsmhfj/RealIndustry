package df.io;

import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/**
 * 卧式工业储罐单个流体接口的运行模式：
 * - NONE：禁用（暗灰盲板法兰，拒绝读写且向管道断开）
 * - INPUT：流体输入（工业蓝法兰，仅允许注入储罐）
 * - OUTPUT：流体输出（琥珀橙法兰，仅允许抽出，开启自动排液时主动向相邻容器/管道送液）
 */
public enum TankPortMode implements StringRepresentable {
    NONE("none", 0, "×", 0xFF3E4551, 0xFF6B7280, ChatFormatting.GRAY),
    INPUT("input", 1, "I", 0xFF1F5D99, 0xFF60A5FA, ChatFormatting.AQUA),
    OUTPUT("output", 2, "O", 0xFFB45309, 0xFFF59E0B, ChatFormatting.GOLD);

    private final String id;
    private final int code;
    private final String shortSymbol;
    private final int fillColor;
    private final int borderColor;
    private final ChatFormatting chatColor;

    TankPortMode(String id, int code, String shortSymbol, int fillColor, int borderColor, ChatFormatting chatColor) {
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

    public TankPortMode next() {
        return switch (this) {
            case NONE -> INPUT;
            case INPUT -> OUTPUT;
            case OUTPUT -> NONE;
        };
    }

    public TankPortMode previous() {
        return switch (this) {
            case NONE -> OUTPUT;
            case INPUT -> NONE;
            case OUTPUT -> INPUT;
        };
    }

    public String translationKey() {
        return "gui.realindustry.tank_port.mode." + this.id;
    }

    public static TankPortMode byCode(int code) {
        return switch (code) {
            case 1 -> INPUT;
            case 2 -> OUTPUT;
            default -> NONE;
        };
    }
}
