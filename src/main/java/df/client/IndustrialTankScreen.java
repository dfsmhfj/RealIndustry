package df.client;

import com.mojang.blaze3d.systems.RenderSystem;
import df.IndustrialTankMenu;
import df.RealIndustry;
import df.io.TankPortConfig;
import df.io.TankPortSlot;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 重置版卧式工业储罐控制台界面（严格三栏布局）：
 * - 左上：「接口管理」按钮（带实时 6 接口 LED 点阵，点击展开/收起左侧 MEK 风格 6 接口配置抽屉）+ 左下「自动排液」快捷开关；
 * - 中央：72×47 宽幅居中动态玻璃量程视窗（真实动态流体贴图 + 对称刻度标尺 + 清晰居中流体名/百分比/紧凑量程读数）；
 * - 右侧：右上蓝框「加注口」槽位（满桶入罐）与右下橙框「输出口」槽位（空桶出罐）。
 */
public class IndustrialTankScreen extends AbstractContainerScreen<IndustrialTankMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/industrial_tank.png");

    private static final int COL_TITLE = 0xFFE6ECF5;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private static final int COL_TEXT = 0xFFE6ECF5;
    private static final int COL_SUB = 0xFFBAC6D6;
    private static final int COL_PCT = 0xFFF3B64C;

    // 左上「接口管理」按钮 & 左下「自动排液」快捷钮
    private static final int PORT_BTN_X = 11;
    private static final int PORT_BTN_Y = 21;
    private static final int PORT_BTN_W = 30;
    private static final int PORT_BTN_H = 24;

    private static final int EJECT_BTN_X = 11;
    private static final int EJECT_BTN_Y = 47;
    private static final int EJECT_BTN_W = 30;
    private static final int EJECT_BTN_H = 21;

    // 正中央 72×45 宽幅动态玻璃量程视窗（四边 3px 等厚倒角框内腔 y=22..66）
    private static final int GAUGE_X = 52;
    private static final int GAUGE_Y = 22;
    private static final int GAUGE_W = 72;
    private static final int GAUGE_H = 45;

    // 右上加注口 & 右下输出口槽位坐标（垂直 1px/3px/1px/3px/1px 严格对称）
    private static final int FILL_SLOT_X = 141;
    private static final int FILL_SLOT_Y = 22;
    private static final int DRAIN_SLOT_X = 141;
    private static final int DRAIN_SLOT_Y = 49;

    private final TankPortConfigPanel portPanel = new TankPortConfigPanel();

    public IndustrialTankScreen(IndustrialTankMenu menu, Inventory inventory, Component title) {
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
        this.portPanel.render(graphics, this.font, this.leftPos, this.topPos, this.menu, mouseX, mouseY);
        this.renderTooltip(graphics, mouseX, mouseY);

        int lx = this.leftPos;
        int ty = this.topPos;

        if (this.portPanel.isPointInside(lx, ty, mouseX, mouseY)) {
            this.portPanel.renderTooltip(graphics, this.font, lx, ty, this.menu, mouseX, mouseY);
            return;
        }

        // 1. 左上角「接口管理」按钮 Tooltip
        if (hit(mouseX, mouseY, lx + PORT_BTN_X, ty + PORT_BTN_Y, PORT_BTN_W, PORT_BTN_H)) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.port_config.title").withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.tank_port.btn_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 2. 左下角「自动排液」快捷按钮 Tooltip
        if (hit(mouseX, mouseY, lx + EJECT_BTN_X, ty + EJECT_BTN_Y, EJECT_BTN_W, EJECT_BTN_H)) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable(this.menu.isAutoEject()
                            ? "gui.realindustry.tank_port.eject_on"
                            : "gui.realindustry.tank_port.eject_off")
                            .withStyle(this.menu.isAutoEject() ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    Component.translatable("gui.realindustry.tank_port.eject_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 3. 中央宽幅「量程」视窗详尽 Tooltip
        if (hit(mouseX, mouseY, lx + GAUGE_X - 2, ty + GAUGE_Y - 2, GAUGE_W + 4, GAUGE_H + 4)) {
            int amount = this.menu.getAmount();
            int cap = Math.max(1, this.menu.getCapacity());
            String pct = String.format(Locale.ROOT, "%.2f%%", amount * 100.0D / cap);
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.literal(getFluidName().getString()).withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.tank.amount",
                            String.format(Locale.ROOT, "%,d", amount),
                            String.format(Locale.ROOT, "%,d", cap)).withStyle(ChatFormatting.WHITE),
                    Component.translatable("gui.realindustry.tank.buckets",
                            String.format(Locale.ROOT, "%,.1f", amount / 1000.0D),
                            pct).withStyle(ChatFormatting.GOLD),
                    Component.translatable("gui.realindustry.tank.ports").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 4. 空槽悬停提示（右上加注口 / 右下输出口）
        if (hit(mouseX, mouseY, lx + FILL_SLOT_X, ty + FILL_SLOT_Y, 18, 18)
                && !this.menu.getSlot(IndustrialTankMenu.SLOT_FILL).hasItem()) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.tank.slot_fill").withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.tank.slot_fill.hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, lx + DRAIN_SLOT_X, ty + DRAIN_SLOT_Y, 18, 18)
                && !this.menu.getSlot(IndustrialTankMenu.SLOT_DRAIN).hasItem()) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.tank.slot_drain").withStyle(ChatFormatting.GOLD),
                    Component.translatable("gui.realindustry.tank.slot_drain.hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // 1. 左上角「接口管理」按钮 + 实时 6 接口 LED 预览点阵
        int bx = x + PORT_BTN_X;
        int by = y + PORT_BTN_Y;
        boolean portHover = hit(mouseX, mouseY, bx, by, PORT_BTN_W, PORT_BTN_H);
        boolean open = this.portPanel.isExpanded();
        graphics.fill(bx, by, bx + PORT_BTN_W, by + PORT_BTN_H, open ? 0xFF60A5FA : (portHover ? 0xFF93C5FD : 0xFF11151B));
        graphics.fill(bx + 1, by + 1, bx + PORT_BTN_W - 1, by + PORT_BTN_H - 1,
                open ? 0xFF283A52 : (portHover ? 0xFF353E4E : 0xFF252B35));
        // 6 接口实时微型点阵（上 / 后左 后右 / 前左 前右 / 下）
        drawMiniLed(graphics, bx + 12, by + 3, this.menu.getPortMode(TankPortSlot.TOP).borderColor());
        drawMiniLed(graphics, bx + 4, by + 8, this.menu.getPortMode(TankPortSlot.BACK_LEFT).borderColor());
        drawMiniLed(graphics, bx + 20, by + 8, this.menu.getPortMode(TankPortSlot.BACK_RIGHT).borderColor());
        drawMiniLed(graphics, bx + 4, by + 13, this.menu.getPortMode(TankPortSlot.FRONT_LEFT).borderColor());
        drawMiniLed(graphics, bx + 12, by + 13, 0xFF6C7686); // 中央罐体点
        drawMiniLed(graphics, bx + 20, by + 13, this.menu.getPortMode(TankPortSlot.FRONT_RIGHT).borderColor());
        drawMiniLed(graphics, bx + 12, by + 18, this.menu.getPortMode(TankPortSlot.BOTTOM).borderColor());

        // 2. 左下角「自动排液」快捷状态钮
        int ex = x + EJECT_BTN_X;
        int ey = y + EJECT_BTN_Y;
        boolean ejectHover = hit(mouseX, mouseY, ex, ey, EJECT_BTN_W, EJECT_BTN_H);
        boolean ejectOn = this.menu.isAutoEject();
        graphics.fill(ex, ey, ex + EJECT_BTN_W, ey + EJECT_BTN_H, ejectHover ? 0xFF93C5FD : 0xFF11151B);
        graphics.fill(ex + 1, ey + 1, ex + EJECT_BTN_W - 1, ey + EJECT_BTN_H - 1,
                ejectOn ? (ejectHover ? 0xFF274A3F : 0xFF1E3B33) : (ejectHover ? 0xFF343C4A : 0xFF232831));
        graphics.fill(ex + 3, ey + 7, ex + 7, ey + 13, ejectOn ? 0xFF34D399 : 0xFF6B7280);

        // 3. 中央 72×45 大玻璃量程视窗：真实动态流体贴图
        int fillH = this.menu.getAmountScaled(GAUGE_H);
        if (fillH > 0) {
            int fluidTop = y + GAUGE_Y + (GAUGE_H - fillH);
            renderTiledFluid(graphics, x + GAUGE_X, fluidTop, GAUGE_W, fillH);
            graphics.fill(x + GAUGE_X, fluidTop, x + GAUGE_X + GAUGE_W,
                    Math.min(fluidTop + 1, y + GAUGE_Y + GAUGE_H), 0x70FFFFFF);
        }

        // 4. 先绘制中央净空区窄幅半透明读数衬底（x=62..113, y=28..60），绝不压暗左右标尺刻度与玻璃反光
        RenderSystem.enableBlend();
        graphics.fill(x + GAUGE_X + 10, y + GAUGE_Y + 6, x + GAUGE_X + GAUGE_W - 10, y + GAUGE_Y + 39, 0x9E0E131A);
        // 5. 顶层叠加半透明玻璃反光与左右对称精密标尺刻度精灵 (176, 0, 72×45)
        graphics.blit(TEXTURE, x + GAUGE_X, y + GAUGE_Y, 176, 0, GAUGE_W, GAUGE_H);
        RenderSystem.disableBlend();
    }

    private static void drawMiniLed(GuiGraphics g, int x, int y, int argb) {
        g.fill(x, y, x + 6, y + 3, argb);
    }

    private void renderTiledFluid(GuiGraphics graphics, int x, int y, int width, int height) {
        Fluid fluid = this.menu.getFluid();
        if (fluid == null) {
            graphics.fill(x, y, x + width, y + height, 0xFF4B6B7A);
            return;
        }
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid);
        ResourceLocation stillTex = ext.getStillTexture(new FluidStack(fluid, 1));
        int tint = ext.getTintColor(new FluidStack(fluid, 1));
        float r = ((tint >> 16) & 0xFF) / 255.0F;
        float g = ((tint >> 8) & 0xFF) / 255.0F;
        float b = (tint & 0xFF) / 255.0F;

        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(stillTex);

        RenderSystem.setShaderColor(r, g, b, 1.0F);
        RenderSystem.enableBlend();
        graphics.enableScissor(x, y, x + width, y + height);
        for (int ty = y + height - 16; ty > y - 16; ty -= 16) {
            for (int tx = x; tx < x + width; tx += 16) {
                graphics.blit(tx, ty, 0, 16, 16, sprite);
            }
        }
        graphics.disableScissor();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TITLE, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_INV_LABEL, false);

        // 左下角自动排液按钮内短文字
        Component ejectWord = Component.translatable("gui.realindustry.tank_port.eject_btn");
        graphics.drawString(this.font, ejectWord, EJECT_BTN_X + 9, EJECT_BTN_Y + 6,
                this.menu.isAutoEject() ? 0xFFD1FAE5 : 0xFF9AA5B5, false);

        // 中央量程视窗读数（流体名 / 百分比 / 紧凑储量）
        int centerX = GAUGE_X + GAUGE_W / 2;
        int amount = this.menu.getAmount();
        int cap = Math.max(1, this.menu.getCapacity());

        String nameStr = getFluidName().getString();
        if (this.font.width(nameStr) > 50) {
            nameStr = this.font.plainSubstrByWidth(nameStr, 44) + "..";
        }
        graphics.drawCenteredString(this.font, nameStr, centerX, GAUGE_Y + 8, amount > 0 ? COL_TEXT : COL_SUB);

        String pctStr = String.format(Locale.ROOT, "%.1f%%", amount * 100.0F / cap);
        graphics.drawCenteredString(this.font, pctStr, centerX, GAUGE_Y + 18, COL_PCT);

        String volStr = formatCompactVolume(amount, cap);
        graphics.drawCenteredString(this.font, volStr, centerX, GAUGE_Y + 29, COL_SUB);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.portPanel.mouseClicked(this.minecraft, this.menu, this.leftPos, this.topPos, mouseX, mouseY, button)) {
            return true;
        }
        int lx = this.leftPos;
        int ty = this.topPos;
        if (button == 0 && hit(mouseX, mouseY, lx + PORT_BTN_X, ty + PORT_BTN_Y, PORT_BTN_W, PORT_BTN_H)) {
            this.portPanel.toggle();
            playClick();
            return true;
        }
        if (button == 0 && hit(mouseX, mouseY, lx + EJECT_BTN_X, ty + EJECT_BTN_Y, EJECT_BTN_W, EJECT_BTN_H)) {
            if (this.minecraft != null && this.minecraft.gameMode != null) {
                this.minecraft.gameMode.handleInventoryButtonClick(
                        this.menu.containerId, TankPortConfig.BTN_TOGGLE_AUTO_EJECT);
            }
            playClick();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        if (this.portPanel.isPointInside(guiLeft, guiTop, mouseX, mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    private void playClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static String formatCompactVolume(int amount, int cap) {
        if (amount >= 1_000_000) {
            return String.format(Locale.ROOT, "%.2fM/%.0fM", amount / 1_000_000.0D, cap / 1_000_000.0D);
        }
        if (amount >= 10_000) {
            return String.format(Locale.ROOT, "%.1fK/%.0fM", amount / 1_000.0D, cap / 1_000_000.0D);
        }
        return String.format(Locale.ROOT, "%,d/%.0fM", amount, cap / 1_000_000.0D);
    }

    private Component getFluidName() {
        return this.menu.getAmount() <= 0
                ? Component.translatable("gui.realindustry.tank.empty")
                : new FluidStack(this.menu.getFluid(), 1).getHoverName();
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
