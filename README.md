# Neo ECO Workstation Compat (`neoecoae_compat`)

[English](README.md) · [简体中文](README_ZH_CN.md)

Adds Ender IO and Mekanism recipe upgrade cards for the Integrated Working Station in Neo ECO AE Extension 1.21.1, plus two new multiblock workstations for early and late game.

Full parameters are in the in-game guide: hover a mod item and press `G`, or click `?` on the left of the workstation UI.

## Installation

1. Install Minecraft `1.21.1` and a compatible NeoForge `21.1.x`.
2. Install AE2 `19.2.x` and Neo ECO AE Extension `>= 21.3.0`.
3. Add optional integrations as needed:
   - Ender IO `>= 8.0.0` — Ender IO upgrade card recipes.
   - Mekanism `>= 10.7.0` — two-tier Mekanism upgrade card recipes.
   - Mekanism: Sun / Mekanism: More Machine — extra machine recipes.
   - Applied Mekanistics — chemical components and AE2 pattern encoding.
   - Applied Flux — FE power.
   - JEI — chemical slots and recipe preview.
   - ae2lt / ae2ts / Thunderbolt — batch crafting and Overload Frequency Card.
4. Drop the neoecoae_compat release JAR into `mods` and launch.

## Upgrade cards

- **Ender IO Integrated Working Station Upgrade Card**: Ender IO alloy smelter (including smelting), slice'n'splice, SAG mill.
- **Basic Mekanism Integrated Working Station Upgrade Card**: Mekanism crusher, enrichment chamber, powered furnace, precision sawmill, metallurgic infuser, osmium compressor, chemical oxidizer, chemical converter.
- **Mekanism Integrated Working Station Upgrade Card**: all Basic card recipes, plus fusion reactor, thermal distillation, ore processing, nuclear, antiprotonic nucleosynthesizer, rotary condenser/evaporator, and SPS (polonium → antimatter); Mekanism: Sun assembler, alloyer, transmutator; Mekanism: More Machine recycler, ambient gas collector.

## Two new workstations

Compact Integrated Working Station `2×2×2`, Mega Integrated Working Station `5×3×3`, both with automatic build support.

## Coolant bays and controller UI

Coolant input bay supports the ECO network pull card, output bay supports the AE2 void card. Controller UI stays in sync with ECO.

## Building

Run `./gradlew build` with JDK 21; output goes to `build/libs/`.

## License

Code is licensed under GPLv3, in alignment with upstream Neo ECO AE Extension. Artwork attribution and third-party ownership notices are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
