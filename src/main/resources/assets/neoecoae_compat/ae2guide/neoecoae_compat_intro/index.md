---
navigation:
  title: Neo ECO Workstation Compat
  icon: neoecoae_compat:mega_workstation_controller
  position: 150
---

# Neo ECO Workstation Compat

**Neo ECO Workstation Compat (`neoecoae_compat`)** expands Neo ECO AE Extension with cross-mod upgrade cards and two new multiblock Integrated Working Station tiers covering early-game entry through end-game 2.1B-parallel automation.

Hover over any block or item from this addon in your inventory or JEI and **hold G** to jump straight to its guide page, or click the **?** button on the left side of any workstation or hatch GUI.

## Tiered Workstation Comparison

| Feature | Compact Workstation (Early) | Vanilla ECO Large | Mega Workstation (End-Game) |
| :--- | :---: | :---: | :---: |
| **Dimensions** | `2 × 2 × 2` (8 blocks) | `3 × 2 × 2` (12 blocks) | `5 × 3 × 3` (45 blocks) |
| **Energy Multiplier** | **0.5× (Halved)** | 1.0× | **2.0× (BigDecimal overflow-safe)** |
| **Base Parallelism** | **64** | 256 | **1,024** |
| **Overclocked Ceiling (T4 / T6 / T9)** | **512 / 8,192 / 65,536** | 16,384 / 65,536 / 262,144 | **32,768 / 4.19M / 2,147,483,647** |
| **Upgrade Card Slots** | 1 slot | 1 slot | **Dynamic `N + 1` (all unique cards)** |
| **Pattern Bus Capacity** | Up to **63 slots** (27 + 4×9) | Up to 72 slots | **270 slots** (single) / **540 slots** (dual) |
| **ECO Smart Cooling Module** | Supported at `(1,1,1)` | Native | Supported at `(1,2,2)` or `(1,1,2)` |

## Quick Navigation

- Integrate **Ender IO** and **Mekanism** recipes into any ECO workstation: [Mod Upgrade Cards](upgrade_cards.md).
- Start multiblock processing early with half energy cost: [Compact Integrated Working Station](compact_workstation.md).
- Scale to 2.1B parallel crafts, dynamic `N + 1` upgrade slots, and 540 pattern slots: [Mega Integrated Working Station](mega_workstation.md).
- Configure Network Pull Cards, JEI fluid drag, Overflow/Complete Void modes, and Smart Cooling: [Coolant Hatches & Thermal Control](cooling_hatches.md).

<SubPages icons={true} />
