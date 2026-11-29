package df.registry;

import df.RealIndustry;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 第二阶段原油基础：注册 FluidType、静置/流动原油、可放置液体与桶。 */
public final class ModFluids {
    private ModFluids() {
    }

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, RealIndustry.MODID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, RealIndustry.MODID);

    public static final DeferredHolder<FluidType, FluidType> CRUDE_OIL_TYPE =
            FLUID_TYPES.register("crude_oil", () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid.realindustry.crude_oil")
                    .density(900)
                    .viscosity(1400)
                    .temperature(320)
                    .sound(net.neoforged.neoforge.common.SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    .sound(net.neoforged.neoforge.common.SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> CRUDE_OIL =
            FLUIDS.register("crude_oil", () -> new BaseFlowingFluid.Source(properties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_CRUDE_OIL =
            FLUIDS.register("flowing_crude_oil", () -> new BaseFlowingFluid.Flowing(properties()));

    public static final DeferredBlock<LiquidBlock> CRUDE_OIL_BLOCK =
            RealIndustry.BLOCKS.register("crude_oil", () -> new LiquidBlock(CRUDE_OIL.get(),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_BLACK)
                            .replaceable()
                            .noCollission()
                            .strength(100.0F)
                            .noLootTable()
                            .noOcclusion()
                            .liquid()
                            .pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<BucketItem> CRUDE_OIL_BUCKET =
            RealIndustry.ITEMS.register("crude_oil_bucket", () -> new BucketItem(CRUDE_OIL.get(),
                    new net.minecraft.world.item.Item.Properties()
                            .craftRemainder(Items.BUCKET)
                            .stacksTo(1)));

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(CRUDE_OIL_TYPE, CRUDE_OIL, FLOWING_CRUDE_OIL)
                .block(CRUDE_OIL_BLOCK)
                .bucket(CRUDE_OIL_BUCKET)
                .tickRate(12)
                .levelDecreasePerBlock(2)
                .slopeFindDistance(3)
                .explosionResistance(100.0F);
    }

    public static void init() {
    }
}
