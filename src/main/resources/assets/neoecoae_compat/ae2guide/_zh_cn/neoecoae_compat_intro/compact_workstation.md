---
navigation:
  title: 小型集成工作站
  icon: neoecoae_compat:compact_workstation_controller
  position: 20
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:compact_workstation_controller
  - neoecoae_compat:compact_workstation_casing
  - neoecoae_compat:compact_workstation_interface
---

# 小型集成工作站

<GameScene interactive={true} fullWidth={true} zoom="4">
  <Block id="neoecoae_compat:compact_workstation_casing" p:formed="true" x="0" y="0" z="0" />
  <Block id="neoecoae_compat:compact_workstation_interface" p:facing="north" p:formed="true" x="1" y="0" z="0" />
  <Block id="neoecoae_compat:compact_workstation_output_hatch" p:formed="true" x="0" y="0" z="1" />
  <Block id="neoecoae_compat:compact_workstation_input_hatch" p:formed="true" x="1" y="0" z="1" />
  <Block id="neoecoae_compat:compact_workstation_casing" p:formed="true" x="0" y="1" z="0" />
  <Block id="neoecoae_compat:compact_workstation_controller" p:facing="north" p:formed="true" x="1" y="1" z="0" />
  <Block id="neoecoae_compat:compact_workstation_casing" p:formed="true" x="0" y="1" z="1" />
  <Block id="neoecoae_compat:compact_workstation_casing" p:formed="true" x="1" y="1" z="1" />
</GameScene>

**小型集成工作站**是一套紧凑的 `2 × 2 × 2`（仅 8 方块）前期多方块集成工作站。所有组件均使用常规工作台配方制造，造价低廉、**能耗减半（0.5×）**，适合在前期快速建立自动化产线。

## 核心参数

- **结构尺寸**：`2 × 2 × 2`（共 8 方块）
- **能耗倍率**：**0.5×**（同等配方耗电仅为原版大型工作站的一半）
- **并行上限**：常规 **64**；超频 T4 **4,096** / T6 **16,384** / T9 **65,536**
- **升级卡槽位**：**1 槽**（支持 ECO 原版卡及本模组 EIO / Mekanism 升级卡）
- **样板总线容量**：基础 27 格 + 最多 4 张容量卡（每张 +9 格）= **63 格**
- **联网与供电**：通过**小型工作站智能样板总线**接入 ME 网络（支持闪电科技过载频率卡）；控制器内置能量缓存会自动平滑从 ME 网络 AE / Applied Flux FE 充电

## 所需组件与搭建

<ItemGrid>
  <ItemIcon id="neoecoae_compat:compact_workstation_controller" />
  <ItemIcon id="neoecoae_compat:compact_workstation_casing" />
  <ItemIcon id="neoecoae_compat:compact_workstation_interface" />
  <ItemIcon id="neoecoae_compat:compact_workstation_input_hatch" />
  <ItemIcon id="neoecoae_compat:compact_workstation_output_hatch" />
</ItemGrid>

- **下层（`y = 0`）**：前左 `外壳`、前右 `智能样板总线`；后左 `冷却液输出仓`、后右 `冷却液输入仓`。
- **上层（`y = 1`）**：前左 `外壳`、前右 `主方块（控制器）`；后左 `外壳`、后右 `外壳`（可替换为 <ItemLink id="neoecoae:large_integrated_working_station_smart_cooling_module" />，联动切换紧凑外壳纹理）。
- 放置主方块后，在控制器界面左侧点击**一键搭建**按钮，即可按背包材料自动补齐整机；JEI 多方块预览右上角也可切换显示智能温控模块与成型外观。

## 主方块合成

<RecipeFor id="neoecoae_compat:compact_workstation_controller" />
