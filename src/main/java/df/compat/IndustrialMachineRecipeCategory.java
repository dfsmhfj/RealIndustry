package df.compat;

import df.RealIndustry;
import df.multiblock.IndustrialMachineBlockEntity;
import df.multiblock.MultiblockType;
import df.registry.ModRecipes;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 通用多方块工业机器 JEI 配方展示分类：
 * 自动适配 1~3 输入、永久模具槽、耗水量提示、主产物 + 概率副产物与耗时。
 */
public class IndustrialMachineRecipeCategory implements IRecipeCategory<ModRecipes.MachineRecipe> {

    private static final int WIDTH = 152;
    private static final int HEIGHT = 62;

    private final MultiblockType machineType;
    private final RecipeType<ModRecipes.MachineRecipe> recipeType;
    private final IDrawable icon;
    private final IDrawableStatic slotBg;
    private final IDrawableStatic outputSlotBg;
    private final IDrawableStatic arrowBg;
    private final IDrawableAnimated arrow;

    public IndustrialMachineRecipeCategory(MultiblockType machineType, RecipeType<ModRecipes.MachineRecipe> recipeType, IGuiHelper guiHelper) {
        this.machineType = machineType;
        this.recipeType = recipeType;
        this.icon = guiHelper.drawableBuilder(
                ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/" + machineType.id() + "_front.png"),
                0, 0, 16, 16
        ).setTextureSize(16, 16).build();
        this.slotBg = guiHelper.getSlotDrawable();
        this.outputSlotBg = guiHelper.getOutputSlot();
        this.arrowBg = guiHelper.getRecipeArrow();
        this.arrow = guiHelper.createAnimatedRecipeArrow(80);
    }

    @Override
    public RecipeType<ModRecipes.MachineRecipe> getRecipeType() {
        return this.recipeType;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(this.machineType.translationKey());
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ModRecipes.MachineRecipe recipe, IFocusGroup focuses) {
        List<ModRecipes.InputSpec> ins = recipe.inputs();
        for (int i = 0; i < ins.size() && i < 3; i++) {
            ModRecipes.InputSpec spec = ins.get(i);
            ItemStack[] raw = spec.ingredient().getItems();
            ItemStack[] sized = new ItemStack[raw.length];
            for (int k = 0; k < raw.length; k++) {
                sized[k] = raw[k].copyWithCount(spec.count());
            }
            builder.addInputSlot(6 + i * 20, 8).addItemStacks(List.of(sized));
        }

        if (recipe.mold() != null) {
            builder.addSlot(RecipeIngredientRole.CATALYST, 26, 36).addItemStack(new ItemStack(recipe.mold()));
        }

        builder.addOutputSlot(102, 22).addItemStack(recipe.output());
        if (!recipe.byproduct().isEmpty()) {
            builder.addOutputSlot(128, 22).addItemStack(recipe.byproduct());
        }
    }

    @Override
    public void draw(ModRecipes.MachineRecipe recipe, IRecipeSlotsView slotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        for (int i = 0; i < 3; i++) {
            this.slotBg.draw(graphics, 5 + i * 20, 7);
        }
        if (recipe.mold() != null) {
            this.slotBg.draw(graphics, 25, 35);
        }
        this.outputSlotBg.draw(graphics, 97, 17);
        this.slotBg.draw(graphics, 127, 21);

        this.arrowBg.draw(graphics, 69, 22);
        this.arrow.draw(graphics, 69, 22);

        var font = Minecraft.getInstance().font;
        String timeStr = String.format("%.1fs", recipe.processTime() / 20.0);
        graphics.drawString(font, timeStr, 81 - font.width(timeStr) / 2, 42, 0xFF707070, false);

        int totalFe = recipe.processTime() * this.machineType.fePerTick();
        Component feComp = Component.translatable("jei.realindustry.fe_cost", totalFe, this.machineType.fePerTick());
        graphics.drawString(font, feComp, 6, 48, 0xFF0E9F6E, false);

        if (recipe.waterCost() > 0) {
            String wStr = recipe.waterCost() + "mB";
            graphics.drawString(font, wStr, 6, 37, 0xFF2E86DE, false);
        }

        if (!recipe.byproduct().isEmpty() && recipe.byproductChance() < 1.0F) {
            String pct = Math.round(recipe.byproductChance() * 100) + "%";
            graphics.drawString(font, pct, 136 - font.width(pct) / 2, 43, 0xFF555555, false);
        }
    }
}
