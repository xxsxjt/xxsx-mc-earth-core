# 地球：核心 (The Earth Core · `earth_core`)

地球（硬核）系列的统一**极薄法则内核与共享前置基座**（Minecraft `26.1.2` / NeoForge `26.1.2.124` / JDK `25` / `AGPL-3.0-only`）。

- **设计理念与长期架构规划（RFC）**：详见 [`docs/ARCHITECTURE_VISION.md`](./docs/ARCHITECTURE_VISION.md)
  > 注：`docs/ARCHITECTURE_VISION.md` 记录的是持续演进中的长期愿景与分阶段路线；本 README 严格仅列示当前 `v0.5.0` 源码已实际落地并通过单元测试的能力。

---

## 当前版本已实现能力（`v0.5.0` · 阶段 1 落地）

- **统一标识与产物**：`modId = earth_core`、Java 包名 `com.xxsx.earth.core`、工程目录 `neoforge-26.1.2/`、1.0 成品前固定测试文件名 `earth-core-neoforge-26.1.2-beta.jar`。
- **世界级 3D 稀疏液体混合与扩散引擎（`com.xxsx.earth.core.fluid` + `FluidMixtureApi`）**：
  - 维度持久化稀疏浓度场（`WorldFluidMixtureData` / `FluidCellMixture`，整数 `ppm` 精度 `0..1,000,000`），普通海洋与河流零额外开销；
  - 3D 六向 Fick 质量守恒扩散（`FluidDiffusionSimulator`）：支持密度浮沉偏向、水流平流偏向、每 Tick 算力预算上限（`128` 格）、平衡态自动休眠、邻格方块变化自动唤醒及开放海域低于 `0.15%` 局部峰值自然消散；
  - 隐式环境基线（默认按海洋/深海/沙滩群系自动提供 `3.5%` 海盐底色），支持多溶质共存、质量守恒水瓶/水桶取样（`extractWorldSolutes`）、`SoluteImmersionHook` 浸泡效果回调、水面溶质微光粒子与原版水瓶/水桶客户端悬浮成分显示。
- **统一物质注册表与多组分混合底座（`com.xxsx.earth.core.matter`）**：
  - `SubstanceRegistry` 预注册水、海盐、原油、铁/碳/锰/金/铜/锡、远古残骸、红石、萤石、灵气等 15 种现实与 MC 幻想物质（统一相态、密度、熔点、扩散、溶解度与导灵/导魔属性）；
  - `MatterMixture` 与 `MatterMixtureEngine` 提供质量守恒混合、钢合金（Fe+C/Mn）与下界合金（远古残骸+金）物性推导以及饱和溶解度计算。
- **共享 API 契约与数据组件**：
  - `EarthCoreApi` 统一入口：`fluids()`、`substances()`、`matter()`、`forgingPresets()`、`geology()`、`thermal()`、`materials()`、`realitySupport()`、`compat()`；
  - 共享组件：`Grade`、`MaterialBatch`、`MaterialComposition`、`SolutionComposition`。
- **兼容性与待演进边界（诚实标注）**：
  - 已完成：阶段 1 的世界 3D 互溶扩散与统一物质演算核心（9 项 JUnit 5 物理与物性单测全绿）；
  - 尚在阶段 2 规划中：世界内固-液直接溶解与结晶、不互溶油水分层、坩埚/砧上高自由度锻造玩法、统一能量转换网络；
  - 既有 32 类有限储量矿床方块仍暂留 `earth_core`，将在后续版本逐步迁回 `earth_geography`；提供 8 项 `earth_lore` 可选学科根学识节点（不安装 `earth_lore` 时零依赖独立运行）。

---

## 本地构建（JDK 25 / Gradle 9.2.1）

```bash
cd neoforge-26.1.2
./gradlew test build
```

---

_文档最后更新：`2026-11-29T10:45:59.403Z`_
