package df.client;

import df.RealIndustry;
import df.WaterPumpMenu;
import df.block.WaterPumpBlockEntity;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 电动工业抽水泵深钢监控控制台界面（复用深炭冷钢工业控制台语言）：
 * - 左侧 FE 能量柱 (8,18,12×52) + 电池槽 (28,52) + 闪电供电灯 (29,34)；
 * - 中央示波黑屏 (54..148) 实时显示水源状态、抽水速率与储水量；
 * - 最右侧 12×52 工业玻璃储水视窗 (156,17) 与实时蓝色水位柱。
 */
public class WaterPumpScreen extends AbstractContainerScreen<WaterPumpMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/oil_pump.png");
    private static final ResourceLocation MACHINE_SPRITES =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/industrial_machine.png");

    private static final int COL_TITLE = 0xFFE6ECF5;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private static final int COL_TEXT = 0xFFE6EAF2;
    private static final int COL_DIM = 0xFF8C97A8;
    private static final int COL_WATER = 0xFF38BDF8;
    private static final int COL_OK = 0xFF34D399;
    private static final int COL_FINITE = 0xFFF59E0B;
    private static final int COL_WARN = 0xFFEF6B6B;

    public WaterPumpScreen(WaterPumpMenu menu, Inventory inventory, Component title) {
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
        if (mouseX >= ex && mouseX < ex + 12 && mouseY >= ey && mouseY < ey + 52) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.energy_bar",
                            String.format(Locale.ROOT, "%,d", this.menu.getEnergy()),
                            String.format(Locale.ROOT, "%,d", this.menu.getMaxEnergy()))
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.energy_rate", WaterPumpBlockEntity.FE_PER_TICK)
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }

        int wx = this.leftPos + 157;
        int wy = this.topPos + 18;
        if (mouseX >= wx && mouseX < wx + 12 && mouseY >= wy && mouseY < wy + 52) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.water_pump.tank",
                            String.format(Locale.ROOT, "%,d", this.menu.getWaterMb()),
                            String.format(Locale.ROOT, "%,d", WaterPumpBlockEntity.FLUID_CAPACITY))
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.water_pump.tip").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // 1. 左侧 FE 能量柱
        int energyH = this.menu.getEnergyScaled(52);
        if (energyH > 0) {
            graphics.blit(TEXTURE, x + 8, y + 18 + (52 - energyH), 176, 52 - energyH, 12, energyH);
        }
        // 闪电灯 + 铜导线脉冲
        if (this.menu.isRunning() || this.menu.getEnergy() >= WaterPumpBlockEntity.FE_PER_TICK) {
            graphics.blit(TEXTURE, x + 29, y + 34, 188, 0, 14, 14);
        }
        if (this.menu.getEnergy() > 0) {
            graphics.fill(x + 21, y + 59, x + 27, y + 61, 0xFF38D9A9);
        }

        // 2. 用整洁示波黑屏重铺右侧区域 (x=51..153, y=18..69)，腾出最右 14x54 给玻璃水柱
        graphics.fill(x + 51, y + 18, x + 153, y + 69, 0xFF171C23);
        graphics.fill(x + 53, y + 40, x + 151, y + 48, 0xFF0E1217);
        graphics.fill(x + 53, y + 51, x + 151, y + 52, 0xFF28303C);

        // 水量横条
        int waterBarW = this.menu.getWaterScaled(96);
        if (waterBarW > 0) {
            graphics.fill(x + 54, y + 41, x + 54 + waterBarW, y + 47, 0xFF2589D8);
            graphics.fill(x + 54, y + 41, x + 54 + waterBarW, y + 42, 0xFF60C8FF);
        }

        // 3. 最右侧工业玻璃水槽框与蓝色水位柱（复用 industrial_machine 精灵区 208,0 与 222,0）
        graphics.blit(MACHINE_SPRITES, x + 156, y + 17, 208, 0, 14, 54);
        int waterH = this.menu.getWaterScaled(52);
        if (waterH > 0) {
            graphics.blit(MACHINE_SPRITES, x + 157, y + 18 + (52 - waterH), 222, 52 - waterH, 12, waterH);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TITLE, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_INV_LABEL, false);

        // 右侧黑屏文字（宽度 54..150）
        Component rate;
        int rateCol;
        if (!this.menu.hasWaterSource()) {
            rate = Component.translatable("gui.realindustry.water_pump.rate");
            rateCol = COL_DIM;
        } else if (this.menu.isInfiniteWaterSource()) {
            rate = Component.translatable("gui.realindustry.water_pump.rate_infinite");
            rateCol = COL_WATER;
        } else {
            rate = Component.translatable("gui.realindustry.water_pump.rate_finite");
            rateCol = COL_FINITE;
        }
        graphics.drawString(this.font, rate, 54, 21, rateCol, false);

        String vol = String.format(Locale.ROOT, "%,d / %,d mB",
                this.menu.getWaterMb(), WaterPumpBlockEntity.FLUID_CAPACITY);
        graphics.drawString(this.font, vol, 54, 30, COL_TEXT, false);

        Component status;
        int col;
        if (!this.menu.hasWaterSource()) {
            status = Component.translatable("gui.realindustry.water_pump.no_water");
            col = COL_WARN;
        } else if (this.menu.getWaterMb() >= WaterPumpBlockEntity.FLUID_CAPACITY) {
            status = Component.translatable("gui.realindustry.water_pump.full");
            col = COL_DIM;
        } else if (!this.menu.isRunning() && this.menu.getEnergy() < WaterPumpBlockEntity.FE_PER_TICK * WaterPumpBlockEntity.PUMP_INTERVAL) {
            status = Component.translatable("gui.realindustry.oil_pump.no_power");
            col = COL_WARN;
        } else if (this.menu.isInfiniteWaterSource()) {
            status = Component.translatable("gui.realindustry.water_pump.pumping_infinite");
            col = COL_OK;
        } else {
            status = Component.translatable("gui.realindustry.water_pump.pumping_finite");
            col = COL_FINITE;
        }
        graphics.drawString(this.font, status, 54, 56, col, false);
    }
}
