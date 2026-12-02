package df.registry;

import df.RealIndustry;
import df.block.BatteryBlock;
import df.block.BatteryBlockEntity;
import df.block.CreativeBatteryBlock;
import df.block.CreativeBatteryBlockEntity;
import df.block.ElectricWireBlock;
import df.block.ElectricWireBlockEntity;
import df.block.IndustrialPipeBlock;
import df.block.IndustrialPipeBlockEntity;
import df.block.IndustrialTankBlock;
import df.block.IndustrialTankBlockEntity;
import df.block.IndustrialTankPartBlock;
import df.block.KilnPortBlock;
import df.block.SteelScaffoldingBlock;
import df.block.WaterPumpBlock;
import df.block.WaterPumpBlockEntity;
import df.item.BatteryBlockItem;
import df.item.CreativeBatteryBlockItem;
import df.multiblock.IndustrialMachineBlockEntity;
import df.multiblock.IndustrialMachineMenu;
import df.multiblock.MultiblockControllerBlock;
import df.multiblock.MultiblockPartBlock;
import df.multiblock.MultiblockPartBlockEntity;
import df.multiblock.MultiblockPortBlock;
import df.multiblock.MultiblockType;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 第一阶段自然矿石、工业建材、工程结构块、3D 管道与 5 台真实比例多方块机器注册表。
 */
public final class ModBlocks {

    private ModBlocks() {
    }

    private static DeferredBlock<Block> registerWithItem(String name, java.util.function.Supplier<Block> supplier) {
        DeferredBlock<Block> block = RealIndustry.BLOCKS.register(name, supplier);
        RealIndustry.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    // === 1. 地表与浅层刚需自然矿物（Worldgen） ===
    public static final DeferredBlock<Block> LIMESTONE = registerWithItem("limestone",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(1.5f, 5.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> GYPSUM_ORE = registerWithItem("gypsum_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(1.8f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> TIN_ORE = registerWithItem("tin_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(3.0f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> DEEPSLATE_TIN_ORE = registerWithItem("deepslate_tin_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.DEEPSLATE)
                    .strength(4.5f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> SULFUR_ORE = registerWithItem("sulfur_ore",
            () -> new DropExperienceBlock(UniformInt.of(1, 3), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.5f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> DEEPSLATE_SULFUR_ORE = registerWithItem("deepslate_sulfur_ore",
            () -> new DropExperienceBlock(UniformInt.of(1, 3), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.DEEPSLATE)
                    .strength(4.0f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> GALENA_ORE = registerWithItem("galena_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(3.0f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> DEEPSLATE_GALENA_ORE = registerWithItem("deepslate_galena_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.DEEPSLATE)
                    .strength(4.5f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BAUXITE_ORE = registerWithItem("bauxite_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.8f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> DEEPSLATE_BAUXITE_ORE = registerWithItem("deepslate_bauxite_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.DEEPSLATE)
                    .strength(4.2f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> SILVER_ORE = registerWithItem("silver_ore",
            () -> new DropExperienceBlock(UniformInt.of(1, 3), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(3.2f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> DEEPSLATE_SILVER_ORE = registerWithItem("deepslate_silver_ore",
            () -> new DropExperienceBlock(UniformInt.of(1, 3), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.DEEPSLATE)
                    .strength(4.8f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> TITANIUM_ORE = registerWithItem("titanium_ore",
            () -> new DropExperienceBlock(UniformInt.of(2, 4), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(4.0f, 4.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> DEEPSLATE_TITANIUM_ORE = registerWithItem("deepslate_titanium_ore",
            () -> new DropExperienceBlock(UniformInt.of(2, 4), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.DEEPSLATE)
                    .strength(5.5f, 4.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> PLATINUM_ORE = registerWithItem("platinum_ore",
            () -> new DropExperienceBlock(UniformInt.of(2, 5), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(4.5f, 5.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> DEEPSLATE_PLATINUM_ORE = registerWithItem("deepslate_platinum_ore",
            () -> new DropExperienceBlock(UniformInt.of(2, 5), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.DEEPSLATE)
                    .strength(6.0f, 5.0f)
                    .requiresCorrectToolForDrops()));

    // === 2. 金属储藏方块 ===
    public static final DeferredBlock<Block> TIN_BLOCK = registerWithItem("tin_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 6.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BRONZE_BLOCK = registerWithItem("bronze_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .sound(SoundType.METAL)
                    .strength(5.0f, 7.0f)
                    .requiresCorrectToolForDrops()));

    // === 3. 现代工业建材与建筑变体 ===
    public static final DeferredBlock<Block> LIMESTONE_BRICKS = registerWithItem("limestone_bricks",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.0f, 6.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> GYPSUM_BOARD = registerWithItem("gypsum_board",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.CALCITE)
                    .strength(1.2f, 3.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> INDUSTRIAL_BRICK = registerWithItem("industrial_brick",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(3.0f, 9.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> INDUSTRIAL_BRICK_STAIRS = registerWithItem("industrial_brick_stairs",
            () -> new StairBlock(INDUSTRIAL_BRICK.get().defaultBlockState(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .sound(SoundType.STONE)
                    .strength(3.0f, 9.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> INDUSTRIAL_BRICK_SLAB = registerWithItem("industrial_brick_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .sound(SoundType.STONE)
                    .strength(3.0f, 9.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> INDUSTRIAL_CONCRETE = registerWithItem("industrial_concrete",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(4.0f, 18.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> INDUSTRIAL_CONCRETE_STAIRS = registerWithItem("industrial_concrete_stairs",
            () -> new StairBlock(INDUSTRIAL_CONCRETE.get().defaultBlockState(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .sound(SoundType.STONE)
                    .strength(4.0f, 18.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> INDUSTRIAL_CONCRETE_SLAB = registerWithItem("industrial_concrete_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .sound(SoundType.STONE)
                    .strength(4.0f, 18.0f)
                    .requiresCorrectToolForDrops()));

    // === 4. 多方块通用工业工程方块 ===
    public static final DeferredBlock<Block> STEEL_SCAFFOLDING = registerWithItem("steel_scaffolding",
            () -> new SteelScaffoldingBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(3.0f, 6.0f)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> STEEL_SHEETMETAL = registerWithItem("steel_sheetmetal",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(3.5f, 7.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> LIGHT_ENGINEERING_BLOCK = registerWithItem("light_engineering_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 8.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> HEAVY_ENGINEERING_BLOCK = registerWithItem("heavy_engineering_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .sound(SoundType.METAL)
                    .strength(5.5f, 12.0f)
                    .requiresCorrectToolForDrops()));

    // === 5. 3D 自动连接工业金属管道 ===
    public static final DeferredBlock<Block> IRON_PIPE = registerWithItem("iron_pipe",
            () -> new IndustrialPipeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(2.5f, 6.0f)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BRONZE_PIPE = registerWithItem("bronze_pipe",
            () -> new IndustrialPipeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .sound(SoundType.METAL)
                    .strength(3.0f, 7.0f)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> STEEL_PIPE = registerWithItem("steel_pipe",
            () -> new IndustrialPipeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 9.0f)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> INDUSTRIAL_TANK = registerWithItem("industrial_tank",
            () -> new IndustrialTankBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 10.0f)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()));

    /** 储罐 5×3×3 体积内的实体占位方块：不可见、无掉落，只提供碰撞与交互转发。 */
    public static final DeferredBlock<Block> INDUSTRIAL_TANK_PART = RealIndustry.BLOCKS.register("industrial_tank_part",
            () -> new IndustrialTankPartBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 10.0f)
                    .noOcclusion()
                    .noLootTable()
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndustrialTankBlockEntity>> INDUSTRIAL_TANK_BE =
            RealIndustry.BLOCK_ENTITIES.register("industrial_tank", () -> BlockEntityType.Builder.of(
                    IndustrialTankBlockEntity::new, INDUSTRIAL_TANK.get()
            ).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<df.IndustrialTankMenu>> INDUSTRIAL_TANK_MENU =
            RealIndustry.MENUS.register("industrial_tank", () -> IMenuTypeExtension.create(df.IndustrialTankMenu::new));

    // === 5.5 电动工业抽水泵 ===
    public static final DeferredBlock<Block> WATER_PUMP = registerWithItem("water_pump",
            () -> new WaterPumpBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .sound(SoundType.METAL)
                    .strength(3.0f, 6.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterPumpBlockEntity>> WATER_PUMP_BE =
            RealIndustry.BLOCK_ENTITIES.register("water_pump", () -> BlockEntityType.Builder.of(
                    WaterPumpBlockEntity::new, WATER_PUMP.get()
            ).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<df.WaterPumpMenu>> WATER_PUMP_MENU =
            RealIndustry.MENUS.register("water_pump", () -> IMenuTypeExtension.create(df.WaterPumpMenu::new));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndustrialPipeBlockEntity>> INDUSTRIAL_PIPE_BE =
            RealIndustry.BLOCK_ENTITIES.register("industrial_pipe", () -> BlockEntityType.Builder.of(
                    IndustrialPipeBlockEntity::new,
                    IRON_PIPE.get(), BRONZE_PIPE.get(), STEEL_PIPE.get()
            ).build(null));

    // === 5.8 工业电力系统：创造电池、10M FE 蓄电池、带绝缘皮电线与裸导线 ===
    public static final DeferredBlock<Block> CREATIVE_BATTERY = RealIndustry.BLOCKS.register("creative_battery",
            () -> new CreativeBatteryBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .sound(SoundType.METAL)
                    .strength(5.0f, 3600000.0f)
                    .lightLevel(state -> 6)
                    .requiresCorrectToolForDrops()));

    public static final DeferredItem<CreativeBatteryBlockItem> CREATIVE_BATTERY_ITEM =
            RealIndustry.ITEMS.register("creative_battery",
                    () -> new CreativeBatteryBlockItem(CREATIVE_BATTERY.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CreativeBatteryBlockEntity>> CREATIVE_BATTERY_BE =
            RealIndustry.BLOCK_ENTITIES.register("creative_battery", () -> BlockEntityType.Builder.of(
                    CreativeBatteryBlockEntity::new, CREATIVE_BATTERY.get()
            ).build(null));

    public static final DeferredBlock<Block> BATTERY_BLOCK = RealIndustry.BLOCKS.register("battery_block",
            () -> new BatteryBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 10.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredItem<BatteryBlockItem> BATTERY_BLOCK_ITEM =
            RealIndustry.ITEMS.register("battery_block",
                    () -> new BatteryBlockItem(BATTERY_BLOCK.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatteryBlockEntity>> BATTERY_BLOCK_BE =
            RealIndustry.BLOCK_ENTITIES.register("battery_block", () -> BlockEntityType.Builder.of(
                    BatteryBlockEntity::new, BATTERY_BLOCK.get()
            ).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<df.BatteryBlockMenu>> BATTERY_BLOCK_MENU =
            RealIndustry.MENUS.register("battery_block", () -> IMenuTypeExtension.create(df.BatteryBlockMenu::new));

    /** 带黑色工业橡胶绝缘外皮的电线（安全绝缘不电人）。 */
    public static final DeferredBlock<Block> INSULATED_WIRE = registerWithItem("insulated_wire",
            () -> new ElectricWireBlock(true, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .sound(SoundType.COPPER)
                    .strength(1.0f, 3.0f)
                    .noOcclusion()));

    /** 不带绝缘层的裸露紫铜导线（通电时碰触将触发高压电击伤害）。 */
    public static final DeferredBlock<Block> BARE_WIRE = registerWithItem("bare_wire",
            () -> new ElectricWireBlock(false, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .sound(SoundType.COPPER)
                    .strength(0.8f, 2.5f)
                    .noOcclusion()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricWireBlockEntity>> ELECTRIC_WIRE_BE =
            RealIndustry.BLOCK_ENTITIES.register("electric_wire", () -> BlockEntityType.Builder.of(
                    ElectricWireBlockEntity::new,
                    INSULATED_WIRE.get(), BARE_WIRE.get()
            ).build(null));

    // === 6. 多方块成型结构方块（不注册独立物品，解体后无损还原原材料） ===
    public static final DeferredBlock<Block> MULTIBLOCK_PART = RealIndustry.BLOCKS.register("multiblock_part",
            () -> new MultiblockPartBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 10.0f)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(MultiblockPartBlock.LIT)
                            && state.getValue(MultiblockPartBlock.ROLE).isEmissiveWhenLit() ? 14 : 0)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> MULTIBLOCK_PORT = RealIndustry.BLOCKS.register("multiblock_port",
            () -> new MultiblockPortBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .strength(4.0f, 10.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> KILN_PORT = RealIndustry.BLOCKS.register("kiln_port",
            () -> new KilnPortBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.STONE)
                    .strength(2.5f, 8.0f)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> JAW_CRUSHER_CONTROLLER = registerController("jaw_crusher_controller", MultiblockType.JAW_CRUSHER);
    public static final DeferredBlock<Block> ORE_WASHER_CONTROLLER = registerController("ore_washer_controller", MultiblockType.ORE_WASHER);
    public static final DeferredBlock<Block> ARC_FURNACE_CONTROLLER = registerController("arc_furnace_controller", MultiblockType.ARC_FURNACE);
    public static final DeferredBlock<Block> ROLLING_MILL_CONTROLLER = registerController("rolling_mill_controller", MultiblockType.ROLLING_MILL);
    public static final DeferredBlock<Block> HYDRAULIC_PRESS_CONTROLLER = registerController("hydraulic_press_controller", MultiblockType.HYDRAULIC_PRESS);

    private static DeferredBlock<Block> registerController(String name, MultiblockType type) {
        return RealIndustry.BLOCKS.register(name, () -> new MultiblockControllerBlock(
                type,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .sound(SoundType.METAL)
                        .strength(4.5f, 10.0f)
                        .lightLevel(state -> state.getValue(MultiblockControllerBlock.LIT) ? 13 : 0)
                        .requiresCorrectToolForDrops()
        ));
    }

    // === 7. 多方块 BlockEntity 与 MenuType ===
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockPartBlockEntity>> MULTIBLOCK_PART_BE =
            RealIndustry.BLOCK_ENTITIES.register("multiblock_part", () -> BlockEntityType.Builder.of(
                    MultiblockPartBlockEntity::new,
                    MULTIBLOCK_PART.get(),
                    MULTIBLOCK_PORT.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndustrialMachineBlockEntity>> INDUSTRIAL_MACHINE_BE =
            RealIndustry.BLOCK_ENTITIES.register("industrial_machine", () -> BlockEntityType.Builder.of(
                    IndustrialMachineBlockEntity::new,
                    JAW_CRUSHER_CONTROLLER.get(),
                    ORE_WASHER_CONTROLLER.get(),
                    ARC_FURNACE_CONTROLLER.get(),
                    ROLLING_MILL_CONTROLLER.get(),
                    HYDRAULIC_PRESS_CONTROLLER.get()
            ).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<IndustrialMachineMenu>> INDUSTRIAL_MACHINE_MENU =
            RealIndustry.MENUS.register("industrial_machine", () -> IMenuTypeExtension.create(IndustrialMachineMenu::new));

    /** 触发类加载，注册所有第一阶段方块、实体与菜单 */
    public static void init() {
    }
}
