package df.client;

import df.RealIndustry;
import df.multiblock.IndustrialMachineBlockEntity;
import df.multiblock.IndustrialMachineMenu;
import df.multiblock.MultiblockType;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 现代多方块电动机器统一深钢工业控制界面：
 * - 左侧 12x52 FE 能量柱（分段电青光条 + 悬停 FE/功耗精确提示）
 * - 左下电池插槽 + 供电导线脉冲 + 闪电运行灯
 * - 顶部 3 原料输入槽 + 动态模具/水桶辅槽（按机种按需绘制，零遮盖补丁）
 * - 中央 22x16 工业进度光箭 + 右侧精工主/副产物槽
 * - 洗矿机最右侧专属 12x52 工业玻璃水槽液位柱
 */
public class IndustrialMachineScreen extends AbstractContainerScreen<IndustrialMachineMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/industrial_machine.png");

    private static final int COL_TITLE = 0xFFE6ECF5;
    private static final int COL_INV_LABEL = 0xFF9AA5B5;
    private final PortConfigPanel portPanel = new PortConfigPanel();

    public IndustrialMachineScreen(IndustrialMachineMenu menu, Inventory playerInventory, Component title) {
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

        // 1. 左侧 FE 能量柱悬停提示
        int ex = this.leftPos + 8;
        int ey = this.topPos + 18;
        if (mouseX >= ex && mouseX < ex + 12 && mouseY >= ey && mouseY < ey + 52) {
            MultiblockType type = this.menu.getMachineType();
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.realindustry.energy_bar",
                            String.format(Locale.ROOT, "%,d", this.menu.getEnergy()),
                            String.format(Locale.ROOT, "%,d", this.menu.getMaxEnergy()))
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.realindustry.energy_rate", type.fePerTick())
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }

        // 2. 洗矿机最右侧水槽液位悬停提示
        if (this.menu.getMachineType().usesWater()) {
            int wx = this.leftPos + 157;
            int wy = this.topPos + 18;
            if (mouseX >= wx && mouseX < wx + 12 && mouseY >= wy && mouseY < wy + 52) {
                graphics.renderTooltip(this.font,
                        Component.translatable("gui.realindustry.water_tank",
                                this.menu.getWaterMb(), IndustrialMachineBlockEntity.MAX_WATER_MB),
                        mouseX, mouseY);
            }
        }

        // 3. MEK 风格侧边接口管理面板悬停提示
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
        MultiblockType type = this.menu.getMachineType();

        // 主深钢控制台底图
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // 1. FE 能量柱填充（精灵区 176, 0, 12x52）
        int energyH = this.menu.getEnergyScaled(52);
        if (energyH > 0) {
            graphics.blit(TEXTURE, x + 8, y + 18 + (52 - energyH), 176, 52 - energyH, 12, energyH);
        }

        // 2. 通电/运转闪电指示灯（精灵区 188, 0, 14x14）与铜导线通电高亮
        if (this.menu.isRunning() || this.menu.getEnergy() >= type.fePerTick()) {
            graphics.blit(TEXTURE, x + 29, y + 36, 188, 0, 14, 14);
        }
        if (this.menu.getEnergy() > 0) {
            graphics.fill(x + 21, y + 59, x + 27, y + 61, 0xFF38D9A9);
        }

        // 3. 动态辅槽（冲压机模具槽 176,54 / 洗矿机水桶槽 194,54）
        if (type.usesMold()) {
            graphics.blit(TEXTURE, x + 55, y + 51, 176, 54, 18, 18);
        } else if (type.usesWater()) {
            graphics.blit(TEXTURE, x + 55, y + 51, 194, 54, 18, 18);
        }

        // 4. 洗矿机最右侧玻璃水槽外框（208, 0, 14x54）与水位填充（222, 0, 12x52）
        if (type.usesWater()) {
            graphics.blit(TEXTURE, x + 156, y + 17, 208, 0, 14, 54);
            int waterH = this.menu.getWaterScaled(52);
            if (waterH > 0) {
                graphics.blit(TEXTURE, x + 157, y + 18 + (52 - waterH), 222, 52 - waterH, 12, waterH);
            }
        }

        // 5. 工业加工进度光箭（精灵区 176, 74, 22x16）
        int prog = this.menu.getProgressScaled(22);
        if (prog > 0) {
            graphics.blit(TEXTURE, x + 87, y + 35, 176, 74, prog, 16);
        }

        // 6. 左侧 MEK 风格接口配置管理面板
        this.portPanel.render(graphics, this.font, x, y, this.menu, mouseX, mouseY);
    }
}
