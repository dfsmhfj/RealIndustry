package df.client;

import com.mojang.blaze3d.systems.RenderSystem;
import df.IndustrialTankMenu;
import df.RealIndustry;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 全新深炭冷钢工业储罐监控终端界面：
 * - 左侧 30×48 宽幅工业玻璃液位视窗：实时平铺当前流体动态贴图 + 半透明玻璃高光与 25%/50%/75% 标尺刻度；
 * - 右侧嵌入式黑屏仪表舱：流体名、百分比、精确储量、动态着色横向进度条与底部双纯色进/排液状态胶囊。
 */
public class IndustrialTankScreen extends AbstractContainerScreen<IndustrialTankMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/industrial_tank.png");

    private static final int COL_TITLE = 0xFFE6ECF5;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private static final int COL_TEXT = 0xFFE6ECF5;
    private static final int COL_SUB = 0xFF9AA5B5;
    private static final int COL_PCT = 0xFFF3B64C;
    private static final int COL_INPUT = 0xFF7CB8F5;
    private static final int COL_OUTPUT = 0xFFF2B35A;

    private static final int GLASS_X = 12;
    private static final int GLASS_Y = 20;
    private static final int GLASS_W = 30;
    private static final int GLASS_H = 48;

    private static final int BAR_X = 55;
    private static final int BAR_Y = 44;
    private static final int BAR_W = 106;
    private static final int BAR_H = 5;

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
        this.renderTooltip(graphics, mouseX, mouseY);

        int lx = this.leftPos;
        int ty = this.topPos;

        // 1. 左侧大玻璃液位视窗 / 右侧液量条悬停详尽提示
        boolean hoverGlass = hit(mouseX, mouseY, lx + GLASS_X - 2, ty + GLASS_Y - 2, GLASS_W + 4, GLASS_H + 4);
        boolean hoverBar = hit(mouseX, mouseY, lx + BAR_X - 1, ty + BAR_Y - 1, BAR_W + 2, BAR_H + 2);
        if (hoverGlass || hoverBar) {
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
        } else if (hit(mouseX, mouseY, lx + 54, ty + 56, 52, 11)) {
            graphics.renderTooltip(this.font, Component.translatable("gui.realindustry.tank.input"), mouseX, mouseY);
        } else if (hit(mouseX, mouseY, lx + 110, ty + 56, 52, 11)) {
            graphics.renderTooltip(this.font, Component.translatable("gui.realindustry.tank.output"), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        int amount = this.menu.getAmount();
        int cap = Math.max(1, this.menu.getCapacity());
        int fillH = this.menu.getAmountScaled(GLASS_H);

        // 1. 左侧 30x48 大玻璃液位视窗：平铺真实流体贴图
        if (fillH > 0) {
            renderTiledFluid(graphics, x + GLASS_X, y + GLASS_Y + (GLASS_H - fillH), GLASS_W, fillH);
            // 顶部柔和液面反光线
            int surfaceY = y + GLASS_Y + (GLASS_H - fillH);
            graphics.fill(x + GLASS_X, surfaceY, x + GLASS_X + GLASS_W, Math.min(surfaceY + 1, y + GLASS_Y + GLASS_H), 0x66FFFFFF);
        }

        // 2. 叠加半透明玻璃反光与 25%/50%/75% 标尺刻度精灵（精灵区 176, 0, 30x48）
        RenderSystem.enableBlend();
        graphics.blit(TEXTURE, x + GLASS_X, y + GLASS_Y, 176, 0, GLASS_W, GLASS_H);
        RenderSystem.disableBlend();

        // 3. 右侧横向液量进度条 (55, 44, 106x5)
        if (amount > 0) {
            int barW = Math.min(BAR_W, Math.max(2, (int) ((long) amount * BAR_W / cap)));
            int barColor = getBrightBarColor();
            graphics.fill(x + BAR_X, y + BAR_Y, x + BAR_X + barW, y + BAR_Y + BAR_H, barColor);
            graphics.fill(x + BAR_X, y + BAR_Y, x + BAR_X + barW, y + BAR_Y + 1, 0x55FFFFFF);
        }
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

        int amount = this.menu.getAmount();
        int cap = Math.max(1, this.menu.getCapacity());

        // 1. 流体名称（左）与装载百分比（右对齐 x=162）
        Component fluidName = getFluidName();
        String pctStr = String.format(Locale.ROOT, "%.1f%%", amount * 100.0F / cap);
        int pctW = this.font.width(pctStr);
        int maxNameW = 104 - pctW;
        String nameStr = fluidName.getString();
        if (this.font.width(nameStr) > maxNameW) {
            nameStr = this.font.plainSubstrByWidth(nameStr, Math.max(12, maxNameW - 6)) + "..";
        }
        graphics.drawString(this.font, nameStr, 54, 21, amount > 0 ? COL_TEXT : COL_SUB, false);
        graphics.drawString(this.font, pctStr, 162 - pctW, 21, COL_PCT, false);

        // 2. 精确储量文字（紧凑格式防越界，悬停显示完整 mB 与桶数）
        String volStr = formatCompactVolume(amount, cap);
        graphics.drawString(this.font, volStr, 54, 34, COL_SUB, false);

        // 3. 底部双纯色端口胶囊文字
        graphics.drawString(this.font, Component.translatable("gui.realindustry.tank.in_short"), 64, 58, COL_INPUT, false);
        graphics.drawString(this.font, Component.translatable("gui.realindustry.tank.out_short"), 120, 58, COL_OUTPUT, false);
    }

    private static String formatCompactVolume(int amount, int cap) {
        if (amount >= 1_000_000) {
            return String.format(Locale.ROOT, "%.2fM / %.0fM mB", amount / 1_000_000.0D, cap / 1_000_000.0D);
        }
        return String.format(Locale.ROOT, "%,d / %.0fM mB", amount, cap / 1_000_000.0D);
    }

    private Component getFluidName() {
        return this.menu.getAmount() <= 0
                ? Component.translatable("gui.realindustry.tank.empty")
                : new FluidStack(this.menu.getFluid(), 1).getHoverName();
    }

    private int getBrightBarColor() {
        Fluid fluid = this.menu.getFluid();
        if (fluid == null) {
            return 0xFF5A9CE6;
        }
        int tint = IClientFluidTypeExtensions.of(fluid).getTintColor(new FluidStack(fluid, 1));
        int r = (tint >> 16) & 0xFF;
        int g = (tint >> 8) & 0xFF;
        int b = tint & 0xFF;
        int luma = (r * 3 + g * 6 + b) / 10;
        if (luma < 90) {
            return 0xFFD99A38; // 原油等极暗流体在黑屏进度条中改以清晰琥珀金显示
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static boolean hit(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
