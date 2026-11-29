package df.io;

import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/**
 * 多方块机器接口的工作模式：
 * - NONE：禁用（不对外暴露任何物品或能源 Capability）
 * - ITEM_INPUT：物品输入（仅允许写入原料/燃料/辅料，禁止抽出）
 * - ITEM_OUTPUT：物品输出（仅允许抽出产物，并支持自动弹出至紧邻容器）
 * - ENERGY_INPUT：能源输入（仅电动机器可用，高炉与焦炉禁止此模式）
 */
public enum PortMode implements StringRepresentable {
    NONE("none", 0, 0xFF5D6673, 0xFF8B95A5, ChatFormatting.GRAY, "×"),
    ITEM_INPUT("item_input", 1, 0xFF2B6CB0, 0xFF60A5FA, ChatFormatting.AQUA, "I"),
    ITEM_OUTPUT("item_output", 2, 0xFFC26A1B, 0xFFFBBF24, ChatFormatting.GOLD, "O"),
    ENERGY_INPUT("energy_input", 3, 0xFF1F8A65, 0xFF34D399, ChatFormatting.GREEN, "E");

    private final String serializedName;
    private final int id;
    private final int fillColor;
    private final int borderColor;
    private final ChatFormatting chatColor;
    private final String shortSymbol;

    PortMode(String serializedName, int id, int fillColor, int borderColor, ChatFormatting chatColor, String shortSymbol) {
        this.serializedName = serializedName;
        this.id = id;
        this.fillColor = fillColor;
        this.borderColor = borderColor;
        this.chatColor = chatColor;
        this.shortSymbol = shortSymbol;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public int id() {
        return this.id;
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

    public String shortSymbol() {
        return this.shortSymbol;
    }

    public String translationKey() {
        return "gui.realindustry.port_mode." + this.serializedName;
    }

    public static PortMode byId(int id, boolean allowEnergy) {
        int masked = id & 3;
        return switch (masked) {
            case 1 -> ITEM_INPUT;
            case 2 -> ITEM_OUTPUT;
            case 3 -> allowEnergy ? ENERGY_INPUT : NONE;
            default -> NONE;
        };
    }

    public PortMode next(boolean allowEnergy) {
        int count = allowEnergy ? 4 : 3;
        int nextId = (this.id + 1) % count;
        return byId(nextId, allowEnergy);
    }

    public PortMode prev(boolean allowEnergy) {
        int count = allowEnergy ? 4 : 3;
        int prevId = (this.id + count - 1) % count;
        return byId(prevId, allowEnergy);
    }
}
