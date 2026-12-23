# Neo ECO Workstation Compat (`neoecoae_compat`)

An addon mod for **Neo ECO AE Extension** (Minecraft **1.21.1** · **NeoForge**) that expands the Integrated Working Station ecosystem with:

1. **Ender IO & Mekanism Upgrade Cards + Recipe Adapters** (with native JEI chemical rendering & AE2 `+` pattern encoding)
2. **Two New Tiered Multiblock Workstations**:
   - **Compact Integrated Working Station** (`2×2×2`, early-game, 0.5× energy, 1/4 parallelism)
   - **Mega Integrated Working Station** (`5×3×3`, end-game, 2.0× energy, up to **2,147,483,647** parallelism, **6 simultaneous upgrade cards**, dual stackable **270-slot pattern buses = 540 slots**)
3. **Full Ecosystem Integration**: ECO Smart Cooling Controller, ECO Network Pull Card (with JEI/EMI drag & adjustable stock in Buckets), AE2 Overflow Destruction Card (Overflow / Complete Void), Thunderbolt / AE2LT batch crafting & Overload Frequency Card, and seamless 16-state connected textures (CTM) on all formed blocks.

---

## 功能简介 (中文)

### 1. 模组配方扩展升级卡
- **末影接口集成工作站升级卡**：接入 Ender IO 合金炉（`enderio:alloy_smelting`）全部配方。
- **通用机械集成工作站升级卡**：接入 Mekanism **22 类**机器配方（涵盖粉碎、富集、熔炉、融合、精密锯木、冶金灌注、锇压缩、提纯、压射、反质子核合成、加压反应室、化学氧化/转化/结晶/溶解/清洗/灌注、太阳能中子活化、同位素离心、电解分离、回旋气液转换、热力蒸馏；已排除颜料提取/混合/涂装机）。
- **JEI 化学品完整兼容**：通过客户端 Mixin 调用 `MekanismJEI.TYPE_CHEMICAL`，在大型集成工作站 JEI 配方页中正常显示气体/灌注/浆液/流体化学品，支持 AE2 样板编码终端 `+` 一键填入（需安装 Applied Mekanistics）。
- 所有第三方模组（Ender IO、Mekanism、Applied Mekanistics、JEI）均为**可选依赖**，缺失时自动安全跳过。

---

### 2. 两套全新多方块集成工作站

| 特性 | 小型集成工作站（前期） | 原版大型集成工作站 | 巨型集成工作站（后期） |
| :--- | :--- | :--- | :--- |
| **结构尺寸** | `2 × 2 × 2`（8 方块） | `3 × 3 × 3`（27 方块） | `5 × 3 × 3`（45 方块） |
| **能耗倍率** | **0.5×**（减半） | 1.0× | **2.0×**（`BigDecimal` 防溢出） |
| **并行上限（常规 / T2 / T6 / T9）** | **64 / 4,096 / 16,384 / 65,536** | 256 / 16,384 / 65,536 / 262,144 | **1,024 / 16,777,216 / 268,435,456 / 2,147,483,647** |
| **升级卡槽位** | **1 槽** | 1 槽 | **6 槽同时生效**（自动择优） |
| **样板总线容量** | 基础 27 + 4 容量卡 × 9 = **63 格** | 基础 36 + 4 × 9 = 72 格 | 单总线 **270 格**（基础 54 + 8×27），支持正上方再叠加 1 个总线扩充至 **540 格** |
| **成型连接纹理** | 全方块 16 态无缝 CTM | 原生模型 | 全方块 16 态无缝 CTM（含超导核心） |
| **ECO 智能冷却控制器** | 完全兼容（且联动切换连接外壳） | 原生支持 | 完全兼容（且联动切换连接外壳） |
| **AE / 过载频率卡连接** | 通过样板总线连接（兼容闪电科技过载频率卡） | 通过样板总线连接 | 通过样板总线连接（兼容闪电科技过载频率卡） |
| **JEI 预览 & 一键搭建** | 支持 | 原生支持 | 支持 |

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
- **Optional Integrations**: Ender IO (`>= 8.0.0`), Mekanism (`>= 10.7.0`), Applied Mekanistics, Applied Flux, JEI, AE2 Lightning Tech (`ae2lt`)

---

## Building from Source

Requires **JDK 21**.

```bash
./gradlew build
```

Built JARs are emitted to `build/libs/neoecoae_compat-1.21.1-<version>.jar`.

---

## License

Licensed under the [MIT License](LICENSE).
