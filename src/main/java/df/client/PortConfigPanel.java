package df.client;

import df.io.IPortConfigurableMenu;
import df.io.MachinePortConfig;
import df.io.MachinePortSlot;
import df.io.PortMode;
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
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Mekanism 风格侧边接口配置管理抽屉（深炭冷钢工业配色，统一服务全部 7 台多方块机器）：
 * - 折叠时在主界面左侧边缘渲染 22×22 工业页签按钮，点击展开 98×126 侧边配置面板；
 * - 面板中央以直观 3×2 空间方位图映射 [后] / [左][正][右] 接口，支持左键切换、右键回退、Shift+左键一键禁用；
 * - 底部提供「自动弹出（Auto-Eject）」与「重置默认」按钮，以及直观模式色标图例；
 * - 焦炉与高炉（supportsEnergyPort() == false）自动隐藏能源色标且绝不切换至能源模式。
 */
public final class PortConfigPanel {

    private static final int TAB_W = 22;
    private static final int TAB_H = 22;
    private static final int TAB_OFFSET_Y = 10;

    private static final int PANEL_W = 98;
    private static final int PANEL_H = 126;
    private static final int PANEL_OFFSET_Y = 6;

    private static final int CELL_SIZE = 22;

    // 深炭冷钢统一调色板（与 4 套新版工业 GUI 保持完全一致）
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

    public boolean isPointInside(int leftPos, int topPos, double mouseX, double mouseY) {
        if (!this.expanded) {
            int tx = leftPos - TAB_W;
            int ty = topPos + TAB_OFFSET_Y;
            return hit(mouseX, mouseY, tx, ty, TAB_W, TAB_H);
        }
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;
        return hit(mouseX, mouseY, px, py, PANEL_W, PANEL_H);
    }

    public void render(GuiGraphics g, Font font, int leftPos, int topPos,
                       IPortConfigurableMenu menu, int mouseX, int mouseY) {
        if (!this.expanded) {
            renderCollapsedTab(g, leftPos, topPos, menu, mouseX, mouseY);
        } else {
            renderExpandedPanel(g, font, leftPos, topPos, menu, mouseX, mouseY);
        }
    }

    private void renderCollapsedTab(GuiGraphics g, int leftPos, int topPos,
                                    IPortConfigurableMenu menu, int mouseX, int mouseY) {
        int tx = leftPos - TAB_W;
        int ty = topPos + TAB_OFFSET_Y;
        boolean hovered = hit(mouseX, mouseY, tx, ty, TAB_W, TAB_H);

        // 外框与深炭底板（右缘直接贴合主面板）
        g.fill(tx, ty, tx + TAB_W, ty + TAB_H, COL_BORDER_DARK);
        g.fill(tx + 1, ty + 1, tx + TAB_W, ty + TAB_H - 1, hovered ? 0xFF353D4B : COL_BG);
        g.fill(tx + 1, ty + 1, tx + TAB_W, ty + 2, hovered ? 0xFF60A5FA : COL_BORDER_LIGHT);
        g.fill(tx + 1, ty + 1, tx + 2, ty + TAB_H - 1, hovered ? 0xFF60A5FA : COL_BORDER_LIGHT);

        // 页签内部微型 3 方位实时状态预览点阵（左 / 后 / 右 实时反映当前颜色！）
        int ix = tx + 4;
        int iy = ty + 4;
        g.fill(ix, iy, ix + 14, iy + 14, COL_INSET);
        // 上中：背面
        g.fill(ix + 5, iy + 1, ix + 9, iy + 5, menu.getPortMode(MachinePortSlot.BACK).borderColor());
        // 下左：左侧
        g.fill(ix + 1, iy + 7, ix + 5, iy + 11, menu.getPortMode(MachinePortSlot.LEFT).borderColor());
        // 下中：正面主控标
        g.fill(ix + 5, iy + 7, ix + 9, iy + 11, 0xFF7B8798);
        // 下右：右侧
        g.fill(ix + 9, iy + 7, ix + 13, iy + 11, menu.getPortMode(MachinePortSlot.RIGHT).borderColor());
    }

    private void renderExpandedPanel(GuiGraphics g, Font font, int leftPos, int topPos,
                                     IPortConfigurableMenu menu, int mouseX, int mouseY) {
        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;

        // 面板主体外壳（3D 工业冷钢倒角边框）
        g.fill(px, py, px + PANEL_W, py + PANEL_H, COL_BORDER_DARK);
        g.fill(px + 1, py + 1, px + PANEL_W, py + PANEL_H - 1, COL_BG);
        g.fill(px + 1, py + 1, px + PANEL_W, py + 2, COL_BORDER_LIGHT);
        g.fill(px + 1, py + 1, px + 2, py + PANEL_H - 1, COL_BORDER_LIGHT);

        // 顶部标题栏
        g.fill(px + 2, py + 2, px + PANEL_W, py + 16, COL_HEADER);
        g.fill(px + 2, py + 16, px + PANEL_W, py + 17, COL_BORDER_DARK);
        g.fill(px + 3, py + 4, px + 5, py + 14, menu.supportsEnergyPort() ? 0xFF34D399 : 0xFFF59E0B);
        Component header = Component.translatable("gui.realindustry.port_config.title");
        g.drawString(font, header, px + 8, py + 5, COL_TEXT_BRIGHT, false);

        // 右上角收起按钮 (12x11)
        int closeX = px + PANEL_W - 14;
        int closeY = py + 3;
        boolean closeHover = hit(mouseX, mouseY, closeX, closeY, 12, 11);
        g.fill(closeX, closeY, closeX + 12, closeY + 11, closeHover ? 0xFF8B2E2E : 0xFF343B47);
        g.drawCenteredString(font, "×", closeX + 6, closeY + 2, COL_TEXT_BRIGHT);

        // 中央空间方位图暗槽底板
        g.fill(px + 6, py + 20, px + PANEL_W - 6, py + 76, COL_INSET);
        drawBoxOutline(g, px + 6, py + 20, PANEL_W - 12, 56, COL_BORDER_DARK);

        // 3 个可配置接口按钮 + 中央正面主控参考格
        int backX = px + 38, backY = py + 24;
        int leftX = px + 12, leftY = py + 50;
        int frontX = px + 38, frontY = py + 50;
        int rightX = px + 64, rightY = py + 50;

        renderPortCell(g, font, backX, backY, MachinePortSlot.BACK, menu.getPortMode(MachinePortSlot.BACK),
                hit(mouseX, mouseY, backX, backY, CELL_SIZE, CELL_SIZE));
        renderPortCell(g, font, leftX, leftY, MachinePortSlot.LEFT, menu.getPortMode(MachinePortSlot.LEFT),
                hit(mouseX, mouseY, leftX, leftY, CELL_SIZE, CELL_SIZE));
        renderFrontMarkerCell(g, font, frontX, frontY);
        renderPortCell(g, font, rightX, rightY, MachinePortSlot.RIGHT, menu.getPortMode(MachinePortSlot.RIGHT),
                hit(mouseX, mouseY, rightX, rightY, CELL_SIZE, CELL_SIZE));

        // 底部控制栏：自动弹出开关 + 重置默认按钮
        int ejectX = px + 6, ejectY = py + 81, ejectW = 56, ejectH = 16;
        boolean ejectHover = hit(mouseX, mouseY, ejectX, ejectY, ejectW, ejectH);
        boolean ejectOn = menu.isAutoEject();
        g.fill(ejectX, ejectY, ejectX + ejectW, ejectY + ejectH, COL_BORDER_DARK);
        g.fill(ejectX + 1, ejectY + 1, ejectX + ejectW - 1, ejectY + ejectH - 1,
                ejectHover ? 0xFF3A4352 : (ejectOn ? 0xFF213C34 : 0xFF252A33));
        // 状态指示灯
        g.fill(ejectX + 4, ejectY + 5, ejectX + 9, ejectY + 11, ejectOn ? 0xFF34D399 : 0xFF6B7280);
        Component ejectLabel = Component.translatable("gui.realindustry.port_config.eject_short");
        g.drawString(font, ejectLabel, ejectX + 12, ejectY + 4, ejectOn ? 0xFFD1FAE5 : COL_TEXT_MUTED, false);

        int rstX = px + 65, rstY = py + 81, rstW = 27, rstH = 16;
        boolean rstHover = hit(mouseX, mouseY, rstX, rstY, rstW, rstH);
        g.fill(rstX, rstY, rstX + rstW, rstY + rstH, COL_BORDER_DARK);
        g.fill(rstX + 1, rstY + 1, rstX + rstW - 1, rstY + rstH - 1, rstHover ? 0xFF424B5B : 0xFF2E3541);
        g.drawCenteredString(font, Component.translatable("gui.realindustry.port_config.reset_short"),
                rstX + rstW / 2, rstY + 4, COL_TEXT_BRIGHT);

        // 最底部模式色标图例条
        g.fill(px + 6, py + 101, px + PANEL_W - 6, py + 120, COL_INSET);
        drawBoxOutline(g, px + 6, py + 101, PANEL_W - 12, 19, COL_BORDER_DARK);
        int lx = px + 10;
        int ly = py + 106;
        // 蓝=入
        g.fill(lx, ly + 1, lx + 6, ly + 7, PortMode.ITEM_INPUT.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.port_config.legend_in"), lx + 8, ly, 0xFF93C5FD, false);
        // 橙=出
        int ox = menu.supportsEnergyPort() ? px + 38 : px + 50;
        g.fill(ox, ly + 1, ox + 6, ly + 7, PortMode.ITEM_OUTPUT.borderColor());
        g.drawString(font, Component.translatable("gui.realindustry.port_config.legend_out"), ox + 8, ly, 0xFFFCD34D, false);
        // 绿=电（仅电动机器显示）
        if (menu.supportsEnergyPort()) {
            int ex = px + 66;
            g.fill(ex, ly + 1, ex + 6, ly + 7, PortMode.ENERGY_INPUT.borderColor());
            g.drawString(font, Component.translatable("gui.realindustry.port_config.legend_fe"), ex + 8, ly, 0xFF6EE7B7, false);
        }
    }

    private void renderPortCell(GuiGraphics g, Font font, int x, int y,
                                MachinePortSlot slot, PortMode mode, boolean hovered) {
        g.fill(x, y, x + CELL_SIZE, y + CELL_SIZE, hovered ? 0xFFFFFFFF : mode.borderColor());
        g.fill(x + 1, y + 1, x + CELL_SIZE - 1, y + CELL_SIZE - 1, 0xFF14181F);
        g.fill(x + 2, y + 2, x + CELL_SIZE - 2, y + CELL_SIZE - 2, mode.fillColor());

        // 顶部角标：方位代号（左/后/右），正中主标：模式符号（I/O/E/×）
        Component slotShort = Component.translatable("gui.realindustry.port_slot." + slot.getSerializedName() + ".short");
        g.drawString(font, slotShort, x + 3, y + 3, 0xFFEFF6FF, false);
        g.drawString(font, mode.shortSymbol(), x + CELL_SIZE - 8, y + CELL_SIZE - 10, 0xFFFFFFFF, true);
    }

    private void renderFrontMarkerCell(GuiGraphics g, Font font, int x, int y) {
        g.fill(x, y, x + CELL_SIZE, y + CELL_SIZE, 0xFF475569);
        g.fill(x + 1, y + 1, x + CELL_SIZE - 1, y + CELL_SIZE - 1, 0xFF262D38);
        g.fill(x + 4, y + 4, x + CELL_SIZE - 4, y + 8, 0xFF38BDF8);
        Component frontShort = Component.translatable("gui.realindustry.port_slot.front.short");
        g.drawCenteredString(font, frontShort, x + CELL_SIZE / 2, y + 11, COL_TEXT_MUTED);
    }

    public void renderTooltip(GuiGraphics g, Font font, int leftPos, int topPos,
                              IPortConfigurableMenu menu, int mouseX, int mouseY) {
        if (!this.expanded) {
            int tx = leftPos - TAB_W;
            int ty = topPos + TAB_OFFSET_Y;
            if (hit(mouseX, mouseY, tx, ty, TAB_W, TAB_H)) {
                g.renderComponentTooltip(font, List.of(
                        Component.translatable("gui.realindustry.port_config.title").withStyle(ChatFormatting.AQUA),
                        Component.translatable("gui.realindustry.port_config.tab_hint").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
            return;
        }

        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;

        if (hit(mouseX, mouseY, px + 38, py + 24, CELL_SIZE, CELL_SIZE)) {
            renderPortTooltip(g, font, MachinePortSlot.BACK, menu.getPortMode(MachinePortSlot.BACK), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, px + 12, py + 50, CELL_SIZE, CELL_SIZE)) {
            renderPortTooltip(g, font, MachinePortSlot.LEFT, menu.getPortMode(MachinePortSlot.LEFT), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, px + 64, py + 50, CELL_SIZE, CELL_SIZE)) {
            renderPortTooltip(g, font, MachinePortSlot.RIGHT, menu.getPortMode(MachinePortSlot.RIGHT), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, px + 38, py + 50, CELL_SIZE, CELL_SIZE)) {
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.realindustry.port_slot.front").withStyle(ChatFormatting.WHITE),
                    Component.translatable("gui.realindustry.port_slot.front.hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, px + 6, py + 81, 56, 16)) {
            g.renderComponentTooltip(font, List.of(
                    Component.translatable(menu.isAutoEject()
                            ? "gui.realindustry.port_config.eject_on"
                            : "gui.realindustry.port_config.eject_off")
                            .withStyle(menu.isAutoEject() ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    Component.translatable("gui.realindustry.port_config.eject_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, px + 65, py + 81, 27, 16)) {
            g.renderTooltip(font, Component.translatable("gui.realindustry.port_config.reset_hint"), mouseX, mouseY);
        }
    }

    private void renderPortTooltip(GuiGraphics g, Font font, MachinePortSlot slot, PortMode mode, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(slot.translationKey()).withStyle(ChatFormatting.WHITE));
        lines.add(Component.translatable("gui.realindustry.port_config.current",
                Component.translatable(mode.translationKey()).withStyle(mode.chatColor())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.realindustry.port_config.click_hint").withStyle(ChatFormatting.DARK_GRAY));
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    public boolean mouseClicked(Minecraft mc, AbstractContainerMenu menu, int leftPos, int topPos,
                                double mouseX, double mouseY, int button) {
        if (!this.expanded) {
            int tx = leftPos - TAB_W;
            int ty = topPos + TAB_OFFSET_Y;
            if (hit(mouseX, mouseY, tx, ty, TAB_W, TAB_H) && button == 0) {
                this.expanded = true;
                playClick(mc);
                return true;
            }
            return false;
        }

        int px = leftPos - PANEL_W;
        int py = topPos + PANEL_OFFSET_Y;
        if (!hit(mouseX, mouseY, px, py, PANEL_W, PANEL_H)) {
            return false;
        }

        // 收起按钮
        if (hit(mouseX, mouseY, px + PANEL_W - 14, py + 3, 12, 11) && button == 0) {
            this.expanded = false;
            playClick(mc);
            return true;
        }

        // 3 个方位接口格点击
        MachinePortSlot clickedSlot = null;
        if (hit(mouseX, mouseY, px + 38, py + 24, CELL_SIZE, CELL_SIZE)) {
            clickedSlot = MachinePortSlot.BACK;
        } else if (hit(mouseX, mouseY, px + 12, py + 50, CELL_SIZE, CELL_SIZE)) {
            clickedSlot = MachinePortSlot.LEFT;
        } else if (hit(mouseX, mouseY, px + 64, py + 50, CELL_SIZE, CELL_SIZE)) {
            clickedSlot = MachinePortSlot.RIGHT;
        }

        if (clickedSlot != null) {
            int btnId;
            if (Screen.hasShiftDown() && button == 0) {
                btnId = MachinePortConfig.BTN_CLEAR_BASE + clickedSlot.index();
            } else if (button == 1) {
                btnId = MachinePortConfig.BTN_CYCLE_PREV_BASE + clickedSlot.index();
            } else if (button == 0) {
                btnId = MachinePortConfig.BTN_CYCLE_NEXT_BASE + clickedSlot.index();
            } else {
                return true;
            }
            sendButton(mc, menu, btnId);
            playClick(mc);
            return true;
        }

        // 自动弹出开关
        if (hit(mouseX, mouseY, px + 6, py + 81, 56, 16) && button == 0) {
            sendButton(mc, menu, MachinePortConfig.BTN_TOGGLE_EJECT);
            playClick(mc);
            return true;
        }

        // 重置默认按钮
        if (hit(mouseX, mouseY, px + 65, py + 81, 27, 16) && button == 0) {
            sendButton(mc, menu, MachinePortConfig.BTN_RESET_DEFAULT);
            playClick(mc);
            return true;
        }

        // 吃掉面板内空白点击，避免误扔手中物品
        return true;
    }

    private static void sendButton(Minecraft mc, AbstractContainerMenu menu, int btnId) {
        if (mc.gameMode != null) {
            mc.gameMode.handleInventoryButtonClick(menu.containerId, btnId);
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
