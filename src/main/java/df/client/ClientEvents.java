package df.client;

import df.RealIndustry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = RealIndustry.MODID, value = Dist.CLIENT)
public final class ClientEvents {

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(RealIndustry.OIL_PUMP_MENU.get(), OilPumpScreen::new);
        event.register(RealIndustry.COKE_OVEN_MENU.get(), CokeOvenScreen::new);
        event.register(RealIndustry.BLAST_FURNACE_MENU.get(), BlastFurnaceScreen::new);
    }
}
