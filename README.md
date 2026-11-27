# 🏭 Real Industry（真实工业）

> Recreating real-world modern foundational industry inside Minecraft — from metallurgy and concrete to petrochemicals, ore multiplication, and byproduct-driven industrial chemistry.

---

## 🌟 Vision & Core Pillars

**Real Industry** aims to bring the interconnected logic of modern industrial systems into Minecraft, where every production line feeds into the next and industrial byproducts become essential chemical raw materials:

1. **🔥 Metallurgy & Smelting（现代冶炼）**
   - Multi-stage smelting, refining, and alloy production inspired by real-world metallurgical workflows.
2. **🧱 Concrete & Construction Materials（砼与现代建材）**
   - Calcination, cement production, aggregates, mixing, and industrial-scale structural concrete（砼）.
3. **🛢️ Petrochemicals（石油化工）**
   - Chunk-level oil fields, crude oil extraction, fractional distillation, cracking, polymers, and plastic manufacturing.
4. **⛏️ Ore Multiplication（矿物增产）**
   - Industrial ore processing designed specifically as a rewarding core progression driver for Minecraft players.
5. **⚗️ Byproduct-Driven Chemistry（副产物基础化工）**
   - Turning smelting and petrochemical byproducts (e.g., smelter off-gas → **Sulfuric Acid / 硫酸**) into vital industrial reagents that in turn boost ore processing and chemical synthesis.

---

## ✅ Current Progress (Early Alpha)

- **Metallurgy & Early Industry Chain**:
  - **Refractory Materials**: `Unfired Firebrick` (2 Gravel + 2 Clay Balls) → smelted/blasted into `Firebrick` → `Firebricks` (`2×2`).
  - **Industrial Wrench (`#c:tools/wrench`)**: Silent horizontal rotation, multiblock assembly, and shift-right-click machine dismantling directly into inventory.
  - **Multiblock Coke Oven (`3×3×3` hollow)**: Converts `#minecraft:coals` into `Coal Coke` (`6400` burn time) and `Block of Coal Coke` (`64000` burn time) with custom furnace-style GUI.
  - **Multiblock Blast Furnace (`3×3×4` + 2-block chimney)**: Fuel-locked to Coal Coke / Block of Coal Coke; smelts `Iron Ingot + #minecraft:coals` into `Steel Ingot` with a blazing live chimney flame when active.
  - **Steel Block, Tools & Armor**: Full steel toolset (diamond-tier stats) and steel armor set (balanced between iron and diamond), plus optional **JEI** recipe category integration.
- **Chunk-Level Oil Fields (`OilField`)**: Persistent NeoForge chunk data attachment scanning bedrock-level `Crude Oil Bedrock` veins (`y = -64`, enriched in `#realindustry:oil_rich` biomes such as deserts and badlands).
- **Oil Pump (`oil_pump`)**: Automated chunk oil extraction with a custom code-rendered dark UI displaying chunk coordinates, remaining/total reserves, and live pumping rate; automatically converts depleted veins back into vanilla bedrock.
- **Plastic Blocks**: Colored plastic building blocks (Green / White / Red) and dedicated creative tab.

> Detailed development logs: [DEVLOG.md](./DEVLOG.md)

## 🗺️ Roadmap

- [ ] **Phase 1 — Petrochemical Foundation**: Crude oil fluid, pump `FluidTank` & capability I/O, oil prospecting tools, fractional distillation & plastic production chain.
- [ ] **Phase 2 — Metallurgy & Byproduct Acid**: Multi-stage ore smelting, ore multiplication chain, off-gas capture & Sulfuric Acid (`H₂SO₄`) synthesis.
- [ ] **Phase 3 — Concrete (砼) & Infrastructure**: Limestone/cement kiln, industrial concrete mixing, reinforced structural materials.
- [ ] **Phase 4 — Cross-Chain Integration**: Chemical reagents powering high-tier ore multiplication, advanced polymers, and full factory automation.

## 🛠️ Platform & Requirements

- **Mod Loader**: NeoForge
- **Minecraft Version**: **1.21.1+**

---

# 🏭 真实工业（Real Industry）

> 在 Minecraft 中复刻大部分现代基础工业体系——涵盖现代冶炼、砼（混凝土）、石油化工、矿物增产，以及由工业副产物驱动的基础化工闭环。

---

## 🌟 核心畅想与五大工业支柱

**真实工业（Real Industry）** 希望在 Minecraft 里还原真实世界现代工业“环环相扣、副产变原料”的工业美感：

1. **🔥 现代冶炼（冶金工业）**
   - 复刻贴近现实的金属冶炼、精炼与合金工艺，告别单一熔炉直烧。
2. **🧱 砼与现代建材工业**
   - 围绕水泥煅烧、骨料配比、混凝土搅拌与现代基建结构材料，还原真实工程中的“砼”体系。
3. **🛢️ 石油化工**
   - 从地下区块油田勘探与开采出发，走向原油分馏、裂解、聚合与塑料/高分子材料制造。
4. **⛏️ 矿物增产（MC 玩家核心驱动力）**
   - 专为 Minecraft 生存与自动化玩家设计的工业级矿物处理与增产路线，让建设大型产线拥有实打实的回报。
5. **⚗️ 副产物基础化工（如硫酸等）**
   - 冶炼与石化过程产生的废气、废渣不再是无用垃圾，而是基础化工的起点——例如利用冶炼烟气制取**硫酸**，再反哺矿物酸浸增产与高分子化工，形成真正的工业大闭环。

---

## ✅ 当前已实现内容（早期 Alpha）

- **前期冶金与多方块工业链**：
  - **耐火材料体系**：耐火砖坯（2 沙砾 + 2 黏土球）→ 熔炉/高炉烧制耐火砖 → 2×2 耐火砖块。
  - **工业扳手（`#c:tools/wrench`）**：静音旋转水平朝向方块、组装多方块机器、潜行右键无损拆卸单体机器直收背包。
  - **多方块焦炉（3×3×3 中空）**：无燃料槽自定义 GUI，将煤炭/木炭干馏为**焦煤**（可烧 32 物品）与**焦煤块**（可烧 320 物品）。
  - **多方块高炉（3×3×4 + 2 格烟囱）**：燃料槽限定焦煤/焦煤块，1 铁锭 + 1 任意煤炭/木炭炼制**钢锭**，工作时烟囱顶部燃起动态真火焰。
  - **钢块与全套钢制装备**：钢块、钻石级属性的全套钢制工具（剑/镐/斧/锹/锄）、属性介于铁与钻石之间的全套钢制盔甲，并支持 **JEI** 可选配方查看。
- **区块级油田系统（`OilField`）**：基于 NeoForge `AttachmentType` 持久化存储；在主世界 `y = -64` 层生成基岩原油（沙漠、恶地等 `#realindustry:oil_rich` 群系富集）。
- **抽油机（`oil_pump`）**：自动统计并抽取所在区块油田储量，配备纯代码绘制的深色工业风监控界面，抽干后自动将区块内原油基岩还原为普通基岩。
- **基础塑料方块**：绿/白/红三色塑料方块及独立创造模式标签页 **“真实工业”**。

> 详细开发记录见：[DEVLOG.md](./DEVLOG.md)

## 🗺️ 规划路线图

- [ ] **第一阶段 · 石油化工闭环**：原油流体与储罐能力接入、地质勘探工具、分馏与基础塑料合成链。
- [ ] **第二阶段 · 现代冶炼与副产物制酸**：多级冶炼与矿物增产产线、冶炼烟气回收与硫酸（`H₂SO₄`）制备。
- [ ] **第三阶段 · 砼（混凝土）与基建建材**：石灰石煅烧、水泥与工业混凝土产线、高强度现代建筑材料。
- [ ] **第四阶段 · 全产业链耦合**：基础化工试剂反哺高倍率矿物增产、特种高分子材料与大规模工业自动化。

## 🛠️ 版本与平台

- **模组加载器**：NeoForge
- **支持版本**：Minecraft **1.21.1+**（暂不考虑低版本及 Fabric）
