---
navigation:
  title: 模组扩展升级卡
  icon: neoecoae_compat:workstation_module_mekanism
  position: 10
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:workstation_module_enderio
  - neoecoae_compat:workstation_module_mekanism
---

# 模组扩展升级卡

本模组新增两张集成工作站升级卡，既可插入原版 ECO 大型集成工作站，也可插入本模组的小型/巨型集成工作站（巨型支持 6 卡同时生效）。

<ItemGrid>
  <ItemIcon id="neoecoae_compat:workstation_module_enderio" />
  <ItemIcon id="neoecoae_compat:workstation_module_mekanism" />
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
  - **整数倍增规则**：若换算后的期望产出不是整数，配方会自动按最小公倍数整体等比例倍增为整数输入输出（可在配置中调节倍增上限 `sagMillMaxScale`，默认 `100`，填 `0` 不设上限）；对标注 `BonusType.NONE` 的锭磨粉配方严格不倍增，杜绝刷矿物。

---

## 通用机械集成工作站升级卡

<RecipeFor id="neoecoae_compat:workstation_module_mekanism" />

支持接入 Mekanism **全部 25 类**机器配方（涵盖粉碎、富集、熔炉、冶金灌注、锇压缩、提纯、压射、反质子核合成、加压反应室、化学氧化/转化/结晶/溶解/清洗/灌注、太阳能中子活化、同位素离心、电解分离、回旋气液转换、热力蒸馏等）：

- **默认配置**：除 **融合机、精密锯木机、颜料提取机、颜料混合器、涂装器** 默认关闭外，其余 20 类机器默认全部开启；全部 25 类均可在配置页按需自由勾选。
- **回旋气液转换机双向支持**：同一条双向回旋配方（包含 KubeJS 自定义配方）会自动同时生成 **去冷凝（流体 → 化学品）** 与 **冷凝（化学品 → 流体）** 两条独立配方。
- **JEI 化学品完整兼容**：安装 **Applied Mekanistics** 后，大型集成工作站 JEI 配方页会自动渲染气体/浆液/灌注/颜料化学品槽，支持 AE2 样板编码终端 `+` 一键填入化学品原料与产物。
- **额外化学品自动拉取**：若某条 Mekanism 配方需要灌注/气体等额外化学品，即使样板中未显式编码，工作站也会自动从 ME 网络扣除对应化学品。
