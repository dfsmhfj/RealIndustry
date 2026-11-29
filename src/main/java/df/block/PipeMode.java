package df.block;

import net.minecraft.util.StringRepresentable;

/** 管道某个侧面的外部流体交互模式；管道之间始终可以传输。 */
public enum PipeMode implements StringRepresentable {
    NONE("none"),
    INPUT("input"),
    OUTPUT("output");

    private final String id;

    PipeMode(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public PipeMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public String translationKey() {
        return "hint.realindustry.pipe_mode." + this.id;
    }

    public static PipeMode byId(int id) {
        PipeMode[] values = values();
        return id >= 0 && id < values.length ? values[id] : NONE;
    }
}
