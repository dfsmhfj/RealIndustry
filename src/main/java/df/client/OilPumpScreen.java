package df.client;

import df.OilPumpMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * 抽油机界面：纯代码绘制，不依赖贴图。
 */
public class OilPumpScreen extends AbstractContainerScreen<OilPumpMenu> {

    private static final int WIDTH = 176;
    private static final int HEIGHT = 118;

    private static final int COL_BG = 0xF0161920;
    private static final int COL_BORDER = 0xFF343B47;
    private static final int COL_TEXT = 0xFFE6EAF2;
    private static final int COL_DIM = 0xFF7C8697;
    private static final int COL_ACCENT = 0xFFFF8A3D;
    private static final int COL_BAR_BG = 0xFF23272F;
    private static final int COL_WARN = 0xFFE05A5A;

    public OilPumpScreen(OilPumpMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        this.inventoryLabelY = 10000;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, COL_BG);
        graphics.fill(x, y, x + this.imageWidth, y + 1, COL_BORDER);
        graphics.fill(x, y + this.imageHeight - 1, x + this.imageWidth, y + this.imageHeight, COL_BORDER);
        graphics.fill(x, y, x + 1, y + this.imageHeight, COL_BORDER);
        graphics.fill(x + this.imageWidth - 1, y, x + this.imageWidth, y + this.imageHeight, COL_BORDER);

        // 分隔线
        graphics.fill(x + 8, y + 24, x + this.imageWidth - 8, y + 25, COL_BORDER);
        graphics.fill(x + 8, y + 86, x + this.imageWidth - 8, y + 87, COL_BORDER);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int capacity = this.menu.capacity();
        int remaining = this.menu.remaining();

        graphics.drawString(this.font, this.title, 10, 9, COL_TEXT, false);

        Component coord = Component.translatable("gui.realindustry.oil_pump.chunk", this.menu.chunkX(), this.menu.chunkZ());
        graphics.drawString(this.font, coord, this.imageWidth - 10 - this.font.width(coord), 9, COL_DIM, false);

        graphics.drawString(this.font, Component.translatable("gui.realindustry.oil_pump.stored"), 10, 32, COL_DIM, false);

        if (capacity <= 0) {
            String empty = Component.translatable("gui.realindustry.oil_pump.empty").getString();
            graphics.drawString(this.font, empty, (this.imageWidth - this.font.width(empty)) / 2, 52, COL_WARN, false);
            return;
        }

        int barX = 10;
        int barY = 46;
        int barW = this.imageWidth - 20;
        int barH = 12;
        graphics.fill(barX, barY, barX + barW, barY + barH, COL_BAR_BG);

        int filled = Math.round(barW * Math.max(0.0F, Math.min(1.0F, (float) remaining / capacity)));
        if (filled > 0) {
            graphics.fill(barX, barY, barX + filled, barY + barH, COL_ACCENT);
        }
        graphics.fill(barX, barY, barX + barW, barY + 1, COL_BORDER);
        graphics.fill(barX, barY + barH - 1, barX + barW, barY + barH, COL_BORDER);

        String amount = String.format(Locale.ROOT, "%,d / %,d", remaining, capacity);
        graphics.drawString(this.font, amount, barX, 63, COL_TEXT, false);

        String percent = String.format(Locale.ROOT, "%.1f%%", remaining * 100.0F / capacity);
        graphics.drawString(this.font, percent, this.imageWidth - 10 - this.font.width(percent), 63, COL_ACCENT, false);

        Component status = remaining > 0
                ? Component.translatable("gui.realindustry.oil_pump.pumping", String.format(Locale.ROOT, "%,d", df.OilField.PUMP_PER_SECOND))
                : Component.translatable("gui.realindustry.oil_pump.depleted");
        graphics.drawString(this.font, status, 10, 92, remaining > 0 ? COL_DIM : COL_WARN, false);
    }
}
