package df.client;

import df.RealIndustry;
import df.multiblock.MultiblockType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * 《真实工业工程指南》纯客户端交互式逐层蓝图浏览器：
 * 收录全部 7 台第一阶段多方块工业机器（焦炉 + 高炉 + 5 台真实比例多方块），
 * 支持切换机器、切换逐层俯视网格、悬停查看每格精确方块名、标示扳手右键锚点以及整机材料清单统计。
 */
public class EngineerManualScreen extends Screen {

    private record Entry(
            String id,
            String titleKey,
            String descKey,
            int width, int height, int depth,
            int anchorX, int anchorY, int anchorZ,
            String[][] layers,
            java.util.function.Function<Character, Block> resolver,
            Map<Block, Integer> materials
    ) {
    }

    private final List<Entry> entries = new ArrayList<>();
    private int selectedIdx = 0;
    private int currentLayer = 0;
    private Button prevLayerBtn;
    private Button nextLayerBtn;

    private int panelLeft;
    private int panelTop;
    private static final int PANEL_W = 356;
    private static final int PANEL_H = 226;
    private static final int NAV_START_Y = 24;
    private static final int NAV_STEP_Y = 24;
    private static final int NAV_BTN_H = 20;

    public EngineerManualScreen() {
        super(Component.translatable("item.realindustry.engineer_manual"));
        buildEntries();
    }

    private void buildEntries() {
        // 1. 焦炉 (3x3x3 中空)
        String[][] cokeLayers = {
                {"FFF", "FFF", "FFF"},
                {"FFF", "F F", "FFF"},
                {"FFF", "FFF", "FFF"}
        };
        Map<Block, Integer> cokeMats = new LinkedHashMap<>();
        cokeMats.put(RealIndustry.FIREBRICK_BLOCK.get(), 26);
        entries.add(new Entry("coke_oven", "container.realindustry.coke_oven", "manual.realindustry.coke_oven.desc",
                3, 3, 3, 1, 1, 0, cokeLayers, c -> c == 'F' ? RealIndustry.FIREBRICK_BLOCK.get() : Blocks.AIR, cokeMats));

        // 2. 高炉 (3x6x3)
        String[][] blastLayers = {
                {"FUF", "F F", "FFF"},
                {"FFF", "F F", "FFF"},
                {"FFF", "F F", "FFF"},
                {"FFF", "FFF", "FFF"},
                {"...", ".R.", "..."},
                {"...", ".R.", "..."}
        };
        Map<Block, Integer> blastMats = new LinkedHashMap<>();
        blastMats.put(Blocks.FURNACE, 1);
        blastMats.put(RealIndustry.FIREBRICK_BLOCK.get(), 32);
        blastMats.put(Blocks.BRICKS, 2);
        entries.add(new Entry("blast_furnace", "container.realindustry.blast_furnace", "manual.realindustry.blast_furnace.desc",
                3, 6, 3, 1, 0, 0, blastLayers,
                c -> switch (c) {
                    case 'F' -> RealIndustry.FIREBRICK_BLOCK.get();
                    case 'U' -> Blocks.FURNACE;
                    case 'R' -> Blocks.BRICKS;
                    default -> Blocks.AIR;
                }, blastMats));

        // 3~7. 5 台新增真实比例多方块机器（直接共享 MultiblockType 单一真相源）
        for (MultiblockType t : MultiblockType.values()) {
            String[][] raw = new String[t.height()][t.depth()];
            for (int ry = 0; ry < t.height(); ry++) {
                for (int rz = 0; rz < t.depth(); rz++) {
                    StringBuilder sb = new StringBuilder(t.width());
                    for (int rx = 0; rx < t.width(); rx++) {
                        sb.append(t.charAt(rx, ry, rz));
                    }
                    raw[ry][rz] = sb.toString();
                }
            }
            entries.add(new Entry(
                    t.id(),
                    t.translationKey(),
                    "manual.realindustry." + t.id() + ".desc",
                    t.width(), t.height(), t.depth(),
                    t.anchorX(), t.anchorY(), t.anchorZ(),
                    raw,
                    MultiblockType::blockForSymbol,
                    t.materialCounts()
            ));
        }
    }

    @Override
    protected void init() {
        super.init();
        this.panelLeft = (this.width - PANEL_W) / 2;
        this.panelTop = (this.height - PANEL_H) / 2;

        // 左侧 7 台机器目录按钮
        for (int i = 0; i < entries.size(); i++) {
            final int idx = i;
            Entry e = entries.get(i);
            this.addRenderableWidget(Button.builder(Component.translatable(e.titleKey()), b -> {
                this.selectedIdx = idx;
                this.currentLayer = 0;
                updateLayerButtons();
            }).bounds(panelLeft + 8, panelTop + NAV_START_Y + i * NAV_STEP_Y, 98, NAV_BTN_H).build());
        }

        // 右侧切层按钮
        this.prevLayerBtn = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            if (this.currentLayer > 0) {
                this.currentLayer--;
                updateLayerButtons();
            }
        }).bounds(panelLeft + 116, panelTop + 56, 18, 16).build());

        this.nextLayerBtn = this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            Entry e = entries.get(selectedIdx);
            if (this.currentLayer < e.height() - 1) {
                this.currentLayer++;
                updateLayerButtons();
            }
        }).bounds(panelLeft + 206, panelTop + 56, 18, 16).build());

        updateLayerButtons();
    }

    private void updateLayerButtons() {
        Entry e = entries.get(selectedIdx);
        if (this.prevLayerBtn != null) this.prevLayerBtn.active = this.currentLayer > 0;
        if (this.nextLayerBtn != null) this.nextLayerBtn.active = this.currentLayer < e.height() - 1;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // MC 1.21：先让父类完成全屏背景模糊与暗幕，再在其上绘制清晰锐利的指南底板与标题栏
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(panelLeft - 2, panelTop - 2, panelLeft + PANEL_W + 2, panelTop + PANEL_H + 2, 0xFF1F242B);
        graphics.fill(panelLeft, panelTop, panelLeft + PANEL_W, panelTop + PANEL_H, 0xFF2D333B);
        graphics.fill(panelLeft + 112, panelTop + 20, panelLeft + PANEL_W - 8, panelTop + PANEL_H - 8, 0xFF22272E);
        graphics.drawString(this.font, Component.translatable("item.realindustry.engineer_manual"),
                panelLeft + 10, panelTop + 7, 0xFFF0B429, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        // 选中高亮指示条
        int selY = panelTop + NAV_START_Y + selectedIdx * NAV_STEP_Y;
        graphics.fill(panelLeft + 5, selY, panelLeft + 7, selY + NAV_BTN_H, 0xFFF0B429);

        Entry entry = entries.get(selectedIdx);
        int rx0 = panelLeft + 118;
        int ry0 = panelTop + 26;

        // 机器名 + 尺寸
        Component nameComp = Component.translatable(entry.titleKey());
        String dimText = entry.width() + "x" + entry.height() + "x" + entry.depth();
        graphics.drawString(this.font, nameComp, rx0, ry0, 0xFFFFFFFF, false);
        graphics.drawString(this.font, dimText, panelLeft + PANEL_W - 14 - this.font.width(dimText), ry0, 0xFF8BE9FD, false);

        // 工艺与原型简述（自动换行最多两行）
        graphics.drawWordWrap(this.font, Component.translatable(entry.descKey()), rx0, ry0 + 11, 224, 0xFFB0BAC5);

        // 层数文字
        String layerLabel = Component.translatable("manual.realindustry.layer", currentLayer + 1, entry.height()).getString();
        graphics.drawString(this.font, layerLabel, panelLeft + 170 - this.font.width(layerLabel) / 2, panelTop + 60, 0xFFFFE082, false);

        // 绘制当前层俯视网格（前侧 rz=0 在最下方，贴合玩家站在机器正面看！）
        int cell = entry.width() >= 7 ? 20 : 22;
        int gridW = entry.width() * cell;
        int gridH = entry.depth() * cell;
        int gx = panelLeft + 118 + (224 - gridW) / 2;
        int gy = panelTop + 78 + Math.max(0, (70 - gridH) / 2);

        Component hoveredTooltip = null;
        String[] layerRows = entry.layers()[currentLayer];
        for (int rz = 0; rz < entry.depth(); rz++) {
            // rz = depth-1（背面）画在上排，rz = 0（正面）画在下排
            int drawRow = (entry.depth() - 1) - rz;
            for (int rx = 0; rx < entry.width(); rx++) {
                char c = layerRows[rz].charAt(rx);
                int cx = gx + rx * cell;
                int cy = gy + drawRow * cell;

                boolean isAnchor = (rx == entry.anchorX() && currentLayer == entry.anchorY() && rz == entry.anchorZ());
                int bg = switch (c) {
                    case '.' -> 0xFF1A1E24;
                    case ' ' -> 0xFF28303A;
                    default -> 0xFF39424E;
                };
                graphics.fill(cx + 1, cy + 1, cx + cell - 1, cy + cell - 1, bg);
                if (isAnchor) {
                    // 金橙色边框标示“扳手右键主控锚点”
                    graphics.fill(cx, cy, cx + cell, cy + 1, 0xFFFFB703);
                    graphics.fill(cx, cy + cell - 1, cx + cell, cy + cell, 0xFFFFB703);
                    graphics.fill(cx, cy, cx + 1, cy + cell, 0xFFFFB703);
                    graphics.fill(cx + cell - 1, cy, cx + cell, cy + cell, 0xFFFFB703);
                }

                if (c != '.' && c != ' ') {
                    Block b = entry.resolver().apply(c);
                    if (b != null && b != Blocks.AIR) {
                        ItemStack icon = new ItemStack(b);
                        int off = (cell - 16) / 2;
                        graphics.renderItem(icon, cx + off, cy + off);
                        if (mouseX >= cx && mouseX < cx + cell && mouseY >= cy && mouseY < cy + cell) {
                            hoveredTooltip = isAnchor
                                    ? Component.translatable("manual.realindustry.anchor_tip", b.getName())
                                    : b.getName();
                        }
                    }
                } else if (c == ' ') {
                    graphics.drawString(this.font, "o", cx + cell / 2 - 2, cy + cell / 2 - 4, 0xFF6B7785, false);
                    if (mouseX >= cx && mouseX < cx + cell && mouseY >= cy && mouseY < cy + cell) {
                        hoveredTooltip = Component.translatable("hint.realindustry.air");
                    }
                }
            }
        }

        // 正面方位标示
        Component frontTip = Component.translatable("manual.realindustry.front_label");
        graphics.drawString(this.font, frontTip, gx + (gridW - this.font.width(frontTip)) / 2, gy + gridH + 3, 0xFFFFB703, false);

        // 底部材料精确清单
        int matY = panelTop + 164;
        graphics.fill(panelLeft + 116, matY - 3, panelLeft + PANEL_W - 12, matY - 2, 0xFF3A4451);
        graphics.drawString(this.font, Component.translatable("manual.realindustry.materials"), rx0, matY, 0xFFCFD8DC, false);

        int col = 0;
        int row = 0;
        for (Map.Entry<Block, Integer> me : entry.materials().entrySet()) {
            int mx = rx0 + col * 74;
            int my = matY + 12 + row * 19;
            ItemStack st = new ItemStack(me.getKey(), 1);
            graphics.renderItem(st, mx, my);
            graphics.drawString(this.font, "x" + me.getValue(), mx + 18, my + 5, 0xFFE6EDF3, false);
            if (mouseX >= mx && mouseX < mx + 68 && mouseY >= my && mouseY < my + 16) {
                hoveredTooltip = Component.literal(me.getKey().getName().getString() + " x" + me.getValue());
            }
            col++;
            if (col >= 3) {
                col = 0;
                row++;
            }
        }

        if (hoveredTooltip != null) {
            graphics.renderTooltip(this.font, hoveredTooltip, mouseX, mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
