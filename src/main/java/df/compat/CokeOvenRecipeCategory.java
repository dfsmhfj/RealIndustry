package df.compat;

import df.CokeOvenBlockEntity;
import df.RealIndustry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * JEI 焦炉配方分类：#minecraft:coals -> 焦煤（20s）。
 */
public class CokeOvenRecipeCategory implements IRecipeCategory<CokeOvenRecipeCategory.Recipe> {

    public static final RecipeType<Recipe> RECIPE_TYPE = RecipeType.create(RealIndustry.MODID, "coke_oven", Recipe.class);

    private static final int WIDTH = 110;
    private static final int HEIGHT = 42;

    private final IDrawable icon;
    private final IDrawableStatic slotBg;
    private final IDrawableStatic outputSlotBg;
    private final IDrawableStatic arrowBg;
    private final IDrawableAnimated arrow;

    public CokeOvenRecipeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.drawableBuilder(
                ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/coke_oven_front.png"),
                0, 0, 16, 16
        ).setTextureSize(16, 16).build();
        this.slotBg = guiHelper.getSlotDrawable();
        this.outputSlotBg = guiHelper.getOutputSlot();
        this.arrowBg = guiHelper.getRecipeArrow();
        this.arrow = guiHelper.createAnimatedRecipeArrow(CokeOvenBlockEntity.PROCESS_TIME);
    }

    @Override
    public RecipeType<Recipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.realindustry.coke_oven");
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
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(14, 12).addIngredients(recipe.input());
        builder.addOutputSlot(76, 12).addItemStack(recipe.output());
    }

    @Override
    public void draw(Recipe recipe, IRecipeSlotsView slotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        this.slotBg.draw(graphics, 13, 11);
        this.outputSlotBg.draw(graphics, 71, 7);
        this.arrowBg.draw(graphics, 40, 12);
        this.arrow.draw(graphics, 40, 12);

        String timeText = (recipe.ticks() / 20) + "s";
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, timeText, 52 - font.width(timeText) / 2, 31, 0xFF808080, false);
    }

    public record Recipe(Ingredient input, ItemStack output, int ticks) {
    }
}
