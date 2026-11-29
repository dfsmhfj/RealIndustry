package df.client;

import df.IndustrialTankMenu;
import df.RealIndustry;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** 储罐控制台：沿用油泵深钢模板，左侧竖槽显示液位，右侧显示流体与端口状态。 */
public class IndustrialTankScreen extends AbstractContainerScreen<IndustrialTankMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/industrial_tank.png");
    private static final int COL_TITLE = 0xFFE6ECF5;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private static final int COL_TEXT = 0xFFE6EAF2;
    private static final int COL_DIM = 0xFF8C97A8;
    private static final int COL_INPUT = 0xFF55D6C2;
    private static final int COL_OUTPUT = 0xFFF3B64C;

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
        int gx = this.leftPos + 8;
        int gy = this.topPos + 18;
        if (mouseX >= gx && mouseX < gx + 12 && mouseY >= gy && mouseY < gy + 52) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.literal(this.getFluidName().getString()).withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.tank.amount",
                            String.format(Locale.ROOT, "%,d", this.menu.getAmount()),
                            String.format(Locale.ROOT, "%,d", this.menu.getCapacity()))
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        int height = this.menu.getAmountScaled(52);
        if (height > 0) {
            int tint = this.getFluidTint() | 0xFF000000;
            int top = y + 18 + (52 - height);
            graphics.fill(x + 8, top, x + 20, y + 70, tint);
            graphics.fill(x + 8, top, x + 20, Math.min(top + 2, y + 70), 0x66FFFFFF);
            graphics.fill(x + 8, Math.max(top, y + 68), x + 20, y + 70, 0x44000000);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TITLE, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_INV_LABEL, false);

        graphics.drawString(this.font, this.getFluidName(), 54, 20, COL_TEXT, false);
        String amount = String.format(Locale.ROOT, "%,d / %,d mB",
                this.menu.getAmount(), this.menu.getCapacity());
        graphics.drawString(this.font, amount, 54, 31, COL_DIM, false);
        String percent = String.format(Locale.ROOT, "%.1f%%",
                this.menu.getCapacity() <= 0 ? 0.0F
                        : this.menu.getAmount() * 100.0F / this.menu.getCapacity());
        graphics.drawString(this.font, percent, 163 - this.font.width(percent), 20, COL_OUTPUT, false);
        graphics.drawString(this.font, Component.translatable("gui.realindustry.tank.input"), 54, 49, COL_INPUT, false);
        graphics.drawString(this.font, Component.translatable("gui.realindustry.tank.output"), 54, 60, COL_OUTPUT, false);
    }

    private Component getFluidName() {
        return this.menu.getAmount() <= 0
                ? Component.translatable("gui.realindustry.tank.empty")
                : new FluidStack(this.menu.getFluid(), 1).getHoverName();
    }

    private int getFluidTint() {
        Fluid fluid = this.menu.getFluid();
        if (fluid == null) {
            return 0xFF6B8796;
        }
        return IClientFluidTypeExtensions.of(fluid).getTintColor(new FluidStack(fluid, 1));
    }
}
