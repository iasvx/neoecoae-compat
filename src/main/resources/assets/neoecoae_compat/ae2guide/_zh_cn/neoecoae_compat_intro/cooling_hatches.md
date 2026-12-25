---
navigation:
  title: 冷却液输入输出仓与温控
  icon: neoecoae_compat:mega_workstation_input_hatch
  position: 40
  parent: neoecoae_compat_intro/index.md
item_ids:
  - neoecoae_compat:compact_workstation_input_hatch
  - neoecoae_compat:compact_workstation_output_hatch
  - neoecoae_compat:mega_workstation_input_hatch
  - neoecoae_compat:mega_workstation_output_hatch
---

# 冷却液输入输出仓与温控

小型与巨型集成工作站完整同步了 ECO 的热力学与冷却液模式，同时对输入仓与输出仓加入了开箱即用的自动化升级支持。

<ItemGrid>
  <ItemIcon id="neoecoae_compat:compact_workstation_input_hatch" />
  <ItemIcon id="neoecoae_compat:compact_workstation_output_hatch" />
  <ItemIcon id="neoecoae_compat:mega_workstation_input_hatch" />
  <ItemIcon id="neoecoae_compat:mega_workstation_output_hatch" />
</ItemGrid>

---

## 冷却液输入仓

- **网络拉取卡槽**：支持插入 ECO 原版 <ItemLink id="neoecoae:network_pull_card" />，工作站联网后自动从 ME 网络补充冷却液。
- **JEI / EMI 流体拖拽标记**：可直接将 JEI / EMI 中的冷却液拖入右下角虚拟流体槽指定拉取目标；留空时自动按工作站需求拉取。
- **维持库存量调节（统一单位 `B`）**：支持直接输入数字，或点击 `-` / `+` 按钮微调维持桶数：
  - 普通点击：**±1 B**
  - 按住 `Shift` 点击：**±64 B**
  - 按住 `Ctrl` 点击：**±512 B**
- 当储罐内流体与标记不一致或超出目标维持量时，会自动将多余冷却液退回 ME 网络。

---

## 冷却液输出仓

- **溢出销毁卡槽**：支持插入 AE2 原版 <ItemLink id="ae2:void_card" />。
- **双销毁模式一键切换**：
  - **溢出销毁**：储罐满载后自动销毁多余热冷却液，防止副产物堵塞导致工作站停机，同时保留罐内余量供外部管道抽取回收。
  - **完全销毁**：立即销毁进入输出仓的全部热冷却液，适合不需要回收热液的高速产线。

---

## ECO 智能温控模块与热力学规则

小型工作站的 `(1, 1, 1)` 与巨型工作站的 `(1, 2, 2)`（或未装第二总线时的 `(1, 1, 2)`）均可直接安装 ECO 原版 <ItemLink id="neoecoae:large_integrated_working_station_smart_cooling_module" />：

- 安装后自动接管主动冷却、温度闭环控制与 ME 冷却液拉取（输入仓的「网络拉取卡」会自动休眠以避免冲突）；**冷却控制器的拉取库存上限由冷却液输入仓设定的维持量（`B`）统一控制**，超出上限的多余冷却液会自动退回 ME 网络。
- 控制器界面右侧提供温度计悬浮卡片，完整同步 ECO 的产热、预热、冷却、自然散热与过热惩罚数据；左侧侧边栏按钮可随时切换 `°C / K / °F` 单位及 `AE / FE` 供能优先级。
- 右下角 3 行可滚轮滚动的任务队列支持**右键阻塞批次**直接退回原料到 ME 网络。
