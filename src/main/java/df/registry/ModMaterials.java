package df.registry;

import df.RealIndustry;
import df.item.BatteryItem;
import df.item.CraftingToolItem;
import df.item.EngineerManualItem;
import df.item.MultiblockPlacerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

/**
 * 第一阶段工业矿物原料、选矿产物、冶金锭、水泥原料、锻造零件、冲压模具与手工工具注册表。
 */
public final class ModMaterials {

    private ModMaterials() {
    }

    private static DeferredItem<Item> simple(String name) {
        return RealIndustry.ITEMS.registerSimpleItem(name);
    }

    private static DeferredItem<Item> fuel(String name, int burnTicks) {
        return RealIndustry.ITEMS.register(name, () -> new Item(new Item.Properties()) {
            @Override
            public int getBurnTime(ItemStack itemStack, @Nullable RecipeType<?> recipeType) {
                return burnTicks;
            }
        });
    }

    // === 1. 地表刚需原矿产物 ===
    public static final DeferredItem<Item> RAW_TIN = simple("raw_tin");
    public static final DeferredItem<Item> RAW_LEAD = simple("raw_lead");
    public static final DeferredItem<Item> RAW_TITANIUM = simple("raw_titanium");
    public static final DeferredItem<Item> RAW_PLATINUM = simple("raw_platinum");
    public static final DeferredItem<Item> RAW_SILVER = simple("raw_silver");
    public static final DeferredItem<Item> RAW_ALUMINUM = simple("raw_aluminum");
    public static final DeferredItem<Item> GYPSUM = simple("gypsum");

    // === 2. 颚式破碎机粗碎产物 ===
    public static final DeferredItem<Item> CRUSHED_IRON_ORE = simple("crushed_iron_ore");
    public static final DeferredItem<Item> CRUSHED_COPPER_ORE = simple("crushed_copper_ore");
    public static final DeferredItem<Item> CRUSHED_GOLD_ORE = simple("crushed_gold_ore");
    public static final DeferredItem<Item> CRUSHED_TIN_ORE = simple("crushed_tin_ore");
    public static final DeferredItem<Item> CRUSHED_LIMESTONE = simple("crushed_limestone");

    // === 3. 细磨矿粉与化工/燃料粉 ===
    public static final DeferredItem<Item> IRON_DUST = simple("iron_dust");
    public static final DeferredItem<Item> COPPER_DUST = simple("copper_dust");
    public static final DeferredItem<Item> GOLD_DUST = simple("gold_dust");
    public static final DeferredItem<Item> TIN_DUST = simple("tin_dust");
    public static final DeferredItem<Item> BRONZE_DUST = simple("bronze_dust");
    public static final DeferredItem<Item> LEAD_DUST = simple("lead_dust");
    public static final DeferredItem<Item> TITANIUM_DUST = simple("titanium_dust");
    public static final DeferredItem<Item> PLATINUM_DUST = simple("platinum_dust");
    public static final DeferredItem<Item> SILVER_DUST = simple("silver_dust");
    public static final DeferredItem<Item> ALUMINUM_DUST = simple("aluminum_dust");
    public static final DeferredItem<Item> SULFUR = simple("sulfur");
    public static final DeferredItem<Item> GYPSUM_DUST = simple("gypsum_dust");
    public static final DeferredItem<Item> COAL_DUST = fuel("coal_dust", 2400);
    public static final DeferredItem<Item> COKE_DUST = fuel("coke_dust", 9600);

    // === 4. 洗矿跳汰机高品位精矿 ===
    public static final DeferredItem<Item> IRON_CONCENTRATE = simple("iron_concentrate");
    public static final DeferredItem<Item> COPPER_CONCENTRATE = simple("copper_concentrate");
    public static final DeferredItem<Item> GOLD_CONCENTRATE = simple("gold_concentrate");
    public static final DeferredItem<Item> TIN_CONCENTRATE = simple("tin_concentrate");

    // === 5. 冶金金属锭、熔剂与矿渣 ===
    public static final DeferredItem<Item> TIN_INGOT = simple("tin_ingot");
    public static final DeferredItem<Item> BRONZE_INGOT = simple("bronze_ingot");
    public static final DeferredItem<Item> LEAD_INGOT = simple("lead_ingot");
    public static final DeferredItem<Item> TITANIUM_INGOT = simple("titanium_ingot");
    public static final DeferredItem<Item> PLATINUM_INGOT = simple("platinum_ingot");
    public static final DeferredItem<Item> SILVER_INGOT = simple("silver_ingot");
    public static final DeferredItem<Item> ALUMINUM_INGOT = simple("aluminum_ingot");
    public static final DeferredItem<Item> BLAST_FURNACE_SLAG = simple("blast_furnace_slag");
    public static final DeferredItem<Item> QUICKLIME = simple("quicklime");

    // === 6. 水泥与工业建材原料 ===
    public static final DeferredItem<Item> CEMENT = simple("cement");
    public static final DeferredItem<Item> PLASTER = simple("plaster");
    public static final DeferredItem<Item> INDUSTRIAL_BRICK_ITEM = simple("industrial_brick_item");

    // === 7. 基础锻造与金属加工工业零件（板 / 杆 / 线 / 齿轮） ===
    public static final DeferredItem<Item> IRON_PLATE = simple("iron_plate");
    public static final DeferredItem<Item> COPPER_PLATE = simple("copper_plate");
    public static final DeferredItem<Item> BRONZE_PLATE = simple("bronze_plate");
    public static final DeferredItem<Item> STEEL_PLATE = simple("steel_plate");
    public static final DeferredItem<Item> LEAD_PLATE = simple("lead_plate");
    public static final DeferredItem<Item> TITANIUM_PLATE = simple("titanium_plate");
    public static final DeferredItem<Item> PLATINUM_PLATE = simple("platinum_plate");
    public static final DeferredItem<Item> SILVER_PLATE = simple("silver_plate");
    public static final DeferredItem<Item> ALUMINUM_PLATE = simple("aluminum_plate");

    public static final DeferredItem<Item> IRON_ROD = simple("iron_rod");
    public static final DeferredItem<Item> BRONZE_ROD = simple("bronze_rod");
    public static final DeferredItem<Item> STEEL_ROD = simple("steel_rod");
    public static final DeferredItem<Item> LEAD_ROD = simple("lead_rod");
    public static final DeferredItem<Item> TITANIUM_ROD = simple("titanium_rod");
    public static final DeferredItem<Item> PLATINUM_ROD = simple("platinum_rod");
    public static final DeferredItem<Item> SILVER_ROD = simple("silver_rod");
    public static final DeferredItem<Item> ALUMINUM_ROD = simple("aluminum_rod");

    public static final DeferredItem<Item> COPPER_WIRE = simple("copper_wire");
    public static final DeferredItem<Item> STEEL_WIRE = simple("steel_wire");

    public static final DeferredItem<Item> IRON_GEAR = simple("iron_gear");
    public static final DeferredItem<Item> BRONZE_GEAR = simple("bronze_gear");
    public static final DeferredItem<Item> STEEL_GEAR = simple("steel_gear");
    public static final DeferredItem<Item> LEAD_GEAR = simple("lead_gear");
    public static final DeferredItem<Item> TITANIUM_GEAR = simple("titanium_gear");
    public static final DeferredItem<Item> PLATINUM_GEAR = simple("platinum_gear");
    public static final DeferredItem<Item> SILVER_GEAR = simple("silver_gear");
    public static final DeferredItem<Item> ALUMINUM_GEAR = simple("aluminum_gear");

    private static DeferredItem<Item> mold(String name) {
        return RealIndustry.ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(1)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
                tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.realindustry.press_mold")
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        });
    }

    // === 8. 液压冲压机永久钢制模具 ===
    public static final DeferredItem<Item> MOLD_PLATE = mold("mold_plate");
    public static final DeferredItem<Item> MOLD_GEAR = mold("mold_gear");
    public static final DeferredItem<Item> MOLD_PIPE = mold("mold_pipe");
    public static final DeferredItem<Item> MOLD_CASING = mold("mold_casing");

    // === 9. 前期手工锻造工具与工程蓝图指南 ===
    public static final DeferredItem<Item> IRON_HAMMER = RealIndustry.ITEMS.register("iron_hammer",
            () -> new CraftingToolItem(new Item.Properties().durability(128)));
    public static final DeferredItem<Item> STEEL_HAMMER = RealIndustry.ITEMS.register("steel_hammer",
            () -> new CraftingToolItem(new Item.Properties().durability(512)));
    public static final DeferredItem<Item> METAL_SHEARS = RealIndustry.ITEMS.register("metal_shears",
            () -> new CraftingToolItem(new Item.Properties().durability(256)));
    public static final DeferredItem<Item> ENGINEER_MANUAL = RealIndustry.ITEMS.register("engineer_manual",
            () -> new EngineerManualItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BatteryItem> BASIC_BATTERY = RealIndustry.ITEMS.register("basic_battery",
            () -> new BatteryItem(new Item.Properties(), BatteryItem.CAPACITY, BatteryItem.MAX_TRANSFER));

    // === 10. 创造模式多方块机器一键建造器 ===
    private static DeferredItem<Item> placer(String name, MultiblockPlacerItem.Target target) {
        return RealIndustry.ITEMS.register(name, () -> new MultiblockPlacerItem(target));
    }

    public static final DeferredItem<Item> CREATIVE_COKE_OVEN_PLACER =
            placer("creative_coke_oven_placer", MultiblockPlacerItem.Target.COKE_OVEN);
    public static final DeferredItem<Item> CREATIVE_BLAST_FURNACE_PLACER =
            placer("creative_blast_furnace_placer", MultiblockPlacerItem.Target.BLAST_FURNACE);
    public static final DeferredItem<Item> CREATIVE_JAW_CRUSHER_PLACER =
            placer("creative_jaw_crusher_placer", MultiblockPlacerItem.Target.JAW_CRUSHER);
    public static final DeferredItem<Item> CREATIVE_ORE_WASHER_PLACER =
            placer("creative_ore_washer_placer", MultiblockPlacerItem.Target.ORE_WASHER);
    public static final DeferredItem<Item> CREATIVE_BOF_CONVERTER_PLACER =
            placer("creative_bof_converter_placer", MultiblockPlacerItem.Target.BOF_CONVERTER);
    public static final DeferredItem<Item> CREATIVE_ROLLING_MILL_PLACER =
            placer("creative_rolling_mill_placer", MultiblockPlacerItem.Target.ROLLING_MILL);
    public static final DeferredItem<Item> CREATIVE_HYDRAULIC_PRESS_PLACER =
            placer("creative_hydraulic_press_placer", MultiblockPlacerItem.Target.HYDRAULIC_PRESS);

    /** 触发类加载，向 RealIndustry.ITEMS 注册全部条目 */
    public static void init() {
    }
}
