package df.registry;

import df.RealIndustry;
import df.block.PlasticBlock;
import df.block.PlasticColor;
import df.item.PlasticBlockItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 64 色动态着色塑料建材注册表与专属创造模式标签页。
 */
public final class ModPlastics {

    private ModPlastics() {
    }

    public static final DeferredBlock<PlasticBlock> PLASTIC_BLOCK = RealIndustry.BLOCKS.register("plastic_block",
            () -> new PlasticBlock(BlockBehaviour.Properties.of()
                    .mapColor(state -> state.getValue(PlasticBlock.COLOR).getMapColor())
                    .instrument(NoteBlockInstrument.BASS)
                    .sound(SoundType.CALCITE)
                    .strength(1.5f, 3.0f)));

    public static final DeferredItem<PlasticBlockItem> PLASTIC_BLOCK_ITEM = RealIndustry.ITEMS.register("plastic_block",
            () -> new PlasticBlockItem(PLASTIC_BLOCK.get(), new Item.Properties()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> REAL_INDUSTRY_PLASTIC_TAB =
            RealIndustry.CREATIVE_MODE_TABS.register("real_industry_plastic_tab",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.realindustry.plastic_tab"))
                            .icon(() -> PlasticBlockItem.createStack(PlasticColor.RED))
                            .displayItems((parameters, output) -> {
                                for (PlasticColor color : PlasticColor.values()) {
                                    output.accept(PlasticBlockItem.createStack(color));
                                }
                            })
                            .build());

    public static void init() {
    }
}
