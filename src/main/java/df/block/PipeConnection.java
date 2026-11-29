package df.block;

import net.minecraft.util.StringRepresentable;

/**
 * Mekanism 风格工业流体管道的单向连接模式：
 * - NONE：不连接（删除该方向连接处，平行管道或邻接容器互不相连）
 * - NORMAL：普通连接（标准 6×6 管臂，管道间均衡流转，容器侧被动联通）
 * - PULL：抽取（连接处变大为 10×10 粗壮法兰，主动从相邻容器抽取流体）
 * - PUSH：注入（连接处变小为 4×4 细嘴喷口，主动向相邻容器注入流体）
 */
public enum PipeConnection implements StringRepresentable {
    NONE("none", 0),
    NORMAL("normal", 1),
    PULL("pull", 2),
    PUSH("push", 3);

    private final String id;
    private final int code;

    PipeConnection(String id, int code) {
        this.id = id;
        this.code = code;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public int code() {
        return this.code;
    }

    public boolean isConnected() {
        return this != NONE;
    }

    /**
     * MEK 逻辑：对已连接流体容器的接口右键依次切换：
     * NORMAL -> PULL（抽取，变大）-> PUSH（注入，变小）-> NONE（不连接，删除连接处）-> NORMAL（重连）
     */
    public PipeConnection nextForDevice() {
        return switch (this) {
            case NORMAL -> PULL;
            case PULL -> PUSH;
            case PUSH -> NONE;
            case NONE -> NORMAL;
        };
    }

    /** 对相邻管道连接处右键仅在 NORMAL（连接）与 NONE（断开）间切换。 */
    public PipeConnection nextForPipe() {
        return this == NONE ? NORMAL : NONE;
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
