package df;

import com.mojang.logging.LogUtils;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.SimpleTier;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.world.inventory.MenuType;
import java.util.function.Supplier;
import org.slf4j.Logger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;

@Mod(RealIndustry.MODID)
public class RealIndustry {
    public static final String MODID = "realindustry";
    private static final Logger LOGGER = LogUtils.getLogger();

    // 创建注册器
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // 注册方块 - 塑胶的颜色请放在名称后面
    public static final DeferredBlock<Block> PLASTIC_BLOCK_GREEN = BLOCKS.register("plastic_block_green",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(2.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> PLASTIC_BLOCK_WHITE = BLOCKS.register("plastic_block_white",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(2.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> PLASTIC_BLOCK_RED = BLOCKS.register("plastic_block_red",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(2.0f)
                    .requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> CRUDE_OIL_BEDROCK = BLOCKS.register("crude_oil_bedrock",
            () -> new CrudeOilBedrock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0f,3600000.0F)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrudeOilBedrockEntity>> CRUDE_OIL_BE =
            BLOCK_ENTITIES.register("crude_oil_bedrock", () -> BlockEntityType.Builder.of(
                    CrudeOilBedrockEntity::new,
                    CRUDE_OIL_BEDROCK.get()
            ).build(null));

    // 抽油机
    public static final DeferredBlock<Block> OIL_PUMP = BLOCKS.register("oil_pump",
            () -> new OilPumpBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 6.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredItem<BlockItem> OIL_PUMP_ITEM = ITEMS.registerSimpleBlockItem(OIL_PUMP);

    // 工业扳手
    public static final DeferredItem<Item> WRENCH = ITEMS.register("wrench",
            () -> new WrenchItem(new Item.Properties().stacksTo(1)));

    // 耐火砖坯、耐火砖与耐火砖块（沿用原版砖块属性，略微提升硬度与抗爆性）
    public static final DeferredItem<Item> UNFIRED_FIREBRICK = ITEMS.registerSimpleItem("unfired_firebrick");
    public static final DeferredItem<Item> FIREBRICK = ITEMS.registerSimpleItem("firebrick");

    // 钢锭与钢块
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");

    public static final DeferredBlock<Block> STEEL_BLOCK = BLOCKS.register("steel_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                    .sound(SoundType.METAL)
                    .strength(5.5f, 8.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredItem<BlockItem> STEEL_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(STEEL_BLOCK);

    // 钢制工具等级：与钻石等级完全一致（1561 耐久 / 8.0 挖掘速度 / 3.0 攻击加成 / 10 附魔 / 钻石挖掘等级）
    public static final Tier STEEL_TIER = new SimpleTier(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            1561,
            8.0F,
            3.0F,
            10,
            () -> Ingredient.of(STEEL_INGOT.get())
    );

    // 钢制盔甲材质：介于铁（总15/韧性0/倍率15）与钻石（总20/韧性2/倍率33）之间（总17/韧性1.0/倍率24）
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> STEEL_ARMOR_MATERIAL =
            ARMOR_MATERIALS.register("steel", () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
                        map.put(ArmorItem.Type.BOOTS, 2);
                        map.put(ArmorItem.Type.LEGGINGS, 6);
                        map.put(ArmorItem.Type.CHESTPLATE, 7);
                        map.put(ArmorItem.Type.HELMET, 2);
                        map.put(ArmorItem.Type.BODY, 7);
                    }),
                    10,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    () -> Ingredient.of(STEEL_INGOT.get()),
                    List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(MODID, "steel"))),
                    1.0F,
                    0.0F
            ));

    // 全套钢制工具
    public static final DeferredItem<SwordItem> STEEL_SWORD = ITEMS.register("steel_sword",
            () -> new SwordItem(STEEL_TIER, new Item.Properties().attributes(SwordItem.createAttributes(STEEL_TIER, 3, -2.4F))));
    public static final DeferredItem<PickaxeItem> STEEL_PICKAXE = ITEMS.register("steel_pickaxe",
            () -> new PickaxeItem(STEEL_TIER, new Item.Properties().attributes(PickaxeItem.createAttributes(STEEL_TIER, 1.0F, -2.8F))));
    public static final DeferredItem<AxeItem> STEEL_AXE = ITEMS.register("steel_axe",
            () -> new AxeItem(STEEL_TIER, new Item.Properties().attributes(AxeItem.createAttributes(STEEL_TIER, 5.0F, -3.0F))));
    public static final DeferredItem<ShovelItem> STEEL_SHOVEL = ITEMS.register("steel_shovel",
            () -> new ShovelItem(STEEL_TIER, new Item.Properties().attributes(ShovelItem.createAttributes(STEEL_TIER, 1.5F, -3.0F))));
    public static final DeferredItem<HoeItem> STEEL_HOE = ITEMS.register("steel_hoe",
            () -> new HoeItem(STEEL_TIER, new Item.Properties().attributes(HoeItem.createAttributes(STEEL_TIER, -3.0F, 0.0F))));

    // 全套钢制盔甲（耐久倍率 24：头 264 / 胸 384 / 腿 360 / 鞋 312）
    public static final DeferredItem<ArmorItem> STEEL_HELMET = ITEMS.register("steel_helmet",
            () -> new ArmorItem(STEEL_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(24))));
    public static final DeferredItem<ArmorItem> STEEL_CHESTPLATE = ITEMS.register("steel_chestplate",
            () -> new ArmorItem(STEEL_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(24))));
    public static final DeferredItem<ArmorItem> STEEL_LEGGINGS = ITEMS.register("steel_leggings",
            () -> new ArmorItem(STEEL_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(24))));
    public static final DeferredItem<ArmorItem> STEEL_BOOTS = ITEMS.register("steel_boots",
            () -> new ArmorItem(STEEL_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(24))));

    // 焦煤（由焦炉干馏碳类物品获得，可作为高效熔炉燃料：6400 tick = 32 个物品）
    public static final DeferredItem<Item> COKE_COAL = ITEMS.register("coke_coal",
            () -> new Item(new Item.Properties()) {
                @Override
                public int getBurnTime(ItemStack itemStack, @Nullable RecipeType<?> recipeType) {
                    return 6400;
                }
            });

    // 焦煤块（9 个焦煤合成，燃烧时间为焦煤的 10 倍：64000 tick = 320 个物品）
    public static final DeferredBlock<Block> COKE_COAL_BLOCK = BLOCKS.register("coke_coal_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(5.0f, 6.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredItem<BlockItem> COKE_COAL_BLOCK_ITEM = ITEMS.register("coke_coal_block",
            () -> new BlockItem(COKE_COAL_BLOCK.get(), new Item.Properties()) {
                @Override
                public int getBurnTime(ItemStack itemStack, @Nullable RecipeType<?> recipeType) {
                    return 64000;
                }
            });

    public static final DeferredBlock<Block> FIREBRICK_BLOCK = BLOCKS.register("firebrick_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.5f, 8.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredItem<BlockItem> FIREBRICK_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(FIREBRICK_BLOCK);

    // 焦炉多方块结构（由 3x3x3 中空耐火砖块用扳手右键组装而成，不单独注册物品，破坏掉落普通耐火砖块）
    public static final DeferredBlock<Block> COKE_OVEN_CONTROLLER = BLOCKS.register("coke_oven_controller",
            () -> new CokeOvenControllerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.5f, 8.0f)
                    .lightLevel(state -> state.getValue(CokeOvenControllerBlock.LIT) ? 13 : 0)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> COKE_OVEN_BRICK = BLOCKS.register("coke_oven_brick",
            () -> new CokeOvenBrickBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.5f, 8.0f)
                    .requiresCorrectToolForDrops()));

    // 高炉多方块结构（1 熔炉 + 31 耐火砖块 + 2 原版砖块烟囱，由扳手右键熔炉组装而成）
    public static final DeferredBlock<Block> BLAST_FURNACE_CONTROLLER = BLOCKS.register("blast_furnace_controller",
            () -> new BlastFurnaceControllerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(3.5f, 9.0f)
                    .lightLevel(state -> state.getValue(BlastFurnaceControllerBlock.LIT) ? 14 : 0)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BLAST_FURNACE_BRICK = BLOCKS.register("blast_furnace_brick",
            () -> new BlastFurnaceBrickBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.5f, 8.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BLAST_FURNACE_CHIMNEY = BLOCKS.register("blast_furnace_chimney",
            () -> new BlastFurnaceChimneyBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.0f, 6.0f)
                    .lightLevel(state -> state.getValue(BlastFurnaceChimneyBlock.LIT) ? 15 : 0)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OilPumpBlockEntity>> OIL_PUMP_BE =
            BLOCK_ENTITIES.register("oil_pump", () -> BlockEntityType.Builder.of(
                    OilPumpBlockEntity::new,
                    OIL_PUMP.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CokeOvenBlockEntity>> COKE_OVEN_BE =
            BLOCK_ENTITIES.register("coke_oven", () -> BlockEntityType.Builder.of(
                    CokeOvenBlockEntity::new,
                    COKE_OVEN_CONTROLLER.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlastFurnaceBlockEntity>> BLAST_FURNACE_BE =
            BLOCK_ENTITIES.register("blast_furnace", () -> BlockEntityType.Builder.of(
                    BlastFurnaceBlockEntity::new,
                    BLAST_FURNACE_CONTROLLER.get()
            ).build(null));

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<OilPumpMenu>> OIL_PUMP_MENU =
            MENUS.register("oil_pump", () -> IMenuTypeExtension.create(OilPumpMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<CokeOvenMenu>> COKE_OVEN_MENU =
            MENUS.register("coke_oven", () -> IMenuTypeExtension.create(CokeOvenMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<BlastFurnaceMenu>> BLAST_FURNACE_MENU =
            MENUS.register("blast_furnace", () -> IMenuTypeExtension.create(BlastFurnaceMenu::new));

    // 区块级油田数据
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);

    public static final Supplier<AttachmentType<OilField>> OIL_FIELD =
            ATTACHMENT_TYPES.register("oil_field", () -> AttachmentType.builder(() -> OilField.EMPTY)
                    .serialize(OilField.CODEC)
                    .build());


    // 注册塑料方块的物品形式
    public static final DeferredItem<BlockItem> PLASTIC_BLOCK_GREEN_ITEM = ITEMS.register("plastic_block_green",
            () -> new BlockItem(PLASTIC_BLOCK_GREEN.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> PLASTIC_BLOCK_WHITE_ITEM = ITEMS.register("plastic_block_white",
            () -> new BlockItem(PLASTIC_BLOCK_WHITE.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> PLASTIC_BLOCK_RED_ITEM = ITEMS.register("plastic_block_red",
            () -> new BlockItem(PLASTIC_BLOCK_RED.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> CRUDE_OIL_BEDROCK_ITEM = ITEMS.register("crude_oil_bedrock",
            () -> new BlockItem(CRUDE_OIL_BEDROCK.get(), new Item.Properties()));    // 注册创意标签页
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> REAL_INDUSTRY_TAB = CREATIVE_MODE_TABS.register("real_industry_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.realindustry.real_industry_tab"))
                    .icon(() -> PLASTIC_BLOCK_GREEN_ITEM.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(PLASTIC_BLOCK_GREEN_ITEM.get());
                        output.accept(PLASTIC_BLOCK_WHITE_ITEM.get());
                        output.accept(PLASTIC_BLOCK_RED_ITEM.get());
                        output.accept(CRUDE_OIL_BEDROCK_ITEM.get());
                        output.accept(OIL_PUMP_ITEM.get());
                        output.accept(UNFIRED_FIREBRICK.get());
                        output.accept(FIREBRICK.get());
                        output.accept(FIREBRICK_BLOCK_ITEM.get());
                        output.accept(COKE_COAL.get());
                        output.accept(COKE_COAL_BLOCK_ITEM.get());
                        output.accept(STEEL_INGOT.get());
                        output.accept(STEEL_BLOCK_ITEM.get());
                        output.accept(STEEL_SWORD.get());
                        output.accept(STEEL_PICKAXE.get());
                        output.accept(STEEL_AXE.get());
                        output.accept(STEEL_SHOVEL.get());
                        output.accept(STEEL_HOE.get());
                        output.accept(STEEL_HELMET.get());
                        output.accept(STEEL_CHESTPLATE.get());
                        output.accept(STEEL_LEGGINGS.get());
                        output.accept(STEEL_BOOTS.get());
                        output.accept(WRENCH.get());
                    }).build());

    public RealIndustry(IEventBus modEventBus, ModContainer modContainer) {
        // 注册到事件总线
        BLOCK_ENTITIES.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ARMOR_MATERIALS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        MENUS.register(modEventBus);
        ATTACHMENT_TYPES.register(modEventBus);

        // 注册事件监听器
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::addCreative);

        NeoForge.EVENT_BUS.register(this);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("真实工业模组初始化完成!");

        // 配置日志输出
        if (Config.logDirtBlock) {
            LOGGER.info("配置示例: 泥土方块 >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        }
        LOGGER.info(Config.magicNumberIntroduction + Config.magicNumber);
    }

    // 将方块添加到原版创意标签页
    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(PLASTIC_BLOCK_GREEN_ITEM);
            event.accept(PLASTIC_BLOCK_WHITE_ITEM);
            event.accept(PLASTIC_BLOCK_RED_ITEM);
            event.accept(CRUDE_OIL_BEDROCK_ITEM);
            event.accept(FIREBRICK_BLOCK_ITEM);
            event.accept(COKE_COAL_BLOCK_ITEM);
            event.accept(STEEL_BLOCK_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(UNFIRED_FIREBRICK);
            event.accept(FIREBRICK);
            event.accept(COKE_COAL);
            event.accept(STEEL_INGOT);
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(WRENCH);
            event.accept(STEEL_SHOVEL);
            event.accept(STEEL_PICKAXE);
            event.accept(STEEL_AXE);
            event.accept(STEEL_HOE);
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(STEEL_SWORD);
            event.accept(STEEL_HELMET);
            event.accept(STEEL_CHESTPLATE);
            event.accept(STEEL_LEGGINGS);
            event.accept(STEEL_BOOTS);
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("真实工业服务器端初始化");
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            // ...
        }
    }
}
