[English](README.md) | [简体中文](README.zh-CN.md)

# The Earth Core (`earth_core`)

The unified **thin law kernel and shared foundation** for the Earth (Hardcore) series (Minecraft `26.1.2` / NeoForge `26.1.2.124` / JDK `25` / `AGPL-3.0-only`).

- **Design Vision & Long-Term RFC**: See [`docs/ARCHITECTURE_VISION.md`](./docs/ARCHITECTURE_VISION.md). This README strictly lists capabilities currently implemented and unit-tested in `v0.7.3`.

## Implemented Capabilities (`v0.7.3`)

- **Identity & Artifact**: `modId = earth_core`, package `com.xxsx.earth.core`, project directory `neoforge-26.1.2/`, pre-1.0 test artifact `earth-core-neoforge-26.1.2-beta.jar`.
- **Heterogeneous Energy Domain SPI (`com.xxsx.earth.core.energy`, `v0.7.0+`)**: Enforces strict domain heterogeneity (no arbitrary universal conversion black boxes) via neutral contracts (`EnergyDomain`, `EnergyTypeSpec`, `EnergyRegistry`, `EnergyStorage`, `EnergyInteractionRegistry`, `EnergyTransferService`) plus `VanillaAnomalyRegistry`.
- **Cross-Mod Pantheon & Third-Party Soft Compat (`com.xxsx.earth.core.compat`, `v0.7.1–v0.7.3`)**:
  - `ThirdPartyCompatRegistry`: Zero-hard-dependency registry for optional ecosystem profiles (Aether/Aether II, AE2, Refined Storage, Create, GregTech, Iron's Spells, Botania, Occultism, Tetra, Tinkers' Construct, Waystones, JEI).
  - `PantheonRelationRegistry`: Harmonious/tense/conflicting pantheon relations and reconciliation rituals (integrated with `earth_theology v0.3.0`).
- **World-Scale 3D Sparse Fluid Diffusion, Oil Stratification & Dissolution Engine (`com.xxsx.earth.core.fluid`)**:
  - Dimension-persistent sparse concentration field (`WorldFluidMixtureData`, integer `ppm` `0..1,000,000`) with implicit `3.5%` sea-salt baseline in oceans/beaches.
  - 3D 6-way mass-conserving Fick diffusion (`FluidDiffusionSimulator`) with buoyancy, advection, immiscible oil-water surface stratification, 128-cell/tick budget, equilibrium sleep, and natural open-ocean dissipation.
  - Solid-liquid dissolution, boiling crystallization (`WorldFluidMixtureHooks`), player immersion hooks (`SoluteImmersionHook`), and cross-mod fluid reactions (`FluidReactionRegistry`).
- **Unified Matter & Item Composition Registry (`com.xxsx.earth.core.matter`)**: 18 pre-registered real-world and MC fantasy substances (`SubstanceRegistry`), mass-conserving alloy/mixture calculation (`MatterMixtureEngine`), and `ItemSubstanceRegistry`.
- **Thin Metallurgy Forging SPI (`com.xxsx.earth.core.forging`, `v0.7.3`)**: Retains `ForgingState`, `ForgingCraftEngine`, passive cooling, crafting inheritance, tooltip display, and combat edge-chip evaluation; active workshop gameplay lives in [`xxsx-mc-earth-forging`](https://github.com/xxsxjt/xxsx-mc-earth-forging).
- **Shared API Entry (`EarthCoreApi`)**: Exposes `energies()`, `energyInteractions()`, `energyTransfer()`, `vanillaAnomalies()`, `thirdPartyCompat()`, `pantheons()`, `fluids()`, `substances()`, `matter()`, `itemSubstances()`, `reactions()`, `forgingCraft()`, `forging()`, `geology()`, `thermal()`, `materials()`, `support()`, and `compat()`.

## Local Build (JDK 25 / Gradle 9.2.1)

```bash
cd neoforge-26.1.2
./gradlew test build
```

## Governance & Compliance

- [NOTICE.md](./NOTICE.md) — Original authorship, public API/format references & non-affiliation notice
- [CONTRIBUTING.md](./CONTRIBUTING.md) — Contribution & bilingual documentation guidelines
- [SECURITY.md](./SECURITY.md) — Security policy & issue reporting
- [CHANGELOG.md](./CHANGELOG.md) — Version history
- [LICENSE](./LICENSE) — GNU AGPLv3
