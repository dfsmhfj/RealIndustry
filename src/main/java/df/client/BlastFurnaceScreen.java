package df.client;

import df.BlastFurnaceMenu;
import df.RealIndustry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 多方块高炉界面：两个材料槽 + 一个燃料槽 + 火焰指示 + 进度箭头 + 一个大产物槽。
 */
public class BlastFurnaceScreen extends AbstractContainerScreen<BlastFurnaceMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/blast_furnace.png");
    private static final ResourceLocation LIT_PROGRESS_SPRITE =
            ResourceLocation.withDefaultNamespace("container/furnace/lit_progress");
    private static final ResourceLocation BURN_PROGRESS_SPRITE =
            ResourceLocation.withDefaultNamespace("container/furnace/burn_progress");

    public BlastFurnaceScreen(BlastFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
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
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        if (this.menu.isLit()) {
            int flame = this.menu.getLitProgressScaled(14);
            graphics.blitSprite(LIT_PROGRESS_SPRITE, 14, 14, 0, 14 - flame, x + 49, y + 36 + 14 - flame, 14, flame);
        }

        int progress = this.menu.getBurnProgressScaled(24);
        if (progress > 0) {
            graphics.blitSprite(BURN_PROGRESS_SPRITE, 24, 16, 0, 0, x + 84, y + 34, progress, 16);
        }
    }
}
