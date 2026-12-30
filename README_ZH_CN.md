# Neo ECO Workstation Compat (`neoecoae_compat`)

[English](README.md) · [简体中文](README_ZH_CN.md)

本模组为Neo ECO AE Extension集成工作站添加 Ender IO 和 Mekanism 配方的升级卡，并新增前期和后期两套多方块集成工作站。

详细参数见游戏内指南：悬停本模组物品按 `G`，或点工作站界面左侧 `?`。

## 安装

1. 安装 Minecraft `1.21.1` 与兼容的 NeoForge `21.1.x`。
2. 安装 AE2 `19.2.x` 与 Neo ECO AE Extension `>= 21.3.0`。
3. 按需添加可选集成：
   - Ender IO `>= 8.0.0` —— 末影接口升级卡配方。
   - Mekanism `>= 10.7.0` —— 两档通用机械升级卡配方。
   - Mekanism: Sun / Mekanism: More Machine —— 额外机器配方。
   - Applied Mekanistics —— 化学品元件与 AE2 样板编码。
   - Applied Flux —— FE 供电。
   - JEI —— 化学品槽与配方预览。
   - ae2lt / ae2ts / Thunderbolt —— 批量合成与过载频率卡。
4. 将 neoecoae_compat 发布 JAR 放入 `mods`，启动游戏。

## 升级卡

- **末影接口集成工作站升级卡**：Ender IO 合金炉（含冶炼）、头颅装配机、SAG 磨粉机。
- **基础通用机械集成工作站升级卡**：Mekanism 粉碎机、富集仓、电力熔炉、精密锯木机、冶金灌注机、锇压缩机、化学氧化机、化学品转化。
- **通用机械集成工作站升级卡**：上述基础卡全部配方，加 Mekanism 融合机、热力蒸馏、矿倍化工、核能、反质子核合成、回旋式气液转换机、超临界移相器（SPS，钋 → 反物质）；Mekanism: Sun 组装机、合金炉、嬗变机；Mekanism: More Machine 回收机、环境气体收集器。

## 两种新工作站

小型集成工作站 `2×2×2`，巨型集成工作站 `5×3×3`，都支持自动搭建。

## 冷却仓和控制器界面

冷却液输入仓支持 ECO 网络拉取卡，输出仓支持 AE2 溢出销毁卡。控制器界面功能与 ECO 同步。

## 构建

在 JDK 21 里 `./gradlew build`，产物在 `build/libs/`。

## 授权

代码按 GPLv3 发布，与上游 Neo ECO AE Extension 对齐。贴图归属与第三方权属见 [THIRD\_PARTY\_NOTICES.md](THIRD_PARTY_NOTICES.md)。
