package df.registry;

import df.RealIndustry;
import df.multiblock.MultiblockType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

/**
 * 第一阶段全量工业机器配方“单一真相源”：
 * 统一驱动 5 台真实比例多方块机器与升级后高炉的实际加工逻辑，并自动向 JEI 提供 100% 同步的配方展示。
 */
public final class ModRecipes {

    private ModRecipes() {
    }

    public record InputSpec(Ingredient ingredient, int count) {
        public boolean matches(ItemStack stack) {
            return !stack.isEmpty() && stack.getCount() >= count && ingredient.test(stack);
        }
    }

    /**
     * 通用工业机器配方：
     * - inputs: 1~3 个无序输入材料（支持数量）
     * - mold: 仅液压冲压机使用的永久不消耗模具（可为 null）
     * - waterCost: 耗水量 mB（洗矿机，其余为 0）
     * - output: 主产物
     * - byproduct: 副产物（可为 ItemStack.EMPTY）
     * - byproductChance: 副产物产出概率 (0.0F ~ 1.0F)
     * - processTime: 加工耗时（tick，20 tick = 1 秒）
     */
    public record MachineRecipe(
            List<InputSpec> inputs,
            @Nullable Item mold,
            int waterCost,
            ItemStack output,
            ItemStack byproduct,
            float byproductChance,
            int processTime
    ) {
        public static MachineRecipe simple(Ingredient in, int count, ItemStack out, int ticks) {
            return new MachineRecipe(List.of(new InputSpec(in, count)), null, 0, out, ItemStack.EMPTY, 0F, ticks);
        }

        public static MachineRecipe withByproduct(List<InputSpec> ins, int water, ItemStack out,
                                                  ItemStack by, float chance, int ticks) {
            return new MachineRecipe(ins, null, water, out, by, chance, ticks);
        }

        public static MachineRecipe press(Item mold, List<InputSpec> ins, ItemStack out, int ticks) {
            return new MachineRecipe(ins, mold, 0, out, ItemStack.EMPTY, 0F, ticks);
        }
    }

    /**
     * 升级版高炉配方（2 无序输入 + 焦煤燃料 -> 主产物 + 可选矿渣副产）。
     */
    public record BlastRecipe(
            Ingredient input1,
            Ingredient input2,
            ItemStack output,
            ItemStack slagOutput,
            int processTime
    ) {
    }

    private static Map<MultiblockType, List<MachineRecipe>> machineRecipes;
    private static List<BlastRecipe> blastRecipes;

    public static List<MachineRecipe> getRecipes(MultiblockType type) {
        ensureLoaded();
        return machineRecipes.getOrDefault(type, List.of());
    }

    public static List<BlastRecipe> getBlastRecipes() {
        ensureLoaded();
        return blastRecipes;
    }

    /**
     * 在给定 3 个输入槽、模具槽与当前水量下查找匹配配方（输入槽支持任意顺序摆放！）。
     */
    @Nullable
    public static MatchResult matchMachine(MultiblockType type, ItemStack[] inputSlots, ItemStack moldSlot, int waterMb) {
        for (MachineRecipe recipe : getRecipes(type)) {
            if (recipe.waterCost() > waterMb) {
                continue;
            }
            if (recipe.mold() != null) {
                if (moldSlot.isEmpty() || !moldSlot.is(recipe.mold())) {
                    continue;
                }
            }
            int[] mapping = matchUnordered(recipe.inputs(), inputSlots);
            if (mapping != null) {
                return new MatchResult(recipe, mapping);
            }
        }
        return null;
    }

    public record MatchResult(MachineRecipe recipe, int[] slotIndices) {
    }

    @Nullable
    private static int[] matchUnordered(List<InputSpec> specs, ItemStack[] slots) {
        int n = specs.size();
        int[] chosen = new int[n];
        boolean[] used = new boolean[slots.length];
        if (backtrackMatch(specs, slots, 0, used, chosen)) {
            return chosen;
        }
        return null;
    }

    private static boolean backtrackMatch(List<InputSpec> specs, ItemStack[] slots, int idx, boolean[] used, int[] chosen) {
        if (idx == specs.size()) {
            return true;
        }
        InputSpec spec = specs.get(idx);
        for (int s = 0; s < slots.length; s++) {
            if (!used[s] && spec.matches(slots[s])) {
                used[s] = true;
                chosen[idx] = s;
                if (backtrackMatch(specs, slots, idx + 1, used, chosen)) {
                    return true;
                }
                used[s] = false;
            }
        }
        return false;
    }

    @Nullable
    public static BlastRecipe matchBlastFurnace(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) {
            return null;
        }
        for (BlastRecipe r : getBlastRecipes()) {
            if ((r.input1().test(a) && r.input2().test(b)) || (r.input1().test(b) && r.input2().test(a))) {
                return r;
            }
        }
        return null;
    }

    private static void ensureLoaded() {
        if (machineRecipes != null) {
            return;
        }
        machineRecipes = new EnumMap<>(MultiblockType.class);
        for (MultiblockType t : MultiblockType.values()) {
            machineRecipes.put(t, new ArrayList<>());
        }

        // ============================================================
        // 1. 颚式粉碎机（Jaw Crusher）：接管粗碎 + 细粉化 + 青铜混粉
        // ============================================================
        var crusher = machineRecipes.get(MultiblockType.JAW_CRUSHER);
        // 双输入置顶：青铜混合粉磨制
        crusher.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(ModMaterials.COPPER_DUST.get()), 3),
                        new InputSpec(Ingredient.of(ModMaterials.TIN_DUST.get()), 1)
                ), 0,
                new ItemStack(ModMaterials.BRONZE_DUST.get(), 4), ItemStack.EMPTY, 0F, 60));
        // 粗碎（1 原矿 -> 2 碎矿，60t）
        crusher.add(MachineRecipe.simple(Ingredient.of(Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE), 1,
                new ItemStack(ModMaterials.CRUSHED_IRON_ORE.get(), 2), 60));
        crusher.add(MachineRecipe.simple(Ingredient.of(Items.RAW_COPPER, Items.COPPER_ORE, Items.DEEPSLATE_COPPER_ORE), 1,
                new ItemStack(ModMaterials.CRUSHED_COPPER_ORE.get(), 2), 60));
        crusher.add(MachineRecipe.simple(Ingredient.of(Items.RAW_GOLD, Items.GOLD_ORE, Items.DEEPSLATE_GOLD_ORE), 1,
                new ItemStack(ModMaterials.CRUSHED_GOLD_ORE.get(), 2), 60));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.RAW_TIN.get(), ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get()), 1,
                new ItemStack(ModMaterials.CRUSHED_TIN_ORE.get(), 2), 60));
        // 细磨（2 碎矿 -> 2 矿粉 + 副产，80t）
        crusher.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.CRUSHED_IRON_ORE.get()), 2)), 0,
                new ItemStack(ModMaterials.IRON_DUST.get(), 2),
                new ItemStack(ModMaterials.IRON_DUST.get(), 1), 0.30F, 80));
        crusher.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.CRUSHED_COPPER_ORE.get()), 2)), 0,
                new ItemStack(ModMaterials.COPPER_DUST.get(), 2),
                new ItemStack(Items.GOLD_NUGGET, 2), 0.25F, 80));
        crusher.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.CRUSHED_GOLD_ORE.get()), 2)), 0,
                new ItemStack(ModMaterials.GOLD_DUST.get(), 2),
                new ItemStack(ModMaterials.GOLD_DUST.get(), 1), 0.25F, 80));
        crusher.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.CRUSHED_TIN_ORE.get()), 2)), 0,
                new ItemStack(ModMaterials.TIN_DUST.get(), 2),
                new ItemStack(ModMaterials.TIN_DUST.get(), 1), 0.30F, 80));
        // 硫磺矿与石材/煤炭粉碎
        crusher.add(MachineRecipe.simple(Ingredient.of(ModBlocks.SULFUR_ORE.get(), ModBlocks.DEEPSLATE_SULFUR_ORE.get()), 1,
                new ItemStack(ModMaterials.SULFUR.get(), 5), 50));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModBlocks.LIMESTONE.get()), 1,
                new ItemStack(ModMaterials.CRUSHED_LIMESTONE.get(), 2), 45));
        crusher.add(MachineRecipe.simple(Ingredient.of(Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.STONE), 1,
                new ItemStack(Items.GRAVEL, 1), 45));
        crusher.add(MachineRecipe.simple(Ingredient.of(Items.GRAVEL), 1,
                new ItemStack(Items.SAND, 1), 40));
        crusher.add(MachineRecipe.simple(Ingredient.of(Items.SANDSTONE, Items.RED_SANDSTONE), 1,
                new ItemStack(Items.SAND, 4), 45));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModBlocks.GYPSUM_ORE.get()), 1,
                new ItemStack(ModMaterials.GYPSUM.get(), 4), 45));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.GYPSUM.get()), 1,
                new ItemStack(ModMaterials.GYPSUM_DUST.get(), 2), 40));
        // 铅、钛、铂、银、铝：矿石/粗矿直接粉碎 1->2 增产，金属锭 1->1 磨粉
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.RAW_LEAD.get(), ModBlocks.GALENA_ORE.get(), ModBlocks.DEEPSLATE_GALENA_ORE.get()), 1,
                new ItemStack(ModMaterials.LEAD_DUST.get(), 2), 65));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.RAW_ALUMINUM.get(), ModBlocks.BAUXITE_ORE.get(), ModBlocks.DEEPSLATE_BAUXITE_ORE.get()), 1,
                new ItemStack(ModMaterials.ALUMINUM_DUST.get(), 2), 65));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.RAW_SILVER.get(), ModBlocks.SILVER_ORE.get(), ModBlocks.DEEPSLATE_SILVER_ORE.get()), 1,
                new ItemStack(ModMaterials.SILVER_DUST.get(), 2), 70));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.RAW_TITANIUM.get(), ModBlocks.TITANIUM_ORE.get(), ModBlocks.DEEPSLATE_TITANIUM_ORE.get()), 1,
                new ItemStack(ModMaterials.TITANIUM_DUST.get(), 2), 80));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.RAW_PLATINUM.get(), ModBlocks.PLATINUM_ORE.get(), ModBlocks.DEEPSLATE_PLATINUM_ORE.get()), 1,
                new ItemStack(ModMaterials.PLATINUM_DUST.get(), 2), 85));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.LEAD_INGOT.get()), 1, new ItemStack(ModMaterials.LEAD_DUST.get(), 1), 45));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.ALUMINUM_INGOT.get()), 1, new ItemStack(ModMaterials.ALUMINUM_DUST.get(), 1), 45));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.SILVER_INGOT.get()), 1, new ItemStack(ModMaterials.SILVER_DUST.get(), 1), 50));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.TITANIUM_INGOT.get()), 1, new ItemStack(ModMaterials.TITANIUM_DUST.get(), 1), 55));
        crusher.add(MachineRecipe.simple(Ingredient.of(ModMaterials.PLATINUM_INGOT.get()), 1, new ItemStack(ModMaterials.PLATINUM_DUST.get(), 1), 60));
        // COKE_COAL 务必放在 ItemTags.COALS 之前，以免标签覆盖造成歧义
        crusher.add(MachineRecipe.simple(Ingredient.of(RealIndustry.COKE_COAL.get()), 1,
                new ItemStack(ModMaterials.COKE_DUST.get(), 1), 45));
        crusher.add(MachineRecipe.simple(Ingredient.of(ItemTags.COALS), 1,
                new ItemStack(ModMaterials.COAL_DUST.get(), 1), 45));

        // ============================================================
        // 2. 洗矿跳汰机（Ore Washer）：湿法重选富集精矿（2 矿粉 -> 3 精矿！）
        // ============================================================
        var washer = machineRecipes.get(MultiblockType.ORE_WASHER);
        washer.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.IRON_DUST.get()), 2)), 250,
                new ItemStack(ModMaterials.IRON_CONCENTRATE.get(), 3),
                new ItemStack(Items.CLAY_BALL, 1), 0.50F, 80));
        washer.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.COPPER_DUST.get()), 2)), 250,
                new ItemStack(ModMaterials.COPPER_CONCENTRATE.get(), 3),
                new ItemStack(Items.CLAY_BALL, 1), 0.40F, 80));
        washer.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.GOLD_DUST.get()), 2)), 250,
                new ItemStack(ModMaterials.GOLD_CONCENTRATE.get(), 3),
                new ItemStack(Items.SAND, 1), 0.50F, 80));
        washer.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(ModMaterials.TIN_DUST.get()), 2)), 250,
                new ItemStack(ModMaterials.TIN_CONCENTRATE.get(), 3),
                new ItemStack(Items.GRAVEL, 1), 0.50F, 80));
        washer.add(MachineRecipe.withByproduct(
                List.of(new InputSpec(Ingredient.of(Items.GRAVEL), 2)), 200,
                new ItemStack(Items.FLINT, 2),
                new ItemStack(Items.IRON_NUGGET, 2), 0.45F, 60));

        // ============================================================
        // 3. 电弧炉（Electric Arc Furnace）：三相石墨电极超高温炼钢、熔粉与特种金属精炼
        // ============================================================
        var arc = machineRecipes.get(MultiblockType.ARC_FURNACE);
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(Items.IRON_INGOT), 2),
                        new InputSpec(Ingredient.of(ModMaterials.QUICKLIME.get()), 1),
                        new InputSpec(Ingredient.of(ModMaterials.COAL_DUST.get(), ModMaterials.COKE_DUST.get(), Items.COAL, Items.CHARCOAL), 1)
                ), 0,
                new ItemStack(RealIndustry.STEEL_INGOT.get(), 2),
                new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1), 1.0F, 60));
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(ModMaterials.IRON_DUST.get()), 2),
                        new InputSpec(Ingredient.of(ModMaterials.QUICKLIME.get()), 1),
                        new InputSpec(Ingredient.of(ModMaterials.COAL_DUST.get(), ModMaterials.COKE_DUST.get(), Items.COAL, Items.CHARCOAL), 1)
                ), 0,
                new ItemStack(RealIndustry.STEEL_INGOT.get(), 2),
                new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1), 1.0F, 55));
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(ModMaterials.IRON_CONCENTRATE.get()), 2),
                        new InputSpec(Ingredient.of(ModMaterials.QUICKLIME.get()), 1)
                ), 0,
                new ItemStack(RealIndustry.STEEL_INGOT.get(), 3),
                new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1), 1.0F, 65));
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(Items.COPPER_INGOT), 3),
                        new InputSpec(Ingredient.of(ModMaterials.TIN_INGOT.get()), 1)
                ), 0,
                new ItemStack(ModMaterials.BRONZE_INGOT.get(), 4), ItemStack.EMPTY, 0F, 45));
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(ModMaterials.COPPER_CONCENTRATE.get()), 2),
                        new InputSpec(Ingredient.of(ModMaterials.QUICKLIME.get()), 1)
                ), 0,
                new ItemStack(Items.COPPER_INGOT, 3),
                new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1), 0.75F, 50));
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(ModMaterials.ALUMINUM_DUST.get()), 2),
                        new InputSpec(Ingredient.of(ModMaterials.COAL_DUST.get(), ModMaterials.COKE_DUST.get(), Items.COAL, Items.CHARCOAL), 1)
                ), 0,
                new ItemStack(ModMaterials.ALUMINUM_INGOT.get(), 2),
                new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1), 0.50F, 60));
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(ModMaterials.TITANIUM_DUST.get()), 2),
                        new InputSpec(Ingredient.of(ModMaterials.QUICKLIME.get()), 1)
                ), 0,
                new ItemStack(ModMaterials.TITANIUM_INGOT.get(), 2),
                new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1), 0.50F, 75));
        arc.add(MachineRecipe.withByproduct(
                List.of(
                        new InputSpec(Ingredient.of(ModMaterials.PLATINUM_DUST.get()), 2),
                        new InputSpec(Ingredient.of(ModMaterials.QUICKLIME.get()), 1)
                ), 0,
                new ItemStack(ModMaterials.PLATINUM_INGOT.get(), 2),
                ItemStack.EMPTY, 0F, 75));

        // ============================================================
        // 4. 工业轧钢机（Rolling Mill）：零歧义高效轧板 -> 分条轧杆 -> 拔丝
        // ============================================================
        var rolling = machineRecipes.get(MultiblockType.ROLLING_MILL);
        // 金属锭 -> 金属板（1:1，比手工省一半金属！）
        rolling.add(MachineRecipe.simple(Ingredient.of(Items.IRON_INGOT), 1, new ItemStack(ModMaterials.IRON_PLATE.get(), 1), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(Items.COPPER_INGOT), 1, new ItemStack(ModMaterials.COPPER_PLATE.get(), 1), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.BRONZE_INGOT.get()), 1, new ItemStack(ModMaterials.BRONZE_PLATE.get(), 1), 45));
        rolling.add(MachineRecipe.simple(Ingredient.of(RealIndustry.STEEL_INGOT.get()), 1, new ItemStack(ModMaterials.STEEL_PLATE.get(), 1), 50));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.LEAD_INGOT.get()), 1, new ItemStack(ModMaterials.LEAD_PLATE.get(), 1), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.ALUMINUM_INGOT.get()), 1, new ItemStack(ModMaterials.ALUMINUM_PLATE.get(), 1), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.SILVER_INGOT.get()), 1, new ItemStack(ModMaterials.SILVER_PLATE.get(), 1), 45));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.TITANIUM_INGOT.get()), 1, new ItemStack(ModMaterials.TITANIUM_PLATE.get(), 1), 55));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.PLATINUM_INGOT.get()), 1, new ItemStack(ModMaterials.PLATINUM_PLATE.get(), 1), 55));
        // 金属板 -> 金属杆 / 铜线（1 板 -> 2 杆/线，无歧义全自动！）
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.IRON_PLATE.get()), 1, new ItemStack(ModMaterials.IRON_ROD.get(), 2), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.BRONZE_PLATE.get()), 1, new ItemStack(ModMaterials.BRONZE_ROD.get(), 2), 45));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.STEEL_PLATE.get()), 1, new ItemStack(ModMaterials.STEEL_ROD.get(), 2), 50));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.LEAD_PLATE.get()), 1, new ItemStack(ModMaterials.LEAD_ROD.get(), 2), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.ALUMINUM_PLATE.get()), 1, new ItemStack(ModMaterials.ALUMINUM_ROD.get(), 2), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.SILVER_PLATE.get()), 1, new ItemStack(ModMaterials.SILVER_ROD.get(), 2), 45));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.TITANIUM_PLATE.get()), 1, new ItemStack(ModMaterials.TITANIUM_ROD.get(), 2), 55));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.PLATINUM_PLATE.get()), 1, new ItemStack(ModMaterials.PLATINUM_ROD.get(), 2), 55));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.COPPER_PLATE.get()), 1, new ItemStack(ModMaterials.COPPER_WIRE.get(), 2), 40));
        rolling.add(MachineRecipe.simple(Ingredient.of(ModMaterials.STEEL_ROD.get()), 1, new ItemStack(ModMaterials.STEEL_WIRE.get(), 2), 45));

        // ============================================================
        // 5. 龙门液压冲压机（Hydraulic Press）：4 种永久模具高速成型板/齿轮/管道/机壳
        // ============================================================
        var press = machineRecipes.get(MultiblockType.HYDRAULIC_PRESS);
        // 5a. 冲板模（高速 30t 压板）
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(Items.IRON_INGOT), 1)),
                new ItemStack(ModMaterials.IRON_PLATE.get(), 1), 30));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(Items.COPPER_INGOT), 1)),
                new ItemStack(ModMaterials.COPPER_PLATE.get(), 1), 30));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.BRONZE_INGOT.get()), 1)),
                new ItemStack(ModMaterials.BRONZE_PLATE.get(), 1), 35));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(RealIndustry.STEEL_INGOT.get()), 1)),
                new ItemStack(ModMaterials.STEEL_PLATE.get(), 1), 40));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.LEAD_INGOT.get()), 1)),
                new ItemStack(ModMaterials.LEAD_PLATE.get(), 1), 30));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.ALUMINUM_INGOT.get()), 1)),
                new ItemStack(ModMaterials.ALUMINUM_PLATE.get(), 1), 30));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.SILVER_INGOT.get()), 1)),
                new ItemStack(ModMaterials.SILVER_PLATE.get(), 1), 35));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.TITANIUM_INGOT.get()), 1)),
                new ItemStack(ModMaterials.TITANIUM_PLATE.get(), 1), 45));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PLATE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.PLATINUM_INGOT.get()), 1)),
                new ItemStack(ModMaterials.PLATINUM_PLATE.get(), 1), 45));
        // 5b. 齿轮模（2 板 -> 1 齿轮，省料高效！）
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.IRON_PLATE.get()), 2)),
                new ItemStack(ModMaterials.IRON_GEAR.get(), 1), 45));
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.BRONZE_PLATE.get()), 2)),
                new ItemStack(ModMaterials.BRONZE_GEAR.get(), 1), 50));
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.STEEL_PLATE.get()), 2)),
                new ItemStack(ModMaterials.STEEL_GEAR.get(), 1), 55));
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.LEAD_PLATE.get()), 2)),
                new ItemStack(ModMaterials.LEAD_GEAR.get(), 1), 45));
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.ALUMINUM_PLATE.get()), 2)),
                new ItemStack(ModMaterials.ALUMINUM_GEAR.get(), 1), 45));
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.SILVER_PLATE.get()), 2)),
                new ItemStack(ModMaterials.SILVER_GEAR.get(), 1), 50));
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.TITANIUM_PLATE.get()), 2)),
                new ItemStack(ModMaterials.TITANIUM_GEAR.get(), 1), 60));
        press.add(MachineRecipe.press(ModMaterials.MOLD_GEAR.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.PLATINUM_PLATE.get()), 2)),
                new ItemStack(ModMaterials.PLATINUM_GEAR.get(), 1), 60));
        // 5c. 管材模（1 板 -> 2 截 3D 自动连接金属管道！）
        press.add(MachineRecipe.press(ModMaterials.MOLD_PIPE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.IRON_PLATE.get()), 1)),
                new ItemStack(ModBlocks.IRON_PIPE.get(), 2), 40));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PIPE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.BRONZE_PLATE.get()), 1)),
                new ItemStack(ModBlocks.BRONZE_PIPE.get(), 2), 45));
        press.add(MachineRecipe.press(ModMaterials.MOLD_PIPE.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.STEEL_PLATE.get()), 1)),
                new ItemStack(ModBlocks.STEEL_PIPE.get(), 2), 50));
        // 5d. 结构件模（批量冲压工业钢板壳与钢架）
        press.add(MachineRecipe.press(ModMaterials.MOLD_CASING.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.STEEL_PLATE.get()), 2)),
                new ItemStack(ModBlocks.STEEL_SHEETMETAL.get(), 4), 45));
        press.add(MachineRecipe.press(ModMaterials.MOLD_CASING.get(),
                List.of(new InputSpec(Ingredient.of(ModMaterials.STEEL_ROD.get()), 2)),
                new ItemStack(ModBlocks.STEEL_SCAFFOLDING.get(), 4), 45));

        // ============================================================
        // 6. 高炉升级真实配方（冶炼铁锭/钢锭 + 高炉矿渣）
        // ============================================================
        Ingredient flux = Ingredient.of(ModBlocks.LIMESTONE.get(), ModMaterials.CRUSHED_LIMESTONE.get());
        blastRecipes = List.of(
                // 选矿铁精矿 + 石灰石熔剂 -> 2 铁锭 + 1 高炉矿渣
                new BlastRecipe(
                        Ingredient.of(ModMaterials.IRON_CONCENTRATE.get()),
                        flux,
                        new ItemStack(Items.IRON_INGOT, 2),
                        new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1),
                        140
                ),
                // 粗铁 / 铁矿 / 碎铁矿 / 铁粉 + 石灰石熔剂 -> 1 铁锭 + 1 高炉矿渣
                new BlastRecipe(
                        Ingredient.of(Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE,
                                ModMaterials.CRUSHED_IRON_ORE.get(), ModMaterials.IRON_DUST.get()),
                        flux,
                        new ItemStack(Items.IRON_INGOT, 1),
                        new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1),
                        140
                ),
                // 铁精矿 + 煤炭 -> 2 钢锭 + 1 高炉矿渣
                new BlastRecipe(
                        Ingredient.of(ModMaterials.IRON_CONCENTRATE.get()),
                        Ingredient.of(ItemTags.COALS),
                        new ItemStack(RealIndustry.STEEL_INGOT.get(), 2),
                        new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1),
                        260
                ),
                // 铁锭 + 煤炭 -> 1 钢锭 + 1 高炉矿渣
                new BlastRecipe(
                        Ingredient.of(Items.IRON_INGOT),
                        Ingredient.of(ItemTags.COALS),
                        new ItemStack(RealIndustry.STEEL_INGOT.get(), 1),
                        new ItemStack(ModMaterials.BLAST_FURNACE_SLAG.get(), 1),
                        240
                )
        );
    }
}
