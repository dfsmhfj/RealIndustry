package df.client;

import df.RealIndustry;
import df.block.PlasticBlock;
import df.block.PlasticColor;
import df.item.EngineerManualItem;
import df.item.PlasticBlockItem;
import df.multiblock.MultiblockPartBlock;
import df.multiblock.MultiblockPartRole;
import df.registry.ModBlocks;
import df.registry.ModPlastics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterNamedRenderTypesEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = RealIndustry.MODID, value = Dist.CLIENT)
public final class ClientEvents {

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        EngineerManualItem.setClientOpenHandler(() ->
                Minecraft.getInstance().setScreen(new EngineerManualScreen()));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.INDUSTRIAL_TANK_BE.get(), IndustrialTankRenderer::new);
    }

    @SubscribeEvent
    public static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(IndustrialTankModelLoader.ID, new IndustrialTankModelLoader());
        event.register(IndustrialPipeModelLoader.ID, new IndustrialPipeModelLoader());
    }

    @SubscribeEvent
    public static void registerNamedRenderTypes(RegisterNamedRenderTypesEvent event) {
        event.register(
                ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "emissive_cutout"),
                RenderType.cutout(),
                NeoForgeRenderTypes.ITEM_UNSORTED_UNLIT_TRANSLUCENT.get()
        );
    }

    @SubscribeEvent
    public static void registerFluidExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public net.minecraft.resources.ResourceLocation getStillTexture() {
                return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "block/crude_oil_still");
            }

            @Override
            public net.minecraft.resources.ResourceLocation getFlowingTexture() {
                return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "block/crude_oil_flow");
            }

            @Override
            public int getTintColor() {
                return 0xFF4A3C2C;
            }
        }, df.registry.ModFluids.CRUDE_OIL_TYPE.get());
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(RealIndustry.OIL_PUMP_MENU.get(), OilPumpScreen::new);
        event.register(ModBlocks.WATER_PUMP_MENU.get(), WaterPumpScreen::new);
        event.register(RealIndustry.COKE_OVEN_MENU.get(), CokeOvenScreen::new);
        event.register(RealIndustry.BLAST_FURNACE_MENU.get(), BlastFurnaceScreen::new);
        event.register(ModBlocks.INDUSTRIAL_MACHINE_MENU.get(), IndustrialMachineScreen::new);
        event.register(ModBlocks.INDUSTRIAL_TANK_MENU.get(), IndustrialTankScreen::new);
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> {
            if (tintIndex == 0) {
                return state.hasProperty(PlasticBlock.COLOR)
                        ? state.getValue(PlasticBlock.COLOR).getArgb()
                        : PlasticColor.WHITE.getArgb();
            }
            return 0xFFFFFFFF;
        }, ModPlastics.PLASTIC_BLOCK.get());
        // 洗矿机顶部水槽使用原版动态水贴图 + 生物群系原版水色着色器
        event.register((state, level, pos, tintIndex) -> {
            if (tintIndex == 0
                    && state.hasProperty(MultiblockPartBlock.ROLE)
                    && state.getValue(MultiblockPartBlock.ROLE) == MultiblockPartRole.WATER_BASIN) {
                return (level != null && pos != null)
                        ? BiomeColors.getAverageWaterColor(level, pos)
                        : 0x3F76E4;
            }
            return 0xFFFFFFFF;
        }, ModBlocks.MULTIBLOCK_PART.get());
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) ->
                tintIndex == 0 ? PlasticBlockItem.getColor(stack).getArgb() : 0xFFFFFFFF,
                ModPlastics.PLASTIC_BLOCK_ITEM.get());
    }
}
