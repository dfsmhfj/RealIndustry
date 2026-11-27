package df.client;

import df.RealIndustry;
import df.multiblock.IndustrialMachineBlockEntity;
import df.multiblock.IndustrialMachineMenu;
import df.multiblock.MultiblockType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 通用多方块工业机器界面：
 * 按机种自动渲染燃料火苗、水槽液位条（带悬停 mB 提示）、模具/水桶辅槽底框与加工进度箭头。
 */
public class IndustrialMachineScreen extends AbstractContainerScreen<IndustrialMachineMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/gui/industrial_machine.png");
    private static final ResourceLocation LIT_SPRITE =
            ResourceLocation.withDefaultNamespace("container/furnace/lit_progress");
    private static final ResourceLocation ARROW_SPRITE =
            ResourceLocation.withDefaultNamespace("container/furnace/burn_progress");

    public IndustrialMachineScreen(IndustrialMachineMenu menu, Inventory playerInventory, Component title) {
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

        // 水槽液位悬停提示
        if (this.menu.getMachineType().usesWater()) {
            int wx = this.leftPos + 9;
            int wy = this.topPos + 18;
            if (mouseX >= wx && mouseX < wx + 10 && mouseY >= wy && mouseY < wy + 52) {
                graphics.renderTooltip(this.font,
                        Component.translatable("gui.realindustry.water_tank",
                                this.menu.getWaterMb(), IndustrialMachineBlockEntity.MAX_WATER_MB),
                        mouseX, mouseY);
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        MultiblockType type = this.menu.getMachineType();

        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // 非燃料机器（如碱性氧气转炉）：把燃料槽区域用干净的 GUI 灰底遮盖，并显示“吹氧放热”状态微光
        if (!type.usesFuel()) {
            graphics.fill(x + 35, y + 36, x + 53, y + 71, 0xFFC6C6C6);
        } else if (this.menu.isLit()) {
            int flame = this.menu.getLitScaled(14);
            graphics.blitSprite(LIT_SPRITE, 14, 14, 0, 14 - flame, x + 37, y + 37 + 14 - flame, 14, flame);
        }

        // 无辅助槽机器（非模具且非水洗）：遮盖辅助槽位保持画面整洁
        if (!type.usesMold() && !type.usesWater()) {
            graphics.fill(x + 65, y + 53, x + 83, y + 71, 0xFFC6C6C6);
        }

        // 需水机器：左侧绘制 10x52 工业液位槽与清澈水面填充
        if (type.usesWater()) {
            int wx = x + 9;
            int wy = y + 18;
            graphics.fill(wx - 1, wy - 1, wx + 11, wy + 53, 0xFF373737);
            graphics.fill(wx, wy, wx + 10, wy + 52, 0xFF8B8B8B);
            int filled = this.menu.getWaterScaled(52);
            if (filled > 0) {
                graphics.fill(wx, wy + 52 - filled, wx + 10, wy + 52, 0xFF2E86DE);
                graphics.fill(wx + 1, wy + 52 - filled, wx + 3, wy + 52, 0xFF54A0FF);
            }
            // 刻度线
            for (int tick = 13; tick < 52; tick += 13) {
                graphics.fill(wx + 6, wy + tick, wx + 10, wy + tick + 1, 0x991E272E);
            }
        }

        // 加工进度箭头（精准对齐 24x16 原版精灵，距主产物框留足 5px）
        int prog = this.menu.getProgressScaled(24);
        if (prog > 0) {
            graphics.blitSprite(ARROW_SPRITE, 24, 16, 0, 0, x + 86, y + 35, prog, 16);
        }
    }
}
