---
navigation:
  title: Mod Upgrade Cards
  icon: neoecoae_compat:workstation_module_mekanism
  position: 10
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:workstation_module_enderio
  - neoecoae_compat:workstation_module_mekanism_basic
  - neoecoae_compat:workstation_module_mekanism
  - neoecoae_compat:workstation_module_powah
---

# Mod Upgrade Cards

This addon adds four workstation upgrade cards that work in vanilla ECO Large Integrated Working Stations as well as Compact and Mega workstations (Mega features dynamic `N+1` unlimited upgrade slots).

<ItemGrid>
  <ItemIcon id="neoecoae_compat:workstation_module_enderio" />
  <ItemIcon id="neoecoae_compat:workstation_module_mekanism_basic" />
  <ItemIcon id="neoecoae_compat:workstation_module_mekanism" />
  <ItemIcon id="neoecoae_compat:workstation_module_powah" />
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
  - **Integer Scaling**: Non-integer expected yields are scaled cleanly by exact LCM into integer ratios (configurable cap `sagMillMaxScale`, default `40`, `0` = unlimited). Recipes flagged `BonusType.NONE` (such as ingot grinding) are never multiplied.

---

## Basic Mekanism Workstation Upgrade Card

<RecipeFor id="neoecoae_compat:workstation_module_mekanism_basic" />

An early-to-mid-game Mekanism upgrade card craftable directly in the single-block Integrated Working Station (no empty upgrade card required—crafted from 8 Pattern Providers, 16 Ultimate Control Circuits, and core Mekanism machines). Unlocks:

- **Crusher, Enrichment Chamber, Energized Smelter, and Precision Sawmill**
- **Metallurgic Infuser, Osmium Compressor, Chemical Oxidizer, and Chemical Conversion** (when **Applied Mekanistics** is loaded, giving a complete self-contained early-game infusion & osmium compression loop)

---

## Mekanism Workstation Upgrade Card

<RecipeFor id="neoecoae_compat:workstation_module_mekanism" />

**Fully downward-compatible with the Basic Mekanism Upgrade Card**: installing this card automatically unlocks every Basic Mekanism machine plus all late-game chemical, nuclear, antimatter, and addon machines:

- **Late-Game Mekanism**: Combiner, Thermal Evaporation, Purification, Injection, Antiprotonic Nucleosynthesizer, PRC, Crystallizing/Dissolution/Washing/Chemical Infusing, Solar Neutron Activator, Isotopic Centrifuge, Electrolytic Separator, Bidirectional Rotary Condensentrator, and optional Pigment/Painting machines.
- **Supercritical Phase Shifter (SPS: Polonium → Antimatter)**: Dynamically synced with Mekanism's live `[sps]` config (default `1,000 mB Polonium → 1 mB Antimatter`, `400M FE`). Compact & Mega controllers support multi-tick energy pre-charging for ultra-high-energy single crafts so SPS orders never stall on instantaneous power caps.
- **Mekanism: Sun Support (Optional)**: Adapts **Assembler (`mekanism:assemble`)**, **Alloyer (`mekanism:alloyer`)**, and optional **Transmutator (`mekanism:transmutation`)** (off by default, with Balance Mode on by default: `1024× input + 1× consumed Transmutator → 1024× output`).
- **Mekanism: More Machine Support (Optional)**: Adapts **Recycler (`mekanism:recycling`)** (exact ×10 / ×100 integer batching) and **Ambient Gas Collector** (`1× consumed machine → 10 B Unstable Dimensional Gas`).
- **JEI Chemical & Catalyst Integration**: Compact and Mega controllers appear in the JEI Large Working Station catalyst sidebar alongside native chemical slots and automatic extra-chemical ME pull.

---

## Powah! Workstation Upgrade Card

<RecipeFor id="neoecoae_compat:workstation_module_powah" />

- **Energizing Orb (`powah:energizing`)**: Enabled by default whenever **Powah!** is loaded. Adapts all energizing recipes (up to 6 item inputs, pure FE energy cost including multi-million-FE Nitro recipes with seamless multi-tick pre-charging and AE/FE priority support).
