---
navigation:
  title: Compact Integrated Working Station
  icon: neoecoae_compat:compact_workstation_controller
  position: 20
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:compact_workstation_controller
  - neoecoae_compat:compact_workstation_casing
  - neoecoae_compat:compact_workstation_interface
---

# Compact Integrated Working Station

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

The **Compact Integrated Working Station** is an early-game `2 × 2 × 2` (8-block) multiblock workstation crafted on a standard crafting table with **halved energy consumption (0.5×)**.

## Key Specs

- **Structure Size**: `2 × 2 × 2` (8 blocks)
- **Energy Multiplier**: **0.5×**
- **Parallelism**: Base **64**; Overclocked T4 **4,096** / T6 **16,384** / T9 **65,536**
- **Upgrade Card Slots**: **1 slot** (supports all ECO & addon upgrade cards)
- **Pattern Bus Capacity**: Base 27 + up to 4 Capacity Cards (+9 each) = **63 slots**
- **ME & Power**: Connects via the **Compact Pattern Bus** (supports AE2LT Overload Frequency Cards); internal buffer charges smoothly from ME AE / Applied Flux FE

## Components & Assembly

<ItemGrid>
  <ItemIcon id="neoecoae_compat:compact_workstation_controller" />
  <ItemIcon id="neoecoae_compat:compact_workstation_casing" />
  <ItemIcon id="neoecoae_compat:compact_workstation_interface" />
  <ItemIcon id="neoecoae_compat:compact_workstation_input_hatch" />
  <ItemIcon id="neoecoae_compat:compact_workstation_output_hatch" />
</ItemGrid>

- **Bottom Layer (`y = 0`)**: Front-left `Casing`, front-right `Pattern Bus`; back-left `Output Hatch`, back-right `Input Hatch`.
- **Top Layer (`y = 1`)**: Front-left `Casing`, front-right `Controller`; back-left `Casing`, back-right `Casing` (may be replaced with an <ItemLink id="neoecoae:large_integrated_working_station_smart_cooling_module" /> which seamlessly adopts the Compact CTM hull).
- Place the controller and click the **Auto-Build** button on its left side bar to assemble automatically from your inventory. Toggle the top-right Smart Cooling & Formed preview icons in JEI to inspect both layouts.

## Controller Recipe

<RecipeFor id="neoecoae_compat:compact_workstation_controller" />
