# 地球：核心 (The Earth Core · `earth_core`)

地球（硬核）系列的统一**极薄法则内核与共享前置基座**（Minecraft `26.1.2` / NeoForge `26.1.2.124` / JDK `25` / `AGPL-3.0-only`）。

- **设计理念与长期架构规划（RFC）**：详见 [`docs/ARCHITECTURE_VISION.md`](./docs/ARCHITECTURE_VISION.md)
  > 注：`docs/ARCHITECTURE_VISION.md` 记录的是持续演进中的长期愿景与底层架构草案，**不代表其中所有机制均已在当前版本实现**；本 README 仅列示当前源码已实际落地的能力。

---

## 当前版本已实现能力（`v0.4.1`）

- **统一标识与产物**：`modId = earth_core`、Java 包名 `com.xxsx.earth.core`、工程目录 `neoforge-26.1.2/`、1.0 成品前固定测试文件名 `earth-core-neoforge-26.1.2-beta.jar`。
- **共享 API 契约（`com.xxsx.earth.core.api.v1`）**：
  - `EarthCoreApi` 统一入口：`GeologyQueryApi`、`ThermalUnitsApi`、`MaterialPropertyApi`、`RealitySupportApi`、`AddonCompatApi`；
  - `FluidMixtureApi`（早期雏形）：当前仅提供容器级 `SolutionComposition` 混合与简易离散步进工具；**世界级区块稀疏 3D 流体浓度场与逐格扩散引擎尚在规划重构中**（见 [架构愿景](./docs/ARCHITECTURE_VISION.md)）；
  - `ForgingPresetApi`（降级预设雏形）：当前提供未安装锻造附属时的默认材料预设与 `MaterialComposition` 解析；**完整多组分物资混合与高自由度锻造工艺尚在规划中**。
- **共享数据组件（`com.xxsx.earth.core.component`）**：`Grade`、`MaterialBatch`、`MaterialComposition`、`SolutionComposition`。
- **兼容性与既有资产**：
  - 保留 32 类基础真实矿床与围岩蚀变晕方块（含有限储量 `DepositBlockEntity`，长期规划逐步抽离回 `earth_geography`）；
  - 原属野外地质勘探的地质锤、矿床探测仪与野外手册已于 `v0.4.0` 起迁入 `earth_geography`；
  - 提供 8 项 `earth_lore` 可选学科根学识节点（不安装 `earth_lore` 时零依赖、可独立运行）。

---

## 本地构建（JDK 25 / Gradle 9.2.1）

```bash
cd neoforge-26.1.2
./gradlew test build
```

---

_文档最后更新：`2026-11-29T08:35:58.646Z`_
