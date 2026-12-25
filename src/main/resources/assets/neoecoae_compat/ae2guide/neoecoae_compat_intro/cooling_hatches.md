---
navigation:
  title: Coolant Hatches & Thermal Control
  icon: neoecoae_compat:mega_workstation_input_hatch
  position: 40
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:compact_workstation_input_hatch
  - neoecoae_compat:compact_workstation_output_hatch
  - neoecoae_compat:mega_workstation_input_hatch
  - neoecoae_compat:mega_workstation_output_hatch
---

# Coolant Hatches & Thermal Control

Both Compact and Mega workstations follow ECO's native thermal & coolant mechanics while adding built-in automation upgrades to their Coolant Input and Output Hatches.

<ItemGrid>
  <ItemIcon id="neoecoae_compat:compact_workstation_input_hatch" />
  <ItemIcon id="neoecoae_compat:compact_workstation_output_hatch" />
  <ItemIcon id="neoecoae_compat:mega_workstation_input_hatch" />
  <ItemIcon id="neoecoae_compat:mega_workstation_output_hatch" />
</ItemGrid>

---

## Coolant Input Hatch

- **Network Pull Card Slot**: Accepts ECO's <ItemLink id="neoecoae:network_pull_card" /> to automatically restock coolant from your ME network.
- **JEI / EMI Fluid Drag**: Drag any coolant directly from JEI / EMI into the phantom filter slot to mark it; leave blank to auto-select based on workstation needs.
- **Target Stock Control (unified `B` unit)**: Type a bucket count directly or adjust with `-` / `+`:
  - Click: **±1 B**
  - Shift-click: **±64 B**
  - Ctrl-click: **±512 B**
- Excess or unmarked fluid is automatically returned to the ME network.

---

## Coolant Output Hatch

- **Overflow Destruction Card Slot**: Accepts AE2's <ItemLink id="ae2:void_card" />.
- **Two Void Modes**:
  - **Overflow Void**: Destroys excess hot coolant only once the tank is full, keeping a buffer available for external recovery pipes.
  - **Complete Void**: Immediately voids all hot coolant entering the hatch for maximum throughput without backpressure.

---

## ECO Smart Cooling Module & Thermal Rules

Install ECO's <ItemLink id="neoecoae:large_integrated_working_station_smart_cooling_module" /> at `(1, 1, 1)` on Compact or `(1, 2, 2)` (or `(1, 1, 2)`) on Mega:

- Automatically takes over active temperature regulation and ME coolant pulling (disabling the Input Hatch's Network Pull Card so they never fight); **its refill ceiling is controlled by the Input Hatch's target stock (`B`)**, automatically returning excess coolant to ME when lowered.
- Hover over the controller's thermometer bar for the full ECO thermal breakdown card (processing heat, preheat, active/natural cooling, and overheat penalty). Use the left side buttons to toggle `°C / K / °F` and `AE / FE` priority.
- The bottom-right scrollable 3-row task queue lets you **right-click any blocked batch** to return its inputs cleanly to the ME network.
