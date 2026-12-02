package df.client;

import df.BatteryBlockMenu;
import df.io.BatterySideConfig;
import df.io.BatterySideConfig.RelativeSide;
import df.io.BatterySideMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Mekanism 风格 10M FE 蓄电池 6 面能源接口配置抽屉：
 * - 以面对蓄电池正面的经典展开矩阵直观排列 6 个面：[上] / [左][前][右] / [下][后]；
 * - 左键正向切换（禁用 -> 输入 -> 输出）、右键逆向、Shift+左键一键禁用，支持一键恢复默认。
 */
public final class BatterySideConfigPanel {

    private static final int PANEL_W = 104;
    private static final int PANEL_H = 156;
    private static final int PANEL_OFFSET_Y = 5;
    private static final int CELL = 22;

    private static final int COL_BG = 0xFF2B313B;
    private static final int COL_HEADER = 0xFF222730;
    private static final int COL_INSET = 0xFF1A1F27;
    private static final int COL_BORDER_DARK = 0xFF11151B;
    private static final int COL_BORDER_LIGHT = 0xFF4A5362;
    private static final int COL_TEXT_BRIGHT = 0xFFE6ECF5;
    private static final int COL_TEXT_MUTED = 0xFF9AA5B5;

    private boolean expanded = false;

    public boolean isExpanded() {
        return this.expanded;
    }

    public void toggle() {
        this.expanded = !this.expanded;
    }

    public boolean isPointInside(int leftPos, int topPos, double mouseX, double mouseY) {
        if (!this.expanded) {
            return false;
        }
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;
        return hit(mouseX, mouseY, px, py, PANEL_W, PANEL_H);
    }

    private int cellX(int px, RelativeSide side) {
        return switch (side) {
            case LEFT -> px + 14;
            case TOP, FRONT, BOTTOM -> px + 41;
            case RIGHT, BACK -> px + 68;
        };
    }

    private int cellY(int py, RelativeSide side) {
        return switch (side) {
            case TOP -> py + 25;
            case LEFT, FRONT, RIGHT -> py + 52;
            case BOTTOM, BACK -> py + 79;
        };
    }

    public void render(GuiGraphics g, Font font, int leftPos, int topPos,
                       BatteryBlockMenu menu, int mouseX, int mouseY) {
        if (!this.expanded) {
            return;
        }
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;

        // 面板外壳
        g.fill(px, py, px + PANEL_W, py + PANEL_H, COL_BORDER_DARK);
        g.fill(px + 1, py + 1, px + PANEL_W, py + PANEL_H - 1, COL_BG);
        g.fill(px + 1, py + 1, px + PANEL_W, py + 2, COL_BORDER_LIGHT);
        g.fill(px + 1, py + 1, px + 2, py + PANEL_H - 1, COL_BORDER_LIGHT);

        // 顶标题栏（青绿电工标线）
        g.fill(px + 2, py + 2, px + PANEL_W, py + 16, COL_HEADER);
        g.fill(px + 2, py + 16, px + PANEL_W, py + 17, COL_BORDER_DARK);
        g.fill(px + 3, py + 4, px + 5, py + 14, 0xFF34D399);
        g.drawString(font, Component.translatable("gui.realindustry.port_config.title"), px + 8, py + 5, COL_TEXT_BRIGHT, false);

        // 右上关闭按钮
        int closeX = px + PANEL_W - 14;
        int closeY = py + 3;
        boolean closeHover = hit(mouseX, mouseY, closeX, closeY, 12, 11);
        g.fill(closeX, closeY, closeX + 12, closeY + 11, closeHover ? 0xFF8B2E2E : 0xFF343B47);
        g.drawCenteredString(font, "×", closeX + 6, closeY + 2, COL_TEXT_BRIGHT);

        // 中央 6 面展开矩阵暗槽
        g.fill(px + 6, py + 19, px + PANEL_W - 6, py + 112, COL_INSET);
        drawBoxOutline(g, px + 6, py + 19, PANEL_W - 12, 93, COL_BORDER_DARK);

        // 连接暗十字参考线
        g.fill(px + 51, py + 47, px + 53, py + 82, 0xFF28303C);
        g.fill(px + 36, py + 62, px + 68, py + 64, 0xFF28303C);

        // 渲染全部 6 个相对面按钮
        for (RelativeSide side : RelativeSide.values()) {
            int cx = cellX(px, side);
            int cy = cellY(py, side);
            renderSideCell(g, font, cx, cy, side, menu.getSideMode(side), hit(mouseX, mouseY, cx, cy, CELL, CELL));
        }

        // 重置默认按钮
        int rstX = px + 6, rstY = py + 116, rstW = PANEL_W - 12, rstH = 15;
        boolean rstHover = hit(mouseX, mouseY, rstX, rstY, rstW, rstH);
        g.fill(rstX, rstY, rstX + rstW, rstY + rstH, COL_BORDER_DARK);
        g.fill(rstX + 1, rstY + 1, rstX + rstW - 1, rstY + rstH - 1, rstHover ? 0xFF424B5B : 0xFF2E3541);
        g.drawCenteredString(font, Component.translatable("gui.realindustry.port_config.reset_full"),
                rstX + rstW / 2, rstY + 4, COL_TEXT_BRIGHT);

        // 底部模式图例（蓝=进 / 橙=出 / 灰=禁）
        g.fill(px + 6, py + 135, px + PANEL_W - 6, py + 149, COL_INSET);
        drawBoxOutline(g, px + 6, py + 135, PANEL_W - 12, 14, COL_BORDER_DARK);
        int ly = py + 138;
        g.fill(px + 10, ly + 1, px + 15, ly + 6, BatterySideMode.INPUT.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.port_config.legend_in"), px + 17, ly, 0xFF93C5FD, false);
        g.fill(px + 41, ly + 1, px + 46, ly + 6, BatterySideMode.OUTPUT.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.port_config.legend_out"), px + 48, ly, 0xFFFCD34D, false);
        g.fill(px + 72, ly + 1, px + 77, ly + 6, BatterySideMode.NONE.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.tank_port.legend_off"), px + 79, ly, COL_TEXT_MUTED, false);
    }

    private void renderSideCell(GuiGraphics g, Font font, int x, int y,
                                RelativeSide side, BatterySideMode mode, boolean hovered) {
        g.fill(x, y, x + CELL, y + CELL, hovered ? 0xFFFFFFFF : mode.borderColor());
        g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0xFF14181F);
        g.fill(x + 2, y + 2, x + CELL - 2, y + CELL - 2, mode.fillColor());

        Component shortLabel = Component.translatable(side.shortTranslationKey());
        g.drawString(font, shortLabel, x + 3, y + 2, 0xFFEFF6FF, false);
        g.drawString(font, mode.shortSymbol(), x + CELL - 7, y + CELL - 9, 0xFFFFFFFF, true);
    }

    public void renderTooltip(GuiGraphics g, Font font, int leftPos, int topPos,
                              BatteryBlockMenu menu, int mouseX, int mouseY) {
        if (!this.expanded) {
            return;
        }
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;

        for (RelativeSide side : RelativeSide.values()) {
            int cx = cellX(px, side);
            int cy = cellY(py, side);
            if (hit(mouseX, mouseY, cx, cy, CELL, CELL)) {
                BatterySideMode mode = menu.getSideMode(side);
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(side.translationKey()).withStyle(ChatFormatting.WHITE));
                lines.add(Component.translatable("gui.realindustry.port_config.current",
                        Component.translatable(mode.translationKey()).withStyle(mode.chatColor())).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("gui.realindustry.port_config.click_hint").withStyle(ChatFormatting.DARK_GRAY));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
        if (hit(mouseX, mouseY, px + 6, py + 116, PANEL_W - 12, 15)) {
            g.renderTooltip(font, Component.translatable("gui.realindustry.port_config.reset_hint"), mouseX, mouseY);
        }
    }

    public boolean mouseClicked(Minecraft mc, BatteryBlockMenu menu, int leftPos, int topPos,
                                double mouseX, double mouseY, int button) {
        if (!this.expanded) {
            return false;
        }
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;

        if (hit(mouseX, mouseY, px + PANEL_W - 14, py + 3, 12, 11) && button == 0) {
            this.expanded = false;
            playClick(mc);
            return true;
        }

        for (RelativeSide side : RelativeSide.values()) {
            if (hit(mouseX, mouseY, cellX(px, side), cellY(py, side), CELL, CELL)) {
                int btnId;
                if (Screen.hasShiftDown() && button == 0) {
                    btnId = BatterySideConfig.BTN_SET_NONE_BASE + side.index();
                } else if (button == 1) {
                    btnId = BatterySideConfig.BTN_CYCLE_PREV_BASE + side.index();
                } else if (button == 0) {
                    btnId = BatterySideConfig.BTN_CYCLE_NEXT_BASE + side.index();
                } else {
                    return true;
                }
                sendButton(mc, menu, btnId);
                playClick(mc);
                return true;
            }
        }

        if (hit(mouseX, mouseY, px + 6, py + 116, PANEL_W - 12, 15) && button == 0) {
            sendButton(mc, menu, BatterySideConfig.BTN_RESET_DEFAULT);
            playClick(mc);
            return true;
        }

        return hit(mouseX, mouseY, px, py, PANEL_W, PANEL_H);
    }

    private static void sendButton(Minecraft mc, BatteryBlockMenu menu, int buttonId) {
        if (mc.gameMode != null) {
            mc.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
        }
    }

    private static void playClick(Minecraft mc) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void drawBoxOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }
}
