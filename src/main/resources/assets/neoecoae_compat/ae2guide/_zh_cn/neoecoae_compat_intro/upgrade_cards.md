---
navigation:
  title: 模组扩展升级卡
  icon: neoecoae_compat:workstation_module_mekanism
  position: 10
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:workstation_module_enderio
  - neoecoae_compat:workstation_module_mekanism_basic
  - neoecoae_compat:workstation_module_mekanism
  - neoecoae_compat:workstation_module_powah
---

# 模组扩展升级卡

本模组新增四张集成工作站升级卡，既可插入原版 ECO 大型集成工作站，也可插入本模组的小型/巨型集成工作站（巨型支持动态 `N+1` 无上限升级卡槽同时生效）。

<ItemGrid>
  <ItemIcon id="neoecoae_compat:workstation_module_enderio" />
  <ItemIcon id="neoecoae_compat:workstation_module_mekanism_basic" />
  <ItemIcon id="neoecoae_compat:workstation_module_mekanism" />
  <ItemIcon id="neoecoae_compat:workstation_module_powah" />
</ItemGrid>

所有配方类型均可在 **Mods 列表 → Neo ECO Workstation Compat → 配置** 中独立开关，保存后立即热重载生效，无需重启游戏。

---

## 末影接口集成工作站升级卡

<RecipeFor id="neoecoae_compat:workstation_module_enderio" />

支持接入以下 Ender IO 机器配方（均可独立开关）：

- **合金炉（`enderio:alloy_smelting`）**：默认开启，同时支持开启/关闭合金炉普通烧炼配方。
- **头颅装配机（`enderio:slicing`）**：默认开启，自动按格适配 6 槽装配配方。
- **SAG 磨粉机（`enderio:sag_milling`）**：默认开启，针对概率副产物做了**完全确定性比例转换**，消除概率波动以兼容 AE2 自动合成：
  - **不出（`NONE`）**：仅保留 100% 必出产物，不含磨球加成与概率副产物。
  - **平衡（`BALANCED`，默认）**：按中档磨球取平衡值（产出 ×1.35、副产概率 ×1.50）。
  - **最高（`HIGHEST`）**：按高档磨球取最高期望（产出 ×1.75、副产概率 ×2.40）。
  - **整数倍增规则**：若换算后的期望产出不是整数，配方会自动按最小公倍数整体等比例倍增为整数输入输出（可在配置中调节倍增上限 `sagMillMaxScale`，默认 `40`，填 `0` 不设上限）；对标注 `BonusType.NONE` 的锭磨粉配方严格不倍增，杜绝刷矿物。

---

## 基础通用机械集成工作站升级卡

<RecipeFor id="neoecoae_compat:workstation_module_mekanism_basic" />

面向前中期设计的通用机械升级卡，可直接在单方块集成工作站中合成（无需空白升级卡，消耗 8 个样板供应器、16 个终极控制电路及基础通用机械机器）。解锁以下基础机器：

- **粉碎机、富集仓、电力熔炉、精密锯木机**（纯物品基础处理）
- **冶金灌注机、锇压缩机、化学氧化机、化学品转化**（安装 **Applied Mekanistics** 后启用，实现前期灌注与锇压缩闭环）

---

## 通用机械集成工作站升级卡

<RecipeFor id="neoecoae_compat:workstation_module_mekanism" />

**完整向下兼容基础通用机械升级卡**：插入本卡自动涵盖全部基础机器，并额外解锁全套后期化工/矿倍/核能/反物质与附属机器：

- **Mek 原版高阶机器**：融合机、热力蒸馏塔、提纯仓、化学压射室、反质子核合成器、加压反应室、化学结晶/溶解/清洗/灌注、太阳能中子活化器、同位素离心机、电解分离器、回旋式气液转换机（蒸发+冷凝双向）及可选颜料三件套。
- **超临界移相器（SPS：钋 → 反物质）**：自动同步 Mekanism 实时配置（默认 `1,000 mB 钋 → 1 mB 反物质`，`400M FE`）；小型与巨型工作站支持单份超重能耗分 tick 蓄能，避免瞬间电量不足卡死。
- **Mekanism: Sun（人造太阳）附属支持**（可选）：自动适配 **组装机（`mekanism:assemble`）**、**合金炉（`mekanism:alloyer`）** 以及默认关闭的 **嬗变机（`mekanism:transmutation`）**（默认开启平衡模式：`1024× 原料 + 消耗 1× 嬗变机 → 1024× 产物`）。
- **Mekanism: More Machine（更多机器）附属支持**（可选）：自动适配 **回收机（`mekanism:recycling`）**（自动按 ×10 或 ×100 化为精确整数配方）与 **环境气体收集器**（消耗 1 个机器 → `10 B` 不稳定维度气体）。
- **JEI 化学品与工作站催化剂兼容**：JEI 大型集成工作站配方页左上角同时显示小型/巨型工作站控制器，并原生渲染气体/浆液/灌注化学品槽，支持 AE2 `+` 样板编码与缺失化学品自动拉取。

---

## Powah! 集成工作站升级卡

<RecipeFor id="neoecoae_compat:workstation_module_powah" />

- **充能球（`powah:energizing`）**：安装 **Powah!** 后默认开启，自动适配全部充能球配方（最多 6 格物品输入、纯 FE 能耗，兼容下界之星/硝基水晶等千万级 FE 高耗能配方与跨 tick 蓄能）。
