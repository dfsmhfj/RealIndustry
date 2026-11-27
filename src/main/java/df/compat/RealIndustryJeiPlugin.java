package df.compat;

import df.BlastFurnaceBlockEntity;
import df.CokeOvenBlockEntity;
import df.RealIndustry;
import df.client.BlastFurnaceScreen;
import df.client.CokeOvenScreen;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 真实工业 JEI 可选兼容插件：展示焦炉与高炉配方，支持点击 GUI 进度箭头直接查看配方。
 */
@JeiPlugin
public class RealIndustryJeiPlugin implements IModPlugin {

    private static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new CokeOvenRecipeCategory(guiHelper),
                new BlastFurnaceRecipeCategory(guiHelper)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(CokeOvenRecipeCategory.RECIPE_TYPE, List.of(
                new CokeOvenRecipeCategory.Recipe(
                        Ingredient.of(ItemTags.COALS),
                        new ItemStack(RealIndustry.COKE_COAL.get(), 1),
                        CokeOvenBlockEntity.PROCESS_TIME
                )
        ));

        registration.addRecipes(BlastFurnaceRecipeCategory.RECIPE_TYPE, List.of(
                new BlastFurnaceRecipeCategory.Recipe(
                        Ingredient.of(Items.IRON_INGOT),
                        Ingredient.of(ItemTags.COALS),
                        new ItemStack(RealIndustry.STEEL_INGOT.get(), 1),
                        BlastFurnaceBlockEntity.DEFAULT_SMELT_TIME
                )
        ));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(RealIndustry.FIREBRICK_BLOCK_ITEM.get()), CokeOvenRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(RealIndustry.FIREBRICK_BLOCK_ITEM.get()), BlastFurnaceRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.FURNACE), BlastFurnaceRecipeCategory.RECIPE_TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(CokeOvenScreen.class, 79, 35, 24, 16, CokeOvenRecipeCategory.RECIPE_TYPE);
        registration.addRecipeClickArea(BlastFurnaceScreen.class, 84, 34, 24, 16, BlastFurnaceRecipeCategory.RECIPE_TYPE);
    }
}
