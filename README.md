# 🏭 Real Industry（真实工业）

> Recreating real-world modern foundational industry inside Minecraft — from metallurgy and concrete to petrochemicals, ore multiplication, and byproduct-driven industrial chemistry.

---

## 🌟 Vision & Core Pillars

**Real Industry** aims to bring the interconnected logic of modern industrial systems into Minecraft, where every production line feeds into the next and industrial byproducts become essential chemical raw materials:

1. **🔥 Metallurgy & Smelting（现代冶炼）**
   - Multi-stage smelting, refining, and alloy production inspired by real-world metallurgical workflows.
2. **🧱 Concrete & Construction Materials（水泥与现代建材）**
   - Slag-based cement, natural aggregates, and industrial-scale structural concrete and masonry.
3. **🛢️ Petrochemicals（石油化工）**
   - Chunk-level oil fields, crude oil extraction, fractional distillation, cracking, polymers, and plastic manufacturing.
4. **⛏️ Ore Multiplication（矿物增产）**
   - Industrial ore processing designed specifically as a rewarding core progression driver for Minecraft players.
5. **⚗️ Byproduct-Driven Chemistry（副产物基础化工）**
   - Turning smelting and petrochemical byproducts (such as blast furnace slag and sulfur feedstocks) into vital industrial reagents that in turn boost ore processing, construction, and chemical synthesis.

---

## ✅ Current Progress (Phase 1 — Foundational Industry Complete)

- **Worldgen Industrial Minerals (Zero-Redundancy)**:
  - Reuses vanilla Iron, Copper, Gold, Coal, Sand, Gravel, and Clay; adds only **4 essential industrial minerals** with NeoForge 1.21.1 overworld generation: **Limestone**, **Gypsum Ore**, **Tin Ore** (for early Bronze), and **Sulfur Ore** (crushed directly into **Sulfur**).
- **7 Real-Scale Immersive Multiblock Machines** (with 4-way auto-rotation, full-body hopper/pipe capability I/O, lossless disassembly, and particle-guided missing-block hints):
  - **Ore & Powder Processing**:
    - `Crusher` (3×3×3): unified industrial crusher handling 1→2 ore doubling, 2→2 fine ore milling, Bronze Dust blending, Sulfur extraction from Sulfur Ore, Cobblestone→Gravel/Sand aggregates, Limestone/Gypsum crushing, and Coal/Coke Dust pulverization.
    - `Ore Washer` (4×3×3): wet jig concentrator upgrading 2 ore dust → 3 high-grade concentrates with bucket or adjacent water block auto-refill.
  - **Steelmaking & Metallurgy**:
    - `Coke Oven` (3×3×3): carbonizing Coal/Charcoal into high-efficiency Coke Coal and Coke Coal Blocks.
    - `Blast Furnace` (3×3×4+2 chimney): smelting Iron Ore/Concentrate + Limestone + Coke → **Steel Ingots + Blast Furnace Slag**.
    - `BOF Converter` (3×4×3): fuel-free exothermic oxygen converter for rapid 3-second steelmaking and alloy smelting.
  - **Forging & Metalworking**:
    - Early hand `Forging Hammers` (`#c:tools/hammer`) & `Metal Shears`.
    - `Rolling Mill` (5×3×3): 1:1 plates, rods, and wires.
    - `Press` (3×4×3): 4 permanent steel molds for high-speed plates, gears, structural casings, and **3D auto-connecting metal pipes** (Iron / Bronze / Steel, seamless straight runs with junction flanges) leading cleanly into the `Oil Pump`.
- **Slag Cement & Industrial Concrete Closed Loop**:
  - **Blast Furnace Slag + Clay** (with Gypsum Dust / Quicklime) produces **Cement**, which mixes with Sand, Gravel, and Water to cast **Industrial Concrete** (plus stairs/slabs), alongside Gypsum Board, Industrial Bricks, and Limestone Bricks.
- **High-Contrast Dust Textures & Clean Naming**:
  - Mineral, fuel, and chemical powders adopt a unified redstone-dust-style particle silhouette with distinct hue/luminance grading for instant visual recognition; all item, block, and container names follow a concise bracket-free naming standard.
- **Built-In Engineer's Manual, JEI & Tech-Tree Advancements**:
  - In-game interactive layer-by-layer multiblock blueprint viewer (`Engineer's Manual`, no external dependencies), full **JEI** integration across all 7 multiblock machines, and a Phase 1 tech-tree advancement tab.
- **Creative Placers & 64-Color Flat Plastic Blocks**: Creative one-click multiblock placers for all 7 machines; 64-color flat acrylic-style `Plastic Block` system (16 dye hues × 4 shades, powered by a single pure-white base PNG + dynamic ARGB `BlockColors`/`ItemColors` tinting) in a dedicated `Real Industry | Plastic Building` creative tab alongside chunk-level oil fields and `Oil Pump`.

> Detailed development logs: [DEVLOG.md](./DEVLOG.md)

## 🗺️ Roadmap

- [x] **Phase 1 — Foundational Metallurgy, Ore Processing, Metalworking & Concrete**: 4 worldgen industrial minerals, 7 real-scale multiblock machines, slag cement & industrial concrete loop, 3D pipes, Engineer's Manual, JEI & Advancements.
- [ ] **Phase 2 — Petrochemicals & Energy**: Crude oil fluid capability, atmospheric distillation tower, diesel power (FE), plastics & vulcanized rubber.
- [ ] **Phase 3 — Heavy Chemistry & Modern Infrastructure**: Sulfuric acid & chemical leaching, float glass, industrial vehicles, electric arc furnace & specialty alloys.
- [ ] **Phase 4 — Precision Microelectronics**: Cleanroom multiblock, monocrystalline silicon purification, 640nm lithography & chip manufacturing.

## 🛠️ Platform & Requirements

- **Mod Loader**: NeoForge
- **Minecraft Version**: **1.21.1+**

---

# 🏭 真实工业（Real Industry）

> 在 Minecraft 中复刻大部分现代基础工业体系——涵盖现代冶炼、水泥与工业混凝土、石油化工、矿物增产，以及由工业副产物驱动的基础化工闭环。

---

## 🌟 核心畅想与五大工业支柱

**真实工业（Real Industry）** 希望在 Minecraft 里还原真实世界现代工业“环环相扣、副产变原料”的工业美感：

1. **🔥 现代冶炼（冶金工业）**
   - 复刻贴近现实的金属冶炼、精炼与合金工艺，告别单一熔炉直烧。
2. **🧱 水泥与现代建材工业**
   - 依托高炉矿渣综合利用、水泥制备、骨料配比与工业混凝土现浇，还原现代基建结构材料体系。
3. **🛢️ 石油化工**
   - 从地下区块油田勘探与开采出发，走向原油分馏、裂解、聚合与塑料/高分子材料制造。
4. **⛏️ 矿物增产（MC 玩家核心驱动力）**
   - 专为 Minecraft 生存与自动化玩家设计的工业级矿物处理与增产路线，让建设大型产线拥有实打实的回报。
5. **⚗️ 副产物基础化工（如硫酸等）**
   - 冶炼与石化过程产生的废气、废渣不再是无用垃圾，而是建材与化工的起点——例如高炉矿渣直供水泥产线、硫磺体系迈向**硫酸**制备，再反哺矿物酸浸增产与高分子化工，形成真正的工业大闭环。

---

## ✅ 当前已实现内容（第一阶段基础工业深度闭环完成）

- **零冗余地表刚需工业矿物（Worldgen 世界生成）**：
  - 直接复用原版铁、铜、金、煤、沙子、沙砾、黏土，绝不添加重复垃圾矿；仅补齐现代工业真正缺失的 **4 种地表/浅层核心矿物**（均配置 NeoForge 1.21.1 主世界自然生成、支持精准采集与时运）：**石灰石**（高炉熔剂、生石灰与建筑石砖）、**石膏矿**（水泥缓凝剂与建筑石膏板）、**锡矿石**（铜+锡=青铜，撑起早期耐磨机械）、**硫磺矿**（经粉碎机直接提取硫磺粉，服务火药与后续硫酸化工）。
- **7 台真实世界比例沉浸式多方块工业机器**（统一支持 4 向旋转、任意部件右键开界面、**全机身漏斗/管道自动化 Capability I/O**、无损还原与缺块精确坐标红石粒子指引）：
  - **选矿与粉碎线**：
    - `粉碎机`（3×3×3）：高集约核心粉碎设备，一站式承担原矿 1→2 粗碎、碎矿→矿粉细磨、青铜混合粉磨制、硫磺矿提取硫磺粉、圆石制沙砾骨料、石灰石/石膏粉碎以及煤粉/焦煤微粉制备。
    - `洗矿机`（4×3×3）：湿法重选提纯，2 矿粉→3 高品位精矿，支持水桶或紧邻水源自动补水。
  - **钢铁长流程**：
    - `焦炉`（3×3×3）：煤炭/木炭干馏高热值焦煤与焦煤块。
    - `高炉`（3×3×4+2 烟囱）：铁矿/铁精矿+石灰石+焦煤冶炼**钢锭**并副产**高炉矿渣**，矿渣直供水泥产线。
    - `氧气转炉`（3×4×3）：放热零燃料，3 秒极速吹氧炼钢与高效青铜合金化。
  - **锻造与金属成型**：
    - 前期手工`锻造锤`（`#c:tools/hammer`）与`工业金属剪`，中期 5×3×3 `工业轧钢机`（1:1 轧板、分条轧杆拔丝）与 3×4×3 `冲压机`（配 4 种永久模具高速成型板材、齿轮、厂房钢结构件与 **3D 六向自动连接金属管道**，直管平滑、仅交汇处与接口处显示法兰），最终无缝合成`抽油机`。
- **矿渣水泥与工业混凝土闭环**：
  - 废渣变建材：以高炉副产的**高炉矿渣 + 黏土**为主料制成**水泥**，搭配沙子、沙砾与水即可批量现浇**工业混凝土**（含楼梯与台阶），同步配套石膏板、工业烧结砖与石灰石砖。
- **高区分度红石粉同系纹理与无括号极简规范命名**：
  - 全套矿物碎矿、矿粉、煤粉、焦煤微粉、硫磺粉、石膏粉与水泥粉均基于经典红石粉颗粒轮廓体系重绘高区分度色相与明度，仓库检索一目了然；全部物品、方块与容器名称全面执行**无括号极简规范命名**，干净利落。
- **内置《真实工业工程指南》、全量 JEI 与科技树进度**：
  - 无需外部前置，游戏内右键手册即可逐层俯视查看全部 7 台多方块蓝图与材料清单；全部 7 台机器原生接入 **JEI** 配方页；配套完整的 Minecraft 1.21.1 第一阶段工业科技树进度（Advancements）。
- **创造一键建造器、区块油田与 64 色纯平涂塑料块**：为全 7 台多方块机器配备创造模式一键建造器；并新增专为地图画、像素涂鸦与现代建筑设计的 64 色绝对纯平涂动态着色塑料块体系（16 色系 × 4 明暗度，仅 1 张纯白底图 + 代码动态 ARGB 着色，独立置于 `Real Industry | 塑料建材` 创造标签页），与抽油机及基岩油田共同衔接第二阶段石油化工。

> 详细开发记录见：[DEVLOG.md](./DEVLOG.md)

## 🗺️ 规划路线图

- [x] **第一阶段 · 选矿、钢铁冶金、矿渣水泥与精密锻造**：4 种地表刚需矿物世界生成、7 台真实比例多方块机器、矿渣制水泥与工业混凝土闭环、3D 管道、工程指南、JEI 与科技树。
- [ ] **第二阶段 · 石油化工与能源**：原油流体化与管道传输、常压分馏塔、柴油发电（FE）、塑料与硫化橡胶产线。
- [ ] **第三阶段 · 重化工与现代城建**：硫酸与化学浸出增产、浮法玻璃、工业载具、工业电弧炉与特种合金。
- [ ] **第四阶段 · 精密微电子**：洁净室多方块、单晶硅提纯、640nm 光刻机与芯片制造闭环。

## 🛠️ 版本与平台

- **模组加载器**：NeoForge
- **支持版本**：Minecraft **1.21.1+**（暂不考虑低版本及 Fabric）
