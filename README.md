# Neo ECO Workstation Compat (`neoecoae_compat`)

An addon mod for **Neo ECO AE Extension** (Minecraft **1.21.1** · **NeoForge**) that expands the Integrated Working Station ecosystem with:

1. **Ender IO & Two-Tier Mekanism Upgrade Cards + Addon Recipe Adapters** (including SPS Polonium → Antimatter, Mekanism: Sun, Mekanism: More Machine, native JEI chemical rendering, AE2 `+` pattern encoding, and JEI Large Workstation controller catalysts)
2. **Two New Tiered Multiblock Workstations**:
   - **Compact Integrated Working Station** (`2×2×2`, early-game, 0.5× energy, 1/4 parallelism)
   - **Mega Integrated Working Station** (`5×3×3`, end-game, 2.0× energy, up to **2,147,483,647** parallelism, **dynamic `N+1` unlimited upgrade card slots**, dual stackable **270-slot pattern buses = 540 slots**)
3. **Full Ecosystem Integration**: ECO Smart Cooling Controller, ECO Network Pull Card (with JEI/EMI drag & adjustable stock in Buckets), AE2 Overflow Destruction Card (Overflow / Complete Void), native AE2TS / Thunderbolt / AE2LT batch crafting & Overload Frequency Card, multi-tick pre-charging for ultra-high-energy single crafts, and seamless 16-state connected textures (CTM) on all formed blocks.

---

## 功能简介 (中文)

### 1. 模组配方扩展升级卡（全配方游戏内独立可配置）
- **末影接口集成工作站升级卡**：
  - 接入 Ender IO **合金炉**（`enderio:alloy_smelting`，含冶炼模式开关）、**头颅装配机**（`enderio:slicing`）与 **SAG 磨粉机**（`enderio:sag_milling`）。
  - **SAG 磨粉机确定性比例化**：支持在配置中切换概率副产物模式——**不出（`NONE`） / 平衡（`BALANCED`，默认，中值磨球倍率 1.35× 产出 + 1.50× 概率） / 最高（`HIGHEST`，1.75× 产出 + 2.40× 概率）**；非整数期望严格按最小公倍数整数倍增（可配置倍增上限，默认 `100`），且严格遵守 `BonusType.NONE` 防刷机制，完全适配 AE2 确定性下单。
- **两档通用机械集成工作站升级卡**：
  - **基础通用机械升级卡**（前期可直接在单方块集成工作站合成，无需空白卡）：解锁粉碎机、富集仓、电力熔炉、精密锯木机、冶金灌注机、锇压缩机、化学氧化机与化学品转化。
  - **通用机械升级卡**（高阶完整卡，向下兼容全部基础卡配方）：额外解锁融合机、热力蒸馏、矿倍化工、核能、反质子核合成、回旋式气液转换机（双向蒸发+冷凝）、**超临界移相器（SPS：钋 → 反物质，自动同步 Mek 实时配置并支持单份超重能耗分 tick 蓄能）**，以及可选附属 **Mekanism: Sun**（组装机、合金炉、默认关闭且带 `1024× + 消耗 1 机器` 平衡开关的嬗变机）与 **Mekanism: More Machine**（回收机 ×10/×100 精确整数化、环境气体收集器消耗 1 机器 → `10 B` 不稳定维度气体）。
- **JEI 化学品 + 控制器催化剂完整兼容 & 游戏内配置界面**：大型集成工作站 JEI 配方页左上角直接显示小型/巨型工作站主方块，并原生显示气体/灌注/浆液/流体化学品槽，支持 AE2 样板编码终端 `+` 一键填入（需安装 Applied Mekanistics）；在 Mods 列表点击「配置」即可热重载全部开关。
- 所有第三方模组（Ender IO、Mekanism、Mekanism: Sun、Mekanism: More Machine、Applied Mekanistics、Applied Flux、JEI、AE2LT、AE2TS、Thunderbolt）均为**可选依赖**，缺失时自动安全跳过。

---

### 2. 两套全新多方块集成工作站

| 特性 | 小型集成工作站（前期） | 原版大型集成工作站 | 巨型集成工作站（后期） |
| :--- | :--- | :--- | :--- |
| **结构尺寸** | `2 × 2 × 2`（8 方块） | `3 × 3 × 3`（27 方块） | `5 × 3 × 3`（45 方块，主方块抬升至顶部中央 `(1,2,0)`） |
| **能耗倍率** | **0.5×**（减半） | 1.0× | **2.0×**（`BigDecimal` 防溢出） |
| **并行上限（常规 / T4 / T6 / T9）** | **64 / 512 / 8,192 / 65,536** | 256 / 16,384 / 65,536 / 262,144 | **1,024 / 32,768 / 4,194,304 / 2,147,483,647** |
| **升级卡槽位** | **1 槽** | 1 槽 | **动态 `N+1` 无上限槽位**（自动紧凑伸缩，可装下全部不重复升级卡） |
| **样板总线容量** | 基础 27 + 4 容量卡 × 9 = **63 格** | 基础 36 + 4 × 9 = 72 格 | 单总线 **270 格**（基础 54 + 8×27），支持 `(1,0,2)` 与 `(1,1,2)` 垂直双总线扩充至 **540 格** |
| **成型连接纹理** | 全方块 16 态无缝 CTM（含前面板配对进气/总线饰板） | 原生模型 | 全方块 16 态无缝 CTM + 超导核心金属法兰接口锁边 |
| **ECO 智能冷却控制器** | 完全兼容（`(1,1,1)`，联动切换外壳） | 原生支持 | 完全兼容（背面顶部中央 `(1,2,2)` 或未装双总线时 `(1,1,2)`，联动切换外壳） |
| **AE / 过载频率卡 / 内部能量缓存** | 通过样板总线连接，自动从 ME 网络 AE / Applied Flux FE 充电 | 通过样板总线连接 | 通过样板总线连接，自动平滑从 ME 网络 AE / Applied Flux FE 充电 |
| **JEI 预览 & 一键搭建** | 支持（左下角并行/超频/尺寸 + 右上角温控切换） | 原生支持 | 支持（左下角并行/超频/尺寸 + 右上角温控/双总线切换） |
| **GuideME 游戏内指南** | 悬停按 `G` 直达 + 界面左侧 `?` 按钮（中英双语 + 3D 场景） | 原生支持 | 悬停按 `G` 直达 + 界面左侧 `?` 按钮（中英双语 + 3D 场景） |

### 3. 冷却液输入/输出仓升级与 ECO 风格界面
- **冷却液输入仓**：支持插入 ECO **网络拉取卡（`neoecoae:network_pull_card`）**，支持从 **JEI / EMI 拖入流体标记** 以及自定义 **维持库存量（单位 B，点击 ±1B / Shift ±64B / Ctrl ±512B）**，自动从 ME 网络补足或退回多余冷却液。
- **冷却液输出仓**：支持插入 AE2 原版 **溢出销毁卡（`ae2:void_card`）**，支持在界面内一键切换 **溢出销毁**（储罐满后销毁多余热冷却液）与 **完全销毁**（立即销毁全部热冷却液）。
- **控制器界面**：采用 ECO/AE2 原生风格图集，内置并行占用量进度条、右下角可滚轮滚动的 3 行任务队列（右键阻塞批次退料）、左侧 `HostSideButtonBar` 外挂按钮（AE/FE 供电优先、°C/K/°F 单位、一键搭建/退料）、双冷却液流体槽以及完全同步 ECO 的温度热力学与 `CraftingListCard` 悬浮卡片。

---

## Requirements

- **Minecraft**: `1.21.1`
- **NeoForge**: `>= 21.1.0`
- **Neo ECO AE Extension (`neoecoae`)**: `>= 21.3.0`
- **Applied Energistics 2**: `19.2.x`
- **Optional Integrations**: Ender IO (`>= 8.0.0`), Mekanism (`>= 10.7.0`), Mekanism: Sun, Mekanism: More Machine, Applied Mekanistics, Applied Flux, JEI, AE2 Lightning Tech (`ae2lt`), AE2 Time Tech (`ae2ts`), Thunderbolt

---

## Building from Source

Requires **JDK 21**.

```bash
./gradlew build
```

Built JARs are emitted to `build/libs/neoecoae_compat-1.21.1-<version>.jar`.

---

## License

Code is licensed under the [GNU General Public License v3.0 (GPLv3)](LICENSE), in alignment with upstream Neo ECO AE Extension. Artwork attribution and third-party ownership notices are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
