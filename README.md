# 地球：核心 (The Earth Core · `earth_core`)

地球（硬核）系列的统一**极薄法则内核与共享前置基座**（Minecraft `26.1.2` / NeoForge `26.1.2.124` / JDK `25` / `AGPL-3.0-only`）。

- **设计理念与长期架构规划（RFC）**：详见 [`docs/ARCHITECTURE_VISION.md`](./docs/ARCHITECTURE_VISION.md)
  > 注：`docs/ARCHITECTURE_VISION.md` 记录的是持续演进中的长期愿景与阶段 8–10 路线图；本 README 严格仅列示当前 `v0.7.4` 源码已实际落地并通过单元测试的能力。

---

## 当前版本已实现能力（`v0.7.4` · 阶段 1–7 跨学科全生态 SPI 落地）

- **统一标识与产物**：`modId = earth_core`、Java 包名 `com.xxsx.earth.core`、工程目录 `neoforge-26.1.2/`、1.0 成品前固定测试文件名 `earth-core-neoforge-26.1.2-beta.jar`。
- **阶段 7 新增跨学科 SPI（`v0.7.4`，全面支撑化学/工程/社会/锻造/神学 13 仓联动）**：
  - `ChemistryProcessRegistry`（`com.xxsx.earth.core.chemistry`）：跨模组化学反应工艺注册表（已接入 `earth_chemistry v0.1.0`）；
  - `MechanicalKineticApi`（`com.xxsx.earth.core.engineering`）：蒸汽机械转速/应力动力接口（已接入 `earth_engineering v0.1.0` 与 `earth_forging v0.2.0`）；
  - `CivicSettlementRegistry`（`com.xxsx.earth.core.sociology`）：聚落行会与市政法令注册表（已接入 `earth_sociology v0.1.0`、`earth_forging v0.2.0` 与 `earth_theology v0.4.0` 圣所议会）。
- **异质能量域开放框架与标准联动接口 SPI（`com.xxsx.earth.core.energy`，`v0.7.0` 起）**：
  - 核心严格坚持**各能量体系本质异质、各管其账**，提供中立标准契约（`EnergyDomain`、`EnergyTypeSpec`、`EnergyRegistry`、`EnergyStorage` / `SimpleEnergyStorage`、`EnergyInteractionContext`、`ContextualEnergyInteraction`、`EnergyInteractionRegistry`、`EnergyTransferService`），绝不内建「信仰直接转电」等违和万能汇率换算黑盒；
  - 配套 `VanillaAnomalyRegistry`（原版红石/篝火/下界岩常燃利用规范，已接入 `earth_physical_sciences v0.2.3`）。
- **跨模组神系与第三方生态软兼容协议（`com.xxsx.earth.core.compat`，`v0.7.1`–`v0.7.4`）**：
  - `ThirdPartyCompatRegistry`：零硬依赖集中管理下游模组注册的第三方生态软兼容档案（天境/天境 II、AE2、精致存储、机械动力、格雷科技、铁魔法、植物魔法、神秘学、Tetra、匠魂、Waystones、JEI），支持 `activeProfiles(Predicate<String>)` 谓词探测接口；
  - `PantheonRelationRegistry`：支持神学、玄学与第三方神系声明和谐/共融/紧张/冲突关系及化解仪式标签（已接入 `earth_theology v0.4.0` 六大神系实体仪式与圣物体系）。
- **世界级 3D 稀疏液体扩散、油水分层、固-液溶解与反应引擎（`com.xxsx.earth.core.fluid` + `FluidMixtureApi`）**：
  - 维度持久化稀疏浓度场（`WorldFluidMixtureData` / `FluidCellMixture`，整数 `ppm` 精度 `0..1,000,000`），普通海洋与河流零额外开销，海洋/沙滩自动提供 `3.5%` 隐式海盐基线；
  - 3D 六向 Fick 质量守恒扩散（`FluidDiffusionSimulator`）：支持密度浮沉、水流平流、不互溶油水密度分层（原油自动上浮并仅作水面油膜水平铺展）、每 Tick 128 格预算、平衡态休眠、决堤唤醒及开放海域 `<0.15%` 局部峰值自然消散；
  - 世界固-液溶解与沸腾析晶（`WorldFluidMixtureHooks` + `WorldFluidMixtureData`）：水中投掷可溶物品按饱和度溶解，热源上方水体升温沸腾浓缩并自动析出晶体，并向魔法/神学/生命/化学/人类提供玩家浸泡与水体化验钩子；
  - 跨模组流体接触反应（`FluidReactionRegistry`）：内置红石 + 天地灵气放热生成「灵红共振液」（`earth_core:resonant_flux`）、海盐 + 萤石发光卤水、液态以太 + 天地灵气共振与圣水 + 红石净化反应。
- **统一物质注册表与物品成分映射（`com.xxsx.earth.core.matter`）**：
  - `SubstanceRegistry` 预注册 18 种现实与 MC 幻想物质，`MatterMixtureEngine` 负责质量守恒混合、合金物性推导与饱和溶解度计算；
  - `ItemSubstanceRegistry` 映射原版及跨模组物品成分（显式区分单质金与含矿渣氧化粗铁），支持水溶、析晶与可锻坯料扩展。
- **极薄冶金锻造物理 SPI（`com.xxsx.earth.core.forging`）**：
  - `earth_core` 仅保留 `ForgingState` 数据组件、`ForgingCraftEngine` 纯物理引擎、背包被动降温、工作台成品属性继承、客户端悬浮精锻信息与实战伤害/未回火崩刃评估，**不再接管原版铁砧、热源或水体右键**；
  - 全部主动锻造工坊玩法已正式迁入独立学科模组 [`xxsx-mc-earth-forging`](https://github.com/xxsxjt/xxsx-mc-earth-forging)（`earth_forging v0.2.0`）。
- **共享 API 契约与数据组件**：
  - `EarthCoreApi` 统一入口：`energies()`、`energyInteractions()`、`energyTransfer()`、`vanillaAnomalies()`、`thirdPartyCompat()`、`pantheons()`、`chemistry()`、`kinetics()`、`sociology()`、`fluids()`、`substances()`、`matter()`、`itemSubstances()`、`reactions()`、`forgingCraft()`、`forging()`、`geology()`、`thermal()`、`materials()`、`support()`、`compat()`；
  - 共享组件：`Grade`、`MaterialBatch`、`MaterialComposition`、`SolutionComposition`、`ForgingState`。
- **兼容性与待演进边界（诚实标注）**：
  - 已完成：阶段 1–7 全部底座与全系列 **13/13 独立模组仓**发版（`earth_chemistry / earth_engineering / earth_sociology v0.1.0` 新建、`earth_forging v0.2.0`、`earth_theology v0.4.0`）；
  - 后续演进（阶段 8–10）：将早期遗留矿床方块迁回 `earth_geography`、深化原生多方块与世界建筑群、全学科 JEI/Vanilla+ GUI 统一与 CurseForge 1.0 发布；提供 8 项 `earth_lore` 可选学科根学识节点（不安装 `earth_lore` 时零依赖独立运行）。

---

## 本地构建（JDK 25 / Gradle 9.2.1）

```bash
cd neoforge-26.1.2
./gradlew test build
```

---

_文档最后更新：`2026-12-06T12:47:12.053Z`_
