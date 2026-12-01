package df.block;

import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/**
 * Mekanism 风格工业管道单向接口连接状态：
 * - NORMAL：普通连接（默认，被动传输通道，无彩色套环）
 * - PULL：主动抽取（蓝色套环，主动从相邻容器/机器/管道抽取物料进入管网）
 * - PUSH：主动推入（橙红色套环，主动将管网内物料推入相邻容器/机器/管道）
 * - NONE：断开连接（连接臂完全缩回隐藏，强制切断物理连接与管网传输）
 */
public enum PipeConnection implements StringRepresentable {
    NONE("none", 0, ChatFormatting.DARK_GRAY),
    NORMAL("normal", 1, ChatFormatting.WHITE),
    PULL("pull", 2, ChatFormatting.AQUA),
    PUSH("push", 3, ChatFormatting.GOLD);

    private final String id;
    private final int code;
    private final ChatFormatting chatColor;

    PipeConnection(String id, int code, ChatFormatting chatColor) {
        this.id = id;
        this.code = code;
        this.chatColor = chatColor;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public int code() {
        return this.code;
    }

    public ChatFormatting chatColor() {
        return this.chatColor;
    }

    public boolean isConnected() {
        return this != NONE;
    }

    /**
     * 严格四态循环切换顺序：
     * 普通连接 (Normal) -> 主动抽取 (Pull) -> 主动推入 (Push) -> 断开连接 (None) -> 普通连接 (Normal)
     */
    public PipeConnection next() {
        return switch (this) {
            case NORMAL -> PULL;
            case PULL -> PUSH;
            case PUSH -> NONE;
            case NONE -> NORMAL;
        };
    }

    public String translationKey() {
        return "hint.realindustry.pipe_conn." + this.id;
    }

    public static PipeConnection byCode(int code) {
        return switch (code) {
            case 1 -> NORMAL;
            case 2 -> PULL;
            case 3 -> PUSH;
            default -> NONE;
        };
    }
}
