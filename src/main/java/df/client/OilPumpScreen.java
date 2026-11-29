package df.client;

import df.OilPumpBlockEntity;
import df.OilPumpMenu;
import df.RealIndustry;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 电动抽油机深钢工业监控控制台界面：
 * - 左侧 FE 能量柱 + 电池插槽（支持放入 1KFE 电池或接入外部 FE 电源）
 * - 右侧示波黑屏仪表区实时显示区块坐标、油田储量条、抽采效率或断电提示
 * - 下半区统一深钢玩家背包与快捷栏
 */
public class OilPumpScreen extends AbstractContainerScreen<OilPumpMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/oil_pump.png");

    private static final int COL_TITLE = 0xFFE6ECF5;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private static final int COL_TEXT = 0xFFE6EAF2;
    private static final int COL_DIM = 0xFF8C97A8;
    private static final int COL_ACCENT = 0xFFF59E0B;
    private static final int COL_OK = 0xFF34D399;
    private static final int COL_WARN = 0xFFEF6B6B;

    public OilPumpScreen(OilPumpMenu menu, Inventory inventory, Component title) {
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

        int ex = this.leftPos + 8;
        int ey = this.topPos + 18;
        int fx = this.leftPos + 54;
        int fy = this.topPos + 64;
        if (mouseX >= fx && mouseX < fx + 108 && mouseY >= fy && mouseY < fy + 5) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.oil_pump.internal_tank",
                            String.format(Locale.ROOT, "%,d", this.menu.getFluidAmount()),
                            String.format(Locale.ROOT, "%,d", this.menu.getFluidCapacity()))
                            .withStyle(ChatFormatting.AQUA)
            ), mouseX, mouseY);
        }
        if (mouseX >= ex && mouseX < ex + 12 && mouseY >= ey && mouseY < ey + 52) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.energy_bar",
                            String.format(Locale.ROOT, "%,d", this.menu.getEnergy()),
                            String.format(Locale.ROOT, "%,d", this.menu.getMaxEnergy()))
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.energy_rate", OilPumpBlockEntity.FE_PER_TICK)
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // FE 能量柱填充（精灵区 176, 0, 12x52）
        int energyH = this.menu.getEnergyScaled(52);
        if (energyH > 0) {
            graphics.blit(TEXTURE, x + 8, y + 18 + (52 - energyH), 176, 52 - energyH, 12, energyH);
        }
        // 闪电供电指示灯（188, 0, 14x14）与铜导线高亮
        if (this.menu.isPowered() || this.menu.getEnergy() >= OilPumpBlockEntity.FE_PER_TICK) {
            graphics.blit(TEXTURE, x + 29, y + 34, 188, 0, 14, 14);
        }
        if (this.menu.getEnergy() > 0) {
            graphics.fill(x + 21, y + 59, x + 27, y + 61, 0xFF38D9A9);
        }

        // 油田储量进度条填充
        int fluidWidth = this.menu.getFluidScaled(108);
        if (fluidWidth > 0) {
            graphics.fill(x + 54, y + 64, x + 54 + fluidWidth, y + 69, 0xFF40372C);
        }
        int capacity = this.menu.capacity();
        int remaining = this.menu.remaining();
        if (capacity > 0 && remaining > 0) {
            int barX = x + 54;
            int barY = y + 40;
            int barW = 108;
            int filled = Math.round(barW * Math.max(0.0F, Math.min(1.0F, (float) remaining / capacity)));
            if (filled > 0) {
                graphics.fill(barX, barY, barX + filled, barY + 8, COL_ACCENT);
                graphics.fill(barX, barY, barX + filled, barY + 2, 0xFFFBBF24);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TITLE, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_INV_LABEL, false);

        int capacity = this.menu.capacity();
        int remaining = this.menu.remaining();

        // 右侧仪表屏文字（区域 x=52..166, y=19..69）
        Component coord = Component.translatable("gui.realindustry.oil_pump.chunk", this.menu.chunkX(), this.menu.chunkZ());
        graphics.drawString(this.font, coord, 54, 21, COL_DIM, false);

        if (capacity <= 0) {
            Component empty = Component.translatable("gui.realindustry.oil_pump.empty");
            graphics.drawString(this.font, empty, 54, 40, COL_WARN, false);
            return;
        }

        String pct = String.format(Locale.ROOT, "%.1f%%", remaining * 100.0F / capacity);
        graphics.drawString(this.font, pct, 163 - this.font.width(pct), 21, COL_ACCENT, false);

        String amount = String.format(Locale.ROOT, "%,d / %,d", remaining, capacity);
        graphics.drawString(this.font, amount, 54, 30, COL_TEXT, false);

        Component status;
        int statusCol;
        if (remaining <= 0) {
            status = Component.translatable("gui.realindustry.oil_pump.depleted");
            statusCol = COL_WARN;
        } else if (this.menu.isFluidFull()) {
            status = Component.translatable("gui.realindustry.oil_pump.fluid_full");
            statusCol = COL_WARN;
        } else if (!this.menu.isPowered() && this.menu.getEnergy() < OilPumpBlockEntity.FE_PER_TICK) {
            status = Component.translatable("gui.realindustry.oil_pump.no_power");
            statusCol = COL_WARN;
        } else {
            status = Component.translatable("gui.realindustry.oil_pump.pumping",
                    String.format(Locale.ROOT, "%,d", df.OilField.PUMP_PER_SECOND));
            statusCol = COL_OK;
        }
        graphics.drawString(this.font, status, 54, 55, statusCol, false);
    }
}
