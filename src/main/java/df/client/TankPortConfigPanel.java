package df.client;

import df.IndustrialTankMenu;
import df.io.TankPortConfig;
import df.io.TankPortMode;
import df.io.TankPortSlot;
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
 * Mekanism 风格卧式工业储罐 6 接口配置抽屉（与多方块 PortConfigPanel 共享同一套深炭冷钢工业设计语言）：
 * - 点击储罐 GUI 左上角「接口管理」按钮展开/收起；
 * - 以面对储罐正面的空间方位矩阵直观排列全部 6 个流体接口：[上] / [后左][后右] / [前左][罐][前右] / [下]；
 * - 支持左键切换（禁用 -> 输入 -> 输出）、右键反向、Shift+左键一键禁用，以及自动排液开关与一键重置。
 */
public final class TankPortConfigPanel {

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

    private int cellX(int px, TankPortSlot slot) {
        return switch (slot) {
            case BACK_LEFT, FRONT_LEFT -> px + 12;
            case TOP, BOTTOM -> px + 41;
            case BACK_RIGHT, FRONT_RIGHT -> px + 70;
        };
    }

    private int cellY(int py, TankPortSlot slot) {
        return switch (slot) {
            case TOP -> py + 21;
            case BACK_LEFT, BACK_RIGHT -> py + 44;
            case FRONT_LEFT, FRONT_RIGHT -> py + 67;
            case BOTTOM -> py + 90;
        };
    }

    public void render(GuiGraphics g, Font font, int leftPos, int topPos,
                       IndustrialTankMenu menu, int mouseX, int mouseY) {
        if (!this.expanded) {
            return;
        }
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;

        // 面板主体外壳
        g.fill(px, py, px + PANEL_W, py + PANEL_H, COL_BORDER_DARK);
        g.fill(px + 1, py + 1, px + PANEL_W, py + PANEL_H - 1, COL_BG);
        g.fill(px + 1, py + 1, px + PANEL_W, py + 2, COL_BORDER_LIGHT);
        g.fill(px + 1, py + 1, px + 2, py + PANEL_H - 1, COL_BORDER_LIGHT);

        // 顶部标题栏
        g.fill(px + 2, py + 2, px + PANEL_W, py + 16, COL_HEADER);
        g.fill(px + 2, py + 16, px + PANEL_W, py + 17, COL_BORDER_DARK);
        g.fill(px + 3, py + 4, px + 5, py + 14, 0xFF60A5FA);
        g.drawString(font, Component.translatable("gui.realindustry.port_config.title"), px + 8, py + 5, COL_TEXT_BRIGHT, false);

        // 右上角关闭按钮
        int closeX = px + PANEL_W - 14;
        int closeY = py + 3;
        boolean closeHover = hit(mouseX, mouseY, closeX, closeY, 12, 11);
        g.fill(closeX, closeY, closeX + 12, closeY + 11, closeHover ? 0xFF8B2E2E : 0xFF343B47);
        g.drawCenteredString(font, "×", closeX + 6, closeY + 2, COL_TEXT_BRIGHT);

        // 中央 6 接口空间方位暗槽
        g.fill(px + 6, py + 19, px + PANEL_W - 6, py + 114, COL_INSET);
        drawBoxOutline(g, px + 6, py + 19, PANEL_W - 12, 95, COL_BORDER_DARK);
        // 连接参考十字暗线，清晰体现储罐本体中心与 6 口空间位置
        g.fill(px + 51, py + 41, px + 53, py + 92, 0xFF28303C);
        g.fill(px + 34, py + 77, px + 70, py + 79, 0xFF28303C);
        g.fill(px + 34, py + 54, px + 70, py + 56, 0xFF242B36);

        // 渲染全部 6 个可点击流体接口格
        for (TankPortSlot slot : TankPortSlot.values()) {
            int cx = cellX(px, slot);
            int cy = cellY(py, slot);
            renderPortCell(g, font, cx, cy, slot, menu.getPortMode(slot), hit(mouseX, mouseY, cx, cy, CELL, CELL));
        }

        // 中央储罐正面参考标识格 (41, 67)
        int mx = px + 41, my = py + 67;
        g.fill(mx, my, mx + CELL, my + CELL, 0xFF475569);
        g.fill(mx + 1, my + 1, mx + CELL - 1, my + CELL - 1, 0xFF232933);
        g.fill(mx + 3, my + 14, mx + CELL - 3, my + 17, 0xFFD99432); // 卧罐安全黄腰线微标
        g.drawCenteredString(font, Component.translatable("gui.realindustry.tank_port.center_short"),
                mx + CELL / 2, my + 4, COL_TEXT_BRIGHT);

        // 底部控制栏：自动排液开关 + 重置默认
        int ejectX = px + 6, ejectY = py + 117, ejectW = 60, ejectH = 15;
        boolean ejectHover = hit(mouseX, mouseY, ejectX, ejectY, ejectW, ejectH);
        boolean ejectOn = menu.isAutoEject();
        g.fill(ejectX, ejectY, ejectX + ejectW, ejectY + ejectH, COL_BORDER_DARK);
        g.fill(ejectX + 1, ejectY + 1, ejectX + ejectW - 1, ejectY + ejectH - 1,
                ejectHover ? 0xFF3A4352 : (ejectOn ? 0xFF213C34 : 0xFF252A33));
        g.fill(ejectX + 4, ejectY + 5, ejectX + 9, ejectY + 10, ejectOn ? 0xFF34D399 : 0xFF6B7280);
        g.drawString(font, Component.translatable("gui.realindustry.tank_port.eject_short"),
                ejectX + 12, ejectY + 4, ejectOn ? 0xFFD1FAE5 : COL_TEXT_MUTED, false);

        int rstX = px + 68, rstY = py + 117, rstW = 30, rstH = 15;
        boolean rstHover = hit(mouseX, mouseY, rstX, rstY, rstW, rstH);
        g.fill(rstX, rstY, rstX + rstW, rstY + rstH, COL_BORDER_DARK);
        g.fill(rstX + 1, rstY + 1, rstX + rstW - 1, rstY + rstH - 1, rstHover ? 0xFF424B5B : 0xFF2E3541);
        g.drawCenteredString(font, Component.translatable("gui.realindustry.port_config.reset_short"),
                rstX + rstW / 2, rstY + 4, COL_TEXT_BRIGHT);

        // 最底部模式色标图例条（蓝=进 / 橙=出 / 灰=禁）
        g.fill(px + 6, py + 135, px + PANEL_W - 6, py + 149, COL_INSET);
        drawBoxOutline(g, px + 6, py + 135, PANEL_W - 12, 14, COL_BORDER_DARK);
        int ly = py + 138;
        g.fill(px + 10, ly + 1, px + 15, ly + 6, TankPortMode.INPUT.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.port_config.legend_in"), px + 17, ly, 0xFF93C5FD, false);
        g.fill(px + 41, ly + 1, px + 46, ly + 6, TankPortMode.OUTPUT.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.port_config.legend_out"), px + 48, ly, 0xFFFCD34D, false);
        g.fill(px + 72, ly + 1, px + 77, ly + 6, TankPortMode.NONE.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.tank_port.legend_off"), px + 79, ly, COL_TEXT_MUTED, false);
    }

    private void renderPortCell(GuiGraphics g, Font font, int x, int y,
                                TankPortSlot slot, TankPortMode mode, boolean hovered) {
        g.fill(x, y, x + CELL, y + CELL, hovered ? 0xFFFFFFFF : mode.borderColor());
        g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0xFF14181F);
        g.fill(x + 2, y + 2, x + CELL - 2, y + CELL - 2, mode.fillColor());

        Component shortLabel = Component.translatable(slot.shortTranslationKey());
        g.drawString(font, shortLabel, x + 2, y + 2, 0xFFEFF6FF, false);
        g.drawString(font, mode.shortSymbol(), x + CELL - 7, y + CELL - 9, 0xFFFFFFFF, true);
    }

    public void renderTooltip(GuiGraphics g, Font font, int leftPos, int topPos,
                              IndustrialTankMenu menu, int mouseX, int mouseY) {
        if (!this.expanded) {
            return;
        }
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;

        for (TankPortSlot slot : TankPortSlot.values()) {
            int cx = cellX(px, slot);
            int cy = cellY(py, slot);
            if (hit(mouseX, mouseY, cx, cy, CELL, CELL)) {
                TankPortMode mode = menu.getPortMode(slot);
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(slot.translationKey()).withStyle(ChatFormatting.WHITE));
                lines.add(Component.translatable("gui.realindustry.port_config.current",
                        Component.translatable(mode.translationKey()).withStyle(mode.chatColor())).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("gui.realindustry.port_config.click_hint").withStyle(ChatFormatting.DARK_GRAY));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
        if (hit(mouseX, mouseY, px + 41, py + 67, CELL, CELL)) {
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.realindustry.tank_port.center").withStyle(ChatFormatting.GOLD),
                    Component.translatable("gui.realindustry.tank_port.center_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, px + 6, py + 117, 60, 15)) {
            g.renderComponentTooltip(font, List.of(
                    Component.translatable(menu.isAutoEject()
                            ? "gui.realindustry.tank_port.eject_on"
                            : "gui.realindustry.tank_port.eject_off")
                            .withStyle(menu.isAutoEject() ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    Component.translatable("gui.realindustry.tank_port.eject_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, px + 68, py + 117, 30, 15)) {
            g.renderTooltip(font, Component.translatable("gui.realindustry.port_config.reset_hint"), mouseX, mouseY);
        }
    }

    public boolean mouseClicked(Minecraft mc, IndustrialTankMenu menu, int leftPos, int topPos,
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

        for (TankPortSlot slot : TankPortSlot.values()) {
            if (hit(mouseX, mouseY, cellX(px, slot), cellY(py, slot), CELL, CELL)) {
                int btnId;
                if (Screen.hasShiftDown() && button == 0) {
                    btnId = TankPortConfig.BTN_SET_NONE_BASE + slot.index();
                } else if (button == 1) {
                    btnId = TankPortConfig.BTN_CYCLE_PREV_BASE + slot.index();
                } else if (button == 0) {
                    btnId = TankPortConfig.BTN_CYCLE_NEXT_BASE + slot.index();
                } else {
                    return true;
                }
                sendButton(mc, menu, btnId);
                playClick(mc);
                return true;
            }
        }

        if (hit(mouseX, mouseY, px + 6, py + 117, 60, 15) && button == 0) {
            sendButton(mc, menu, TankPortConfig.BTN_TOGGLE_AUTO_EJECT);
            playClick(mc);
            return true;
        }

        if (hit(mouseX, mouseY, px + 68, py + 117, 30, 15) && button == 0) {
            sendButton(mc, menu, TankPortConfig.BTN_RESET_DEFAULT);
            playClick(mc);
            return true;
        }

        return hit(mouseX, mouseY, px, py, PANEL_W, PANEL_H);
    }

    private static void sendButton(Minecraft mc, IndustrialTankMenu menu, int buttonId) {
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
