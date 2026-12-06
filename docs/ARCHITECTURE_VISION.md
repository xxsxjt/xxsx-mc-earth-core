# 地球（硬核）系列 · 总设计理念与长期架构规划（Architecture Vision & RFC）

> **文档性质说明（致源码阅读者与协作者）**
> 本文记录「地球（硬核）系列」的**长期设计哲学、模块分工格局与底层架构规划（持续演进中）**。
> **实现进度透明声明**：截至 `earth_core v0.7.4` / 地球系列阶段 7 全生态跃迁发版（`earth_lore v0.2.3`、`earth_geography v0.4.2`、`earth_forging v0.2.0`、`earth_chemistry v0.1.0`、`earth_engineering v0.1.0`、`earth_sociology v0.1.0`、`earth_human v0.2.1` 暂停开发、`earth_life_sciences v0.2.3`、`earth_physical_sciences v0.2.3`、`earth_xuanxue v0.10.1`、`earth_magic v0.8.4`、`earth_theology v0.4.0`），**全系列 13/13 独立模组仓已全部建成并通过 JDK 25 构建、单测与 16×16 贴图门禁**；下文同时给出系统性的**阶段 8–10 中长期总路线图**，请以各仓库根目录 `README.md` 及 `neoforge-26.1.2/src/` 源码为准。
>
> - **目标平台**：Minecraft `26.1.2` / NeoForge `26.1.2.124` / JDK `25` / `AGPL-3.0-only`
> - **最后更新**：`2026-12-06T12:47:12.053Z`

---

## 一、设计哲学：什么是地球系列的「硬核」？

1. **硬核 = 机制纵深 + 因果自洽 + 高自由度工艺**
   - 并非把 Minecraft 改造成与原版环境格格不入的纯现实模拟器，也不是强迫玩家背公式、填繁琐表格。
   - 真正追求的是**有过程、有因果、每一步操作都真正影响结果**的玩法深度：类似硬核战术射击里可按顺序往不同弹匣装填不同子弹，或《锻刀大赛》里自由决定金属配比、锤击部位、火候温度、淬火时机与淬火介质。
2. **底层精细，交互直觉（低负担上手）**
   - 质量守恒、浓度扩散、相变、合金物性等复杂演算交由 `earth_core` 底层引擎静默完成。
   - 玩家只需使用直观工具测量或观察现象即可游玩（例如舀起或测读灵泉浓度后决定是否浸泡或稀释）；安装可选附属 `earth_lore` 后，精确读数与高阶工艺可自然转化为知识探索解锁体验。
3. **不做同质化内卷，主打底层系统深度与生态联动**
   - Minecraft 社区已有大量成熟优秀的单题材模组（机械动力、格雷科技、铁魔法、植物魔法、星辉魔法、神秘学、天境等），地球系列不追求与它们重复造轮子。
   - 差异化核心在于：**统一底层物理与物质法则 + 系列内跨学科深度化学反应 + 面向第三方大模组的深度联动**（例如神学与天境联动为女武神传播信仰并获得专属加成，玄学与神学联动引入神话人物信仰及信仰冲突与化解机制）。

---

## 二、架构总格局：极薄法则内核 + 独立可玩学科模组 + 生态联动层

```text
[ 生态联动层 ]  天境 / 机械动力 / 铁魔法 / 格雷科技等第三方模组桥接与数据包扩展
       │
[ 平行学科层 ]  地理学 | 冶金锻造 | 化学制药 | 生命/人类 | 玄学 | 魔法学 | 神学 | 学识（均独立可玩、自由选装）
       │
[ 极薄法则内核 ] earth_core（统一物质成分、流体扩散、异质能量开放框架/标准接口、反应与跨模组兼容协议）
```

- **单模组独立可玩、自由选装**：除轻量法则前置 `earth_core` 外，各学科模组之间互不强绑定。例如不喜欢知识门槛的玩家可不装 `earth_lore`；只想体验神学与天境联动的玩家只需安装 `earth_core + earth_theology + 天境`，不会被强塞修仙或复杂地质内容。
- **多模组自动涌现联动**：所有学科模组面向 `earth_core` 统一契约编程，组合安装时自然涌现跨学科交互（例如同时安装锻造与玄学时，可直接把灵石粉掺入熔融钢水，再用高浓度灵泉淬火）。
- **`earth_core` 长期瘦身边界**：长远目标是将 `earth_core` 保持为近乎“无冗余具体玩法”的纯净法则与兼容引擎；早期拆仓遗留在 `earth_core` 中的具体地质矿床方块等资产，将按版本路线逐步迁回 `earth_geography` 等对应学科模组。

---

## 三、分阶段底层支柱与当前实现状态

### 支柱 1｜统一物质与成分底座（现实物质与 MC 幻想物平权）—— `v0.6.0` 已落地
- **已落地（`com.xxsx.earth.core.matter`）**：
  - `SubstanceSpec` 与 `SubstanceRegistry` 统一描述现实元素/化合物与 MC 幻想物质（水、海盐、蔗糖、原油、铁/碳/锰/金/铜/锡/铬/锌、氧化矿渣、远古残骸、红石、萤石、天地灵气、灵红共振液等 18 种物质）；
  - `MatterMixture / MatterMixtureEngine` 提供质量守恒多组分混合、钢合金与远古残骸助熔物性推导及饱和溶解度封顶计算；
  - `ItemSubstanceRegistry` 建立原版与跨模组物品成分映射，明确区分单质黄金（无矿渣、低延展门槛）与氧化粗铁（含矿渣），并支持附属注册可溶固体、析出晶体与可锻坯料（`earth_xuanxue` 已注册原灵石、灵石核心、灵草与灵纹玄铁坯）。

### 支柱 2｜世界级液体混合、分层、溶解与反应引擎 —— `v0.6.0` 已落地
- **已落地（`com.xxsx.earth.core.fluid`）**：
  - 维度级稀疏 3D 浓度场（`WorldFluidMixtureData` + `FluidDiffusionSimulator`），普通海洋/河流零开销，隐式提供海洋/沙滩 `3.5%` 海盐基线；
  - 3D 六向 Fick 质量守恒扩散、密度浮沉、水流平流、每 Tick 128 格预算、平衡态休眠与决堤自动唤醒、开放海域 `<0.15%` 局部峰值自然消散；
  - **不互溶密度分层**：原油（`860 kg/m³`）在水下注入后质量守恒上浮至水面并水平摊开成油膜、绝不下沉，重质不互溶物自动沉底；
  - **世界固-液溶解与沸腾析晶**：向水中丢入红石/萤石/糖/原灵石/灵草等固体自动按饱和度溶解，位于篝火/火焰/岩浆块/熔岩上方的水格持续升温沸腾浓缩并在过饱和时自动析出晶体；
  - **跨模组流体接触反应（`FluidReactionRegistry`）**：内置红石 + 天地灵气放热生成「灵红共振液」（`earth_core:resonant_flux`）及海盐 + 萤石发光卤水反应；`earth_xuanxue` 寻灵罗盘已支持多溶质与受热/沸腾水温实时读数。

### 支柱 3｜《锻刀大赛》式高自由度冶金锻造范式 —— `earth_core v0.7.4` 纯 SPI + `earth_forging v0.2.0` 大师工坊已落地
- **核心纯 SPI（`earth_core v0.7.4` · `com.xxsx.earth.core.forging`）**：
  - 仅保留 `ForgingState` 数据组件、`ForgingCraftEngine` 纯物理引擎、被动降温、工作台成品属性继承、客户端悬浮精锻信息与实战伤害/未回火崩刃评估；**不再劫持原版铁砧、热源或水体右键**；
- **独立锻造与大师工坊学科（`earth_forging v0.2.0` · `xxsxjt/xxsx-mc-earth-forging`）**：
  - 完整 5 座工坊方块（`forge_hearth` 锻造炉、`quench_trough` 淬火槽、`bellows_block` 鼓风箱、`smithing_anvil_station` 锻造砧台、`grindstone_wheel` 砂轮磨石机）、8 件专业锻造器具（含 `crucible_pot`、`damascus_billet`、`flux_powder`、`masterwork_pommel`）、`ForgingAlloyCatalog` 6 大合金分级、10 枚 `FRG` 学识节点及工程/社会 SPI 联动。

### 支柱 4｜异质能量域开放框架、跨学科三新 SPI 与「按需情景联动」—— `earth_core v0.7.4` 已全 13 仓落地
- **本质异质、各管其账（严禁违和直转）**：机械能、热能、电能、化学能与灵气、魔力、信仰、代谢等本质上属于不同维度的独立体系，由各自学科模组掌控内部守恒、传导与法则边界；**绝不在 `earth_core` 内建「信仰直接转电」这类违和的万能汇率换算黑盒**；
- **已落地 SPI（`earth_core v0.7.4`）**：`EnergyDomain` / `EnergyRegistry` / `ContextualEnergyInteraction` / `EnergyTransferService` + 阶段 7 新增 `ChemistryProcessRegistry`（化学工艺）、`MechanicalKineticApi`（蒸汽机械动能）与 `CivicSettlementRegistry`（聚落行会与市政法令），已由全部 13 个系列模组零硬耦合接入。

### 支柱 5｜跨学科交互协议、MC 原生六大神系实体化与第三方生态软兼容 —— `earth_theology v0.4.0` 阶段 7 落地
- **已落地（`com.xxsx.earth.core.compat` & `earth_theology v0.4.0`）**：
  - `PantheonRelationRegistry` 支撑 **MC 原生六大神系圣约体系**（创世秩序 `creation_order`、界域异闻 `liminal_folklore`、裂隙异端 `glitch_heresy`、渊海潮汐 `abyssal_tide`、狱火熔炉 `infernal_crucible`、终末梦境 `end_dream`），v0.4.0 实装 3 座世界仪式方块（圣约方尖碑 `covenant_obelisk`、深渊潮汐圣盆 `abyssal_tide_brazier`、裂隙异端锚石 `heresy_rift_anchor`）、6 件可合成主动神迹圣物（`genesis_tablet` / `fog_lantern` / `rift_prism` / `abyssal_trident_crest` / `crucible_brand` / `end_poem_codex`）、23 枚全可达 `THE` 学识节点，并注册 `earth_theology:sanctuary_conclave` 社会学圣所议会；
  - 新建 `earth_chemistry v0.1.0`、`earth_engineering v0.1.0`、`earth_sociology v0.1.0` 与既有 10 仓汇合为完整的 **13 仓地球生态闭环**，全部通过 16×16 贴图、0 IPN 残留与全单测门禁。

---

## 四、阶段 8–10 中长期系统总路线图（Master Multi-Stage Roadmap）

> **规划原则声明**：本路线图严格遵循「**严禁把示例当成死板清单机械照做**」与「**分大波次、成体系推进、拒绝挤牙膏**」两大原则，将 13 个已建成模组推向真正高可玩、深度互通、可上架 CurseForge 1.0 的完整生态。

### 阶段 8｜深层世界生成、自然建筑群与多方块工程升级（Worldgen & Multiblocks Wave）
1. **地理学与核心彻底脱钩（`earth_geography v0.5.0` + `earth_core v0.8.0`）**：将早期遗留在 `earth_core` 的全部具体矿床方块迁移回 `earth_geography`，使 `earth_core` 达成 100% 纯法则瘦内核；为 `earth_geography` 补充海底热泉、盐沼盆地、火山玄武矿床与露天油砂地形特征，直接联动 `earth_chemistry` 盐田/蒸馏与 `earth_forging` 焦炭冶炼。
2. **六大神系原生维度圣地建筑群（`earth_theology v0.5.0`）**：全部迁入 MC 26.1.2 原生 `worldgen/structure_set`——主世界「创世白石殿」「迷雾废弃哨塔」、深海「沉没潮汐神龛」（内置深渊潮汐圣盆）、下界「玄武熔炉圣坛」、末地「双声浮空回廊」，配合 Lootr 兼容战利品表与专属圣物碎片掉落。
3. **化工与蒸汽多方块工坊结构（`earth_chemistry v0.2.0` + `earth_engineering v0.2.0`）**：落地多方块高炉/分馏塔/多级蒸汽涡轮与真实热效率曲线，实装方块实体持久化容器、流体管道对接与 Vanilla+ 256×256 精修侧耳 GUI（全标 `@IPNPlayerSideOnly`）。
4. **聚落演进与行会城邦实装（`earth_sociology v0.2.0`）**：把城镇宪章、行会委托板、市政国库与原版村民 AI/POI 绑定，让铁匠行会、化工协会、圣所议会、修真坊市在真实村庄中自动生成工坊建筑、动态商队与跨学科职业交易树。

### 阶段 9｜全学科深度交叉自动化、JEI/GUI 图谱统一与生态大模组实战联动（Cross-Discipline Synergy & Automation Wave）
1. **四大跨学科超级工艺链全线闭环**：
   - **科学工业链**：`地理勘探 → 化学湿法提纯/酸洗/催化剂 → 锻造大马士革/特种合金 → 工程蒸汽冲压与精密齿轮 → 物理电子晶圆与电网`；
   - **超凡淬火与附魔链**：`化学高纯溶剂 + 玄学灵泉/魔法液态以太/神学圣水 → 锻造学跨体系淬火槽 → 产出自带灵气减耗/奥术汲取/神圣破邪特性的定制神兵`；
   - **生命医药与社会学链**：`生命科学疫苗/制药 + 化学提纯试剂 → 社会学市政医疗法令与聚落抗疫繁荣增益`；
   - **超凡三极冲突与大公调和**：`玄学宗门 × 魔法塔 × 神学六大神系` 在同一区域共存时触发真实的灵场/魔网/圣域干涉与联合调和仪式。
2. **全 13 模组 JEI 配方类别与 Vanilla+ 统一界面升级**：为化工、工程、锻造、社会学补齐自定义 JEI RecipeCategory、红石自动化漏斗/管道端口与双语百科手册，统一 `earth_lore` 全学科 150+ 节点图谱与跨学科研究奖励。
3. **第三方主流大模组实战运行时桥接**：深化机械动力（应力/转速双向互通）、AE2/精致存储（跨学科流体与合金组件存储）、天境/天境 II（女武神神系事件与天界矿脉）、神秘学/铁魔法/植物魔法（魔网与灵流实机互通）、Tetra/匠魂（`ForgingState` 武器属性无缝映射）。

### 阶段 10｜终局跨学科 Boss 战役、百模整合包压力验收与 CurseForge 1.0 正式发版（Endgame Campaigns & 1.0 Release Wave）
1. **三界终局 Boss 与跨学科试炼矩阵**：在镇岳星君（玄学）与深渊溺尸王（神学）基础上，扩展「熔渊炉心守望者（下界神学×锻造）」「裂隙异常体（末地异端×物理/魔法）」「远古奥术构造体（魔法×工程）」，每个 Boss 均具备独立高精多部件模型、双阶段视觉分层、半透明羽化 VFX 与跨学科破防机制。
2. **全 13 模组 + 百模整合包联合实机压测与录屏验收**：在无头 MC 26.1.2 客户端执行全 13 模组联合启动、世界生成、结构定位、Boss 实战、GUI 渲染与性能剖析（确保 0 日志错误、0 紫黑贴图、0 内存泄漏、TPS 稳定 20）。
3. **CurseForge / Modrinth 1.0 正式版发布**：依据双工作区沉淀的 CurseForge 宣发基线套件，产出 13 仓统一视觉封面、双语 Wiki、一键整合包预设与正式版语义化版本号（`v1.0.0`）发布。
