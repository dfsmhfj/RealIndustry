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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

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
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(RealIndustry.OIL_PUMP_MENU.get(), OilPumpScreen::new);
        event.register(RealIndustry.COKE_OVEN_MENU.get(), CokeOvenScreen::new);
        event.register(RealIndustry.BLAST_FURNACE_MENU.get(), BlastFurnaceScreen::new);
        event.register(ModBlocks.INDUSTRIAL_MACHINE_MENU.get(), IndustrialMachineScreen::new);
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
