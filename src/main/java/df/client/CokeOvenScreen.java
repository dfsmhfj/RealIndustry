package df.client;

import df.CokeOvenMenu;
import df.RealIndustry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 焦炉深钢耐火砖干馏控制台界面（保留无燃料干馏机制，全面升级深钢工业面板视觉）。
 */
public class CokeOvenScreen extends AbstractContainerScreen<CokeOvenMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/coke_oven.png");

    private static final int COL_TITLE = 0xFFF3D9B1;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;

    public CokeOvenScreen(CokeOvenMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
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
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TITLE, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_INV_LABEL, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        int progress = this.menu.getProgressScaled(24);
        if (progress > 0) {
            // 精工炭火干馏光箭（精灵区 176, 0, 24x16）
            graphics.blit(TEXTURE, x + 79, y + 35, 176, 0, progress, 16);
            // 底部窑温炽热指示条（精灵区 176, 18, 60x4）
            int heatW = Math.max(4, progress * 60 / 24);
            graphics.blit(TEXTURE, x + 58, y + 60, 176, 18, heatW, 4);
        }
    }
}
