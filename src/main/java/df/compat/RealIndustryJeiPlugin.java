package df.compat;

import df.CokeOvenBlockEntity;
import df.RealIndustry;
import df.client.BlastFurnaceScreen;
import df.client.CokeOvenScreen;
import df.client.IndustrialMachineScreen;
import df.item.PlasticBlockItem;
import df.multiblock.MultiblockType;
import df.registry.ModPlastics;
import df.registry.ModRecipes;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 真实工业全量 JEI 软兼容插件：
 * 自动注册焦炉、高炉及全部 5 台真实比例多方块工业机器（共 7 大工艺分类）的配方、催化剂与进度条点击跳转。
 */
@JeiPlugin
public class RealIndustryJeiPlugin implements IModPlugin {

    private static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "jei_plugin");

    public static final Map<MultiblockType, RecipeType<ModRecipes.MachineRecipe>> MACHINE_TYPES = new EnumMap<>(MultiblockType.class);

    static {
        for (MultiblockType type : MultiblockType.values()) {
            MACHINE_TYPES.put(type, RecipeType.create(RealIndustry.MODID, type.id(), ModRecipes.MachineRecipe.class));
        }
    }

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(ModPlastics.PLASTIC_BLOCK_ITEM.get(), new ISubtypeInterpreter<>() {
            @Override
            public Object getSubtypeData(ItemStack ingredient, UidContext context) {
                return PlasticBlockItem.getColor(ingredient).getSerializedName();
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
                return PlasticBlockItem.getColor(ingredient).getSerializedName();
            }
        });
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new CokeOvenRecipeCategory(guiHelper),
                new BlastFurnaceRecipeCategory(guiHelper)
        );
        for (MultiblockType type : MultiblockType.values()) {
            registration.addRecipeCategories(
                    new IndustrialMachineRecipeCategory(type, MACHINE_TYPES.get(type), guiHelper)
            );
        }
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

        registration.addRecipes(BlastFurnaceRecipeCategory.RECIPE_TYPE, ModRecipes.getBlastRecipes());

        for (MultiblockType type : MultiblockType.values()) {
            registration.addRecipes(MACHINE_TYPES.get(type), ModRecipes.getRecipes(type));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(RealIndustry.FIREBRICK_BLOCK_ITEM.get()), CokeOvenRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(RealIndustry.FIREBRICK_BLOCK_ITEM.get()), BlastFurnaceRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.FURNACE), BlastFurnaceRecipeCategory.RECIPE_TYPE);

        for (MultiblockType type : MultiblockType.values()) {
            var rType = MACHINE_TYPES.get(type);
            var anchor = type.anchorRequiredBlock();
            if (anchor != null) {
                registration.addRecipeCatalyst(new ItemStack(anchor), rType);
            }
            registration.addRecipeCatalyst(new ItemStack(RealIndustry.WRENCH.get()), rType);
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(CokeOvenScreen.class, 79, 35, 24, 16, CokeOvenRecipeCategory.RECIPE_TYPE);
        registration.addRecipeClickArea(BlastFurnaceScreen.class, 80, 34, 24, 16, BlastFurnaceRecipeCategory.RECIPE_TYPE);

        // 动态按当前打开的机器界面绑定对应机种的 JEI 进度条点击区域
        registration.addGuiContainerHandler(IndustrialMachineScreen.class, new IGuiContainerHandler<>() {
            @Override
            public java.util.Collection<IGuiClickableArea> getGuiClickableAreas(
                    IndustrialMachineScreen screen, double guiMouseX, double guiMouseY) {
                MultiblockType type = screen.getMenu().getMachineType();
                RecipeType<ModRecipes.MachineRecipe> rType = MACHINE_TYPES.get(type);
                return List.of(IGuiClickableArea.createBasic(86, 35, 24, 16, rType));
            }
        });
    }
}
