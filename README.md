# 地球：核心 (The Earth Core · `earth_core`)

地球（硬核）系列的统一**极薄法则内核与共享前置基座**（Minecraft `26.1.2` / NeoForge `26.1.2.124` / JDK `25` / `AGPL-3.0-only`）。

- **设计理念与长期架构规划（RFC）**：详见 [`docs/ARCHITECTURE_VISION.md`](./docs/ARCHITECTURE_VISION.md)
  > 注：`docs/ARCHITECTURE_VISION.md` 记录的是持续演进中的长期愿景与分阶段路线；本 README 严格仅列示当前 `v0.7.2` 源码已实际落地并通过单元测试的能力。

---

## 当前版本已实现能力（`v0.7.2` · 阶段 1–5 物质/流体/跨体系淬火/异质能量与生态协议落地）

- **统一标识与产物**：`modId = earth_core`、Java 包名 `com.xxsx.earth.core`、工程目录 `neoforge-26.1.2/`、1.0 成品前固定测试文件名 `earth-core-neoforge-26.1.2-beta.jar`。
- **异质能量域开放框架与标准联动接口 SPI（`com.xxsx.earth.core.energy`，`v0.7.0` 起）**：
  - 核心严格坚持**各能量体系本质异质、各管其账**，提供中立标准契约（`EnergyDomain`、`EnergyTypeSpec`、`EnergyRegistry`、`EnergyStorage` / `SimpleEnergyStorage`、`EnergyInteractionContext`、`ContextualEnergyInteraction`、`EnergyInteractionRegistry`、`EnergyTransferService`），绝不内建「信仰直接转电」等违和万能汇率换算黑盒；
  - 配套 `VanillaAnomalyRegistry`（原版红石/篝火/下界岩常燃利用规范，已接入 `earth_physical_sciences v0.2.3`）。
- **跨模组神系与第三方生态软兼容协议（`com.xxsx.earth.core.compat`，`v0.7.1`–`v0.7.2`）**：
  - `ThirdPartyCompatRegistry`：零硬依赖集中管理下游模组注册的第三方生态软兼容档案（天境/天境 II、AE2、精致存储、机械动力、格雷科技、铁魔法、植物魔法、神秘学、Waystones、JEI），`v0.7.2` 新增 `activeProfiles(Predicate<String>)` 谓词探测接口；
  - `PantheonRelationRegistry`：支持神学、玄学与第三方神系声明和谐/共融/紧张/冲突关系及化解仪式标签（已接入 `earth_theology v0.2.3` 圣坛普世调和礼仪）。
- **世界级 3D 稀疏液体扩散、油水分层、固-液溶解与反应引擎（`com.xxsx.earth.core.fluid` + `FluidMixtureApi`）**：
  - 维度持久化稀疏浓度场（`WorldFluidMixtureData` / `FluidCellMixture`，整数 `ppm` 精度 `0..1,000,000`），普通海洋与河流零额外开销，海洋/沙滩自动提供 `3.5%` 隐式海盐基线；
  - 3D 六向 Fick 质量守恒扩散（`FluidDiffusionSimulator`）：支持密度浮沉、水流平流、不互溶油水密度分层（原油自动上浮并仅作水面油膜水平铺展）、每 Tick 128 格预算、平衡态休眠、决堤唤醒及开放海域 `<0.15%` 局部峰值自然消散；
  - 世界固-液溶解与沸腾析晶（`WorldFluidMixtureHooks` + `WorldFluidMixtureData`）：水中投掷可溶物品按饱和度溶解，热源上方水体升温沸腾浓缩并自动析出晶体，并向魔法/神学/生命/人类提供玩家浸泡钩子（`SoluteImmersionHook`）；
  - 跨模组流体接触反应（`FluidReactionRegistry`）：内置红石 + 天地灵气放热生成「灵红共振液」（`earth_core:resonant_flux`）、海盐 + 萤石发光卤水、液态以太 + 天地灵气共振与圣水 + 红石净化反应。
- **统一物质注册表与物品成分映射（`com.xxsx.earth.core.matter`）**：
  - `SubstanceRegistry` 预注册 18 种现实与 MC 幻想物质，`MatterMixtureEngine` 负责质量守恒混合、合金物性推导与饱和溶解度计算；
  - `ItemSubstanceRegistry` 映射原版及跨模组物品成分（显式区分单质金与含矿渣氧化粗铁），支持水溶、析晶与可锻坯料扩展。
- **《锻刀大赛》式高自由度冶金锻造与跨体系淬火引擎（`com.xxsx.earth.core.forging`，`v0.7.2` 增强）**：
  - `ForgingState` 数据组件、`ForgingCraftEngine` 纯物理引擎与 `WorldForgingHooks` 实机交互：支持热源加热/降温、铁砧副手叠锻掺料、刀脊/刃口/锋尖分部位锤打、实时世界水体（**灵泉/液态以太/圣水/谐振灵流**/盐水/原油/清水/熔岩）淬火、篝火低温回火消脆、工作台成品继承、客户端悬浮精锻信息与实战伤害/未回火崩刃判定；
  - `ForgingPresetApi.resolveProfile()` 优先读取 `FORGING_STATE`，无缝赋能所有下游模组武器与超凡法器（`earth_magic v0.8.4` 已联动液态以太/谐振灵流淬火兵器奥术导通协同）。
- **共享 API 契约与数据组件**：
  - `EarthCoreApi` 统一入口：`energies()`、`energyInteractions()`、`energyTransfer()`、`vanillaAnomalies()`、`thirdPartyCompat()`、`pantheons()`、`fluids()`、`substances()`、`matter()`、`itemSubstances()`、`reactions()`、`forgingCraft()`、`forging()`、`geology()`、`thermal()`、`materials()`、`support()`、`compat()`；
  - 共享组件：`Grade`、`MaterialBatch`、`MaterialComposition`、`SolutionComposition`、`ForgingState`。
- **兼容性与待演进边界（诚实标注）**：
  - 已完成：阶段 1（世界 3D 液体扩散 + 统一物质底座）、阶段 2（不互溶油水分层 + 固-液溶解与沸腾析晶 + 流体接触反应 + 高自由度冶金锻造）、阶段 3（**异质能量域开放框架与标准联动接口 SPI**）、阶段 4（**神系冲突/和解契约、第三方生态软兼容目录、全 9 仓 IPN/16px 审计清零与跨模组世界流体浸泡落地**）、阶段 5（**跨体系世界淬火、兼容谓词探测与下游天境 II/神秘学零耦合运行时联动**）；
  - 后续演进：继续推进社会学/工程学/化学独立拆分，并逐步将早期遗留矿床方块迁回 `earth_geography`；提供 8 项 `earth_lore` 可选学科根学识节点（不安装 `earth_lore` 时零依赖独立运行）。

---

## 本地构建（JDK 25 / Gradle 9.2.1）

```bash
cd neoforge-26.1.2
./gradlew test build
```

---

_文档最后更新：`2026-12-04T15:05:10.272Z`_
