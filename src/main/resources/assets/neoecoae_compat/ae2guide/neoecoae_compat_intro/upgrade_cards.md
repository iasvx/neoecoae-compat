---
navigation:
  title: Mod Upgrade Cards
  icon: neoecoae_compat:workstation_module_mekanism
  position: 10
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:workstation_module_enderio
  - neoecoae_compat:workstation_module_mekanism
---

# Mod Upgrade Cards

This addon adds two workstation upgrade cards that work in vanilla ECO Large Integrated Working Stations as well as Compact and Mega workstations (Mega supports up to 6 active cards simultaneously).

<ItemGrid>
  <ItemIcon id="neoecoae_compat:workstation_module_enderio" />
  <ItemIcon id="neoecoae_compat:workstation_module_mekanism" />
</ItemGrid>

Every recipe category can be toggled individually via **Mods → Neo ECO Workstation Compat → Config** with instant hot-reload—no restart required.

---

## Ender IO Workstation Upgrade Card

<RecipeFor id="neoecoae_compat:workstation_module_enderio" />

Supports three Ender IO recipe categories (each individually toggleable):

- **Alloy Smelter (`enderio:alloy_smelting`)**: Enabled by default, with an optional toggle for vanilla furnace smelting recipes.
- **Slice'N'Splice (`enderio:slicing`)**: Enabled by default, adapting all 6-slot splicing recipes.
- **SAG Mill (`enderio:sag_milling`)**: Enabled by default, converting probabilistic outputs into **100% deterministic proportional recipes** for reliable AE2 autocrafting:
  - **NONE**: Guaranteed 100% outputs only, with no grinding-ball bonus or chance byproducts.
  - **BALANCED (default)**: Mid-tier grinding-ball expectation (`1.35×` main output, `1.50×` bonus chance).
  - **HIGHEST**: Top-tier grinding-ball expectation (`1.75×` main output, `2.40×` bonus chance).
  - **Integer Scaling**: Non-integer expected yields are scaled cleanly by exact LCM into integer ratios (configurable cap `sagMillMaxScale`, default `100`, `0` = unlimited). Recipes flagged `BonusType.NONE` (such as ingot grinding) are never multiplied.

---

## Mekanism Workstation Upgrade Card

<RecipeFor id="neoecoae_compat:workstation_module_mekanism" />

Supports **all 25 Mekanism machine recipe types** (Crushing, Enriching, Smelting, Metallurgic Infusing, Compressing, Purifying, Injecting, Nucleosynthesizing, PRC, Chemical Oxidizing/Conversion/Crystallizing/Dissolution/Washing/Infusing, Solar Neutron Activating, Isotopic Centrifuging, Electrolytic Separating, Rotary Condensentrating, Thermal Evaporating, and optional Combining, Sawing, and Pigment/Painting machines):

- **Defaults**: 20 recipe types are enabled out of the box; **Combining, Precision Sawmill, Pigment Extracting, Pigment Mixing, and Painting** default OFF and can be enabled anytime in the config screen.
- **Bidirectional Rotary Condensentrator**: Each bidirectional rotary recipe (including KubeJS custom recipes) emits both **Decondensentrating (Fluid → Chemical)** and **Condensentrating (Chemical → Fluid)** recipes.
- **Full JEI Chemical Integration**: With **Applied Mekanistics** installed, JEI displays chemical inputs/outputs natively and AE2's `+` pattern transfer fills chemicals directly into encoded patterns.
- **Automatic Extra Chemical Pull**: Required infusion/gas chemicals omitted from a pattern are automatically pulled from the ME network during processing.
