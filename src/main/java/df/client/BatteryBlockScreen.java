package df.client;

import com.mojang.blaze3d.systems.RenderSystem;
import df.BatteryBlockMenu;
import df.RealIndustry;
import df.block.BatteryBlockEntity;
import df.io.BatterySideConfig.RelativeSide;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/**
 * 10M FE 重型工业蓄电池三栏控制台界面：
 * - 左栏：「接口」主按钮（含 6 面实时 LED 矩阵预览，点击展开左侧 6 面配置抽屉）；
 * - 中栏：72×45 宽幅动态蓄电视窗（渐变电青绿能量柱 + 对称精密刻度尺 + 百分比 / 紧凑储量 / 实时净功率 FE/t）；
 * - 右栏：右上蓝框「放电入库」电池槽 + 右下橙框「充电出库」电池槽。
 */
public class BatteryBlockScreen extends AbstractContainerScreen<BatteryBlockMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/battery_block.png");

    private static final int COL_TITLE = 0xFFE6ECF5;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private static final int COL_TEXT = 0xFFE6ECF5;
    private static final int COL_PCT = 0xFF6EE7C8;
    private static final int COL_SUB = 0xFFBAC6D6;
    private static final int COL_FLOW_IN = 0xFF86EFAC;
    private static final int COL_FLOW_OUT = 0xFFFBBF24;
    private static final int COL_FLOW_IDLE = 0xFF94A3B8;

    private static final int PORT_BTN_X = 11;
    private static final int PORT_BTN_Y = 21;
    private static final int PORT_BTN_W = 30;
    private static final int PORT_BTN_H = 47;

    private static final int GAUGE_X = 52;
    private static final int GAUGE_Y = 22;
    private static final int GAUGE_W = 72;
    private static final int GAUGE_H = 45;

    private static final int DISCHARGE_SLOT_X = 141;
    private static final int DISCHARGE_SLOT_Y = 22;
    private static final int CHARGE_SLOT_X = 141;
    private static final int CHARGE_SLOT_Y = 49;

    private final BatterySideConfigPanel sidePanel = new BatterySideConfigPanel();

    public BatteryBlockScreen(BatteryBlockMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 5;
        this.inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.sidePanel.render(graphics, this.font, this.leftPos, this.topPos, this.menu, mouseX, mouseY);
        this.renderTooltip(graphics, mouseX, mouseY);

        int lx = this.leftPos;
        int ty = this.topPos;

        if (this.sidePanel.isPointInside(lx, ty, mouseX, mouseY)) {
            this.sidePanel.renderTooltip(graphics, this.font, lx, ty, this.menu, mouseX, mouseY);
            return;
        }

        // 1. 左栏接口按钮 Tooltip
        if (hit(mouseX, mouseY, lx + PORT_BTN_X, ty + PORT_BTN_Y, PORT_BTN_W, PORT_BTN_H)) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.port_config.title").withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.battery_port.btn_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 2. 中央 10M FE 主视窗详尽 Tooltip
        if (hit(mouseX, mouseY, lx + GAUGE_X - 2, ty + GAUGE_Y - 2, GAUGE_W + 4, GAUGE_H + 4)) {
            int stored = this.menu.getEnergyStored();
            int cap = this.menu.getMaxEnergyStored();
            int flow = this.menu.getNetFlowPerTick();
            String pct = String.format(Locale.ROOT, "%.2f%%", stored * 100.0D / cap);
            String flowStr = (flow > 0 ? "+" : "") + String.format(Locale.ROOT, "%,d", flow) + " FE/t";
            ChatFormatting flowColor = flow > 0 ? ChatFormatting.GREEN : (flow < 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.battery.energy_detail",
                            String.format(Locale.ROOT, "%,d", stored),
                            String.format(Locale.ROOT, "%,d", cap),
                            pct).withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.battery.net_flow", flowStr).withStyle(flowColor),
                    Component.translatable("gui.realindustry.battery.max_io",
                            String.format(Locale.ROOT, "%,d", BatteryBlockEntity.MAX_TRANSFER)).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 3. 右栏双空槽悬停提示
        if (hit(mouseX, mouseY, lx + DISCHARGE_SLOT_X, ty + DISCHARGE_SLOT_Y, 18, 18)
                && !this.menu.getSlot(BatteryBlockMenu.SLOT_DISCHARGE).hasItem()) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.battery.slot_discharge").withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.battery.slot_discharge.hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, lx + CHARGE_SLOT_X, ty + CHARGE_SLOT_Y, 18, 18)
                && !this.menu.getSlot(BatteryBlockMenu.SLOT_CHARGE).hasItem()) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.battery.slot_charge").withStyle(ChatFormatting.GOLD),
                    Component.translatable("gui.realindustry.battery.slot_charge.hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // 1. 左栏「接口」工业按钮 + 6 面实时微型 LED 矩阵
        int bx = x + PORT_BTN_X;
        int by = y + PORT_BTN_Y;
        boolean portHover = hit(mouseX, mouseY, bx, by, PORT_BTN_W, PORT_BTN_H);
        boolean open = this.sidePanel.isExpanded();
        graphics.fill(bx, by, bx + PORT_BTN_W, by + PORT_BTN_H, open ? 0xFF34D399 : (portHover ? 0xFF6EE7C8 : 0xFF11151B));
        graphics.fill(bx + 1, by + 1, bx + PORT_BTN_W - 1, by + PORT_BTN_H - 1,
                open ? 0xFF1E3A34 : (portHover ? 0xFF353E4E : 0xFF252B35));
        graphics.fill(bx + 3, by + 4, bx + PORT_BTN_W - 3, by + 31, 0xFF161B23);
        // 经典十字 6 面预览: 上 / 左 前 右 / 下 后
        drawMiniLed(graphics, bx + 12, by + 6, this.menu.getSideMode(RelativeSide.TOP).borderColor());
        drawMiniLed(graphics, bx + 5, by + 12, this.menu.getSideMode(RelativeSide.LEFT).borderColor());
        drawMiniLed(graphics, bx + 12, by + 12, this.menu.getSideMode(RelativeSide.FRONT).borderColor());
        drawMiniLed(graphics, bx + 19, by + 12, this.menu.getSideMode(RelativeSide.RIGHT).borderColor());
        drawMiniLed(graphics, bx + 12, by + 18, this.menu.getSideMode(RelativeSide.BOTTOM).borderColor());
        drawMiniLed(graphics, bx + 19, by + 24, this.menu.getSideMode(RelativeSide.BACK).borderColor());

        // 2. 中央 72×45 蓄电主视窗动态能量柱精灵 (u=176, v=48, 72x45)
        int fillH = this.menu.getEnergyScaled(GAUGE_H);
        if (fillH > 0) {
            int barTop = y + GAUGE_Y + (GAUGE_H - fillH);
            graphics.blit(TEXTURE, x + GAUGE_X, barTop, 176, 48 + (GAUGE_H - fillH), GAUGE_W, fillH);
            graphics.fill(x + GAUGE_X, barTop, x + GAUGE_X + GAUGE_W,
                    Math.min(barTop + 1, y + GAUGE_Y + GAUGE_H), 0x80B4FFE8);
        }

        // 3. 中央净空窄衬底（x=62..113, y=28..60）避让左右标尺与玻璃高光
        RenderSystem.enableBlend();
        graphics.fill(x + GAUGE_X + 10, y + GAUGE_Y + 6, x + GAUGE_X + GAUGE_W - 10, y + GAUGE_Y + 39, 0xA50E131A);
        // 4. 顶层玻璃反光与精准对称刻度尺 (u=176, v=0, 72x45)
        graphics.blit(TEXTURE, x + GAUGE_X, y + GAUGE_Y, 176, 0, GAUGE_W, GAUGE_H);
        RenderSystem.disableBlend();
    }

    private static void drawMiniLed(GuiGraphics g, int x, int y, int argb) {
        g.fill(x, y, x + 6, y + 4, argb);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TITLE, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_INV_LABEL, false);

        // 左栏按钮「接口」文字
        Component btnWord = Component.translatable("gui.realindustry.tank_port.btn_short");
        graphics.drawCenteredString(this.font, btnWord, PORT_BTN_X + PORT_BTN_W / 2, PORT_BTN_Y + 35,
                this.sidePanel.isExpanded() ? 0xFF6EE7C8 : COL_TEXT);

        // 中央视窗三行紧凑高对比读数：百分比 / 电量 / 实时净功率
        int centerX = GAUGE_X + GAUGE_W / 2;
        int stored = this.menu.getEnergyStored();
        int cap = this.menu.getMaxEnergyStored();
        int flow = this.menu.getNetFlowPerTick();

        String pctStr = String.format(Locale.ROOT, "%.1f%%", stored * 100.0F / cap);
        graphics.drawCenteredString(this.font, pctStr, centerX, GAUGE_Y + 8, COL_PCT);

        String volStr = formatCompactEnergy(stored);
        graphics.drawCenteredString(this.font, volStr, centerX, GAUGE_Y + 19, COL_TEXT);

        String flowStr = formatCompactFlow(flow);
        int flowCol = flow > 0 ? COL_FLOW_IN : (flow < 0 ? COL_FLOW_OUT : COL_FLOW_IDLE);
        graphics.drawCenteredString(this.font, flowStr, centerX, GAUGE_Y + 29, flowCol);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.sidePanel.mouseClicked(this.minecraft, this.menu, this.leftPos, this.topPos, mouseX, mouseY, button)) {
            return true;
        }
        int lx = this.leftPos;
        int ty = this.topPos;
        if (button == 0 && hit(mouseX, mouseY, lx + PORT_BTN_X, ty + PORT_BTN_Y, PORT_BTN_W, PORT_BTN_H)) {
            this.sidePanel.toggle();
            playClick();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        if (this.sidePanel.isPointInside(guiLeft, guiTop, mouseX, mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    private void playClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static String formatCompactEnergy(int fe) {
        if (fe >= 1_000_000) {
            return String.format(Locale.ROOT, "%.2fM/10M", fe / 1_000_000.0D);
        }
        if (fe >= 1_000) {
            return String.format(Locale.ROOT, "%.0fK/10M", fe / 1_000.0D);
        }
        return fe + "/10M";
    }

    private static String formatCompactFlow(int flow) {
        if (flow == 0) {
            return "0 FE/t";
        }
        String sign = flow > 0 ? "+" : "-";
        int abs = Math.abs(flow);
        if (abs >= 10_000) {
            return String.format(Locale.ROOT, "%s%.1fK/t", sign, abs / 1_000.0D);
        }
        return sign + abs + "/t";
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
