package df.compat;

import df.BlastFurnaceBlockEntity;
import df.RealIndustry;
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
import net.minecraft.world.item.crafting.Ingredient;

/**
 * JEI 高炉配方分类：双材料槽 + 焦煤燃料槽 -> 产物槽。
 */
public class BlastFurnaceRecipeCategory implements IRecipeCategory<BlastFurnaceRecipeCategory.Recipe> {

    public static final RecipeType<Recipe> RECIPE_TYPE = RecipeType.create(RealIndustry.MODID, "blast_furnace", Recipe.class);

    private static final int WIDTH = 128;
    private static final int HEIGHT = 64;

    private final IDrawable icon;
    private final IDrawableStatic slotBg;
    private final IDrawableStatic outputSlotBg;
    private final IDrawableStatic flameBg;
    private final IDrawableAnimated flame;
    private final IDrawableStatic arrowBg;
    private final IDrawableAnimated arrow;

    public BlastFurnaceRecipeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.drawableBuilder(
                ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/blast_furnace_front.png"),
                0, 0, 16, 16
        ).setTextureSize(16, 16).build();
        this.slotBg = guiHelper.getSlotDrawable();
        this.outputSlotBg = guiHelper.getOutputSlot();
        this.flameBg = guiHelper.getRecipeFlameEmpty();
        this.flame = guiHelper.createAnimatedRecipeFlame(300);
        this.arrowBg = guiHelper.getRecipeArrow();
        this.arrow = guiHelper.createAnimatedRecipeArrow(BlastFurnaceBlockEntity.DEFAULT_SMELT_TIME);
    }

    @Override
    public RecipeType<Recipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.realindustry.blast_furnace");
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
        builder.addInputSlot(10, 6).addIngredients(recipe.input1());
        builder.addInputSlot(32, 6).addIngredients(recipe.input2());
        builder.addSlot(RecipeIngredientRole.CATALYST, 21, 42).addItemStacks(List.of(
                new ItemStack(RealIndustry.COKE_COAL.get()),
                new ItemStack(RealIndustry.COKE_COAL_BLOCK_ITEM.get())
        ));
        builder.addOutputSlot(94, 24).addItemStack(recipe.output());
    }

    @Override
    public void draw(Recipe recipe, IRecipeSlotsView slotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        this.slotBg.draw(graphics, 9, 5);
        this.slotBg.draw(graphics, 31, 5);
        this.slotBg.draw(graphics, 20, 41);
        this.outputSlotBg.draw(graphics, 89, 19);

        this.flameBg.draw(graphics, 22, 25);
        this.flame.draw(graphics, 22, 25);

        this.arrowBg.draw(graphics, 57, 23);
        this.arrow.draw(graphics, 57, 23);

        String timeText = (recipe.ticks() / 20) + "s";
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, timeText, 69 - font.width(timeText) / 2, 43, 0xFF808080, false);
    }

    public record Recipe(Ingredient input1, Ingredient input2, ItemStack output, int ticks) {
    }
}
