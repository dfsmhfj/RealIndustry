package df.client;

import df.BlastFurnaceMenu;
import df.RealIndustry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 多方块高炉深钢冶金控制台界面（保留焦煤燃料冶炼机制，全面升级深钢工业面板视觉）。
 */
public class BlastFurnaceScreen extends AbstractContainerScreen<BlastFurnaceMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/blast_furnace.png");

    private static final int COL_TITLE = 0xFFFFD8A8;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private final PortConfigPanel portPanel = new PortConfigPanel();

    public BlastFurnaceScreen(BlastFurnaceMenu menu, Inventory playerInventory, Component title) {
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
        this.portPanel.renderTooltip(graphics, this.font, this.leftPos, this.topPos, this.menu, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.minecraft != null && this.portPanel.mouseClicked(
                this.minecraft, this.menu, this.leftPos, this.topPos, mouseX, mouseY, button)) {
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

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        if (this.menu.isLit()) {
            // 精工高温冶金三舌烈焰（精灵区 176, 0, 14x14）
            int flame = this.menu.getLitProgressScaled(14);
            graphics.blit(TEXTURE, x + 46, y + 36 + (14 - flame), 176, 14 - flame, 14, flame);
        }

        int progress = this.menu.getBurnProgressScaled(24);
        if (progress > 0) {
            // 精工熔铁橙金进度箭头（精灵区 176, 16, 24x16）
            graphics.blit(TEXTURE, x + 80, y + 34, 176, 16, progress, 16);
        }

        // 左侧 MEK 风格纯物品接口配置管理面板（无能源项）
        this.portPanel.render(graphics, this.font, x, y, this.menu, mouseX, mouseY);
    }
}
