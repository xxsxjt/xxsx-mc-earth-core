package com.xxsx.earth.core.matter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Unified mass-conserving matter mixing & physical property derivation engine.
 * Computes exact component mass conservation, thermal equilibration, alloy/composite property
 * derivation, and solid-liquid dissolution limits from {@link SubstanceRegistry}.
 */
public final class MatterMixtureEngine {

    public record DerivedProperties(
            double densityKgM3,
            double effectiveMeltingPointK,
            double mohsHardness,
            double thermalConductivityWmK,
            double electricalConductivity,
            double qiAffinity,
            double purityFraction
    ) {}

    public record DissolutionResult(
            int dissolvedMicroUnits,
            long remainingSolidMg,
            boolean saturated
    ) {}

    private final SubstanceRegistry registry;

    public MatterMixtureEngine(SubstanceRegistry registry) {
        this.registry = registry;
    }

    /**
     * Exact mass-conserving blend of two matter batches with mass-weighted temperature equilibration.
     */
    public MatterMixture blend(MatterMixture a, MatterMixture b, SubstancePhase outputPhase) {
        if (a == null || a.totalMassMg() <= 0L) {
            return b == null ? new MatterMixture(outputPhase, Map.of(), 293) : new MatterMixture(outputPhase, b.componentMg(), b.temperatureK());
        }
        if (b == null || b.totalMassMg() <= 0L) {
            return new MatterMixture(outputPhase, a.componentMg(), a.temperatureK());
        }
        Map<String, Long> merged = new LinkedHashMap<>(a.componentMg());
        for (Map.Entry<String, Long> e : b.componentMg().entrySet()) {
            merged.merge(e.getKey(), e.getValue(), Long::sum);
        }
        long massA = a.totalMassMg();
        long massB = b.totalMassMg();
        long total = massA + massB;
        int eqTemp = (int) Math.round(
                (a.temperatureK() * (double) massA + b.temperatureK() * (double) massB) / (double) total
        );
        return new MatterMixture(outputPhase == null ? a.phase() : outputPhase, merged, eqTemp);
    }

    /**
     * Derives macroscopic properties from a multi-component mixture using mass-weighted physics
     * plus realistic alloying synergies (e.g. Fe+C steel hardening, Fe+Mn toughness, Ancient Debris + Au fluxing).
     */
    public DerivedProperties deriveProperties(MatterMixture mixture) {
        if (mixture == null || mixture.totalMassMg() <= 0L) {
            return new DerivedProperties(1000.0D, 273.15D, 1.0D, 1.0D, 0.1D, 0.5D, 1.0D);
        }
        long total = mixture.totalMassMg();
        double density = 0.0D;
        double melting = 0.0D;
        double hardness = 0.0D;
        double thermal = 0.0D;
        double electrical = 0.0D;
        double qi = 0.0D;
        double maxFraction = 0.0D;

        for (Map.Entry<String, Long> e : mixture.componentMg().entrySet()) {
            double frac = e.getValue() / (double) total;
            if (frac > maxFraction) {
                maxFraction = frac;
            }
            SubstanceSpec spec = registry.getOrDefaultAqueous(e.getKey());
            density += spec.densityKgM3() * frac;
            melting += spec.meltingPointK() * frac;
            hardness += spec.mohsHardness() * frac;
            thermal += spec.thermalConductivityWmK() * frac;
            electrical += spec.electricalConductivity() * frac;
            qi += spec.qiAffinity() * frac;
        }

        // Carbon-steel hardening synergy (0.2% - 2.0% carbon in iron boosts Mohs hardness)
        double fe = mixture.fractionOf("earth_core:iron");
        double c = mixture.fractionOf("earth_core:carbon");
        if (fe >= 0.70D && c >= 0.002D && c <= 0.025D) {
            double steelBoost = Math.sin(Math.min(1.0D, c / 0.015D) * Math.PI * 0.5D) * 2.2D;
            hardness += steelBoost;
            melting -= c * 6500.0D;
        }

        // Manganese + Iron alloy toughening
        double mn = mixture.fractionOf("earth_core:manganese");
        if (fe >= 0.65D && mn >= 0.005D && mn <= 0.15D) {
            hardness += Math.min(1.2D, mn * 10.0D);
        }

        // Netherite matrix synergy: Gold fluxes Ancient Debris melting point & boosts qi/magic affinity
        double debris = mixture.fractionOf("minecraft:ancient_debris");
        double au = mixture.fractionOf("earth_core:gold");
        if (debris >= 0.25D && au >= 0.25D) {
            melting *= 0.86D;
            qi += 0.35D;
        }

        return new DerivedProperties(
                density,
                Math.max(100.0D, melting),
                Math.max(0.0D, hardness),
                Math.max(0.0D, thermal),
                Math.max(0.0D, electrical),
                Math.max(0.0D, qi),
                maxFraction
        );
    }

    /**
     * Whole-item mass-conserving dissolution check: only consumes the solid item if the fluid cell
     * has sufficient saturation headroom for the entire item, preventing silent partial mass loss.
     */
    public DissolutionResult computeWholeItemDissolution(
            String substanceId, long solidMassMg, int currentCellPpm, int cellVolumeMb) {
        DissolutionResult result = computeDissolution(substanceId, solidMassMg, currentCellPpm, cellVolumeMb);
        if (result.remainingSolidMg() > 0L) {
            return new DissolutionResult(0, solidMassMg, result.saturated());
        }
        return result;
    }

    /**
     * Computes how much of a solid solute dissolves into a water cell before hitting its
     * solubility limit (1,000,000 micro-units = 1000 permille = full saturation per 1000 mB).
     */
    public DissolutionResult computeDissolution(String substanceId, long solidMassMg, int currentCellPpm, int cellVolumeMb) {
        if (solidMassMg <= 0L || cellVolumeMb <= 0) {
            return new DissolutionResult(0, Math.max(0L, solidMassMg), false);
        }
        SubstanceSpec spec = registry.find(substanceId).orElse(null);
        if (spec == null || !spec.isWaterMiscible()) {
            return new DissolutionResult(0, solidMassMg, true);
        }
        int maxPpm = spec.waterSolubilityPermille() * 1000;
        int headroomPpm = Math.max(0, maxPpm - Math.max(0, currentCellPpm));
        if (headroomPpm <= 0) {
            return new DissolutionResult(0, solidMassMg, true);
        }
        // Convention: 1,000 mg of solute in 1,000 mB water = 1,000 ppm (0.1%); 1,000,000 mg = 1,000,000 ppm
        long desiredPpm = Math.round((solidMassMg * 1000.0D) / Math.max(1, cellVolumeMb));
        int appliedPpm = (int) Math.min(headroomPpm, Math.min(Integer.MAX_VALUE, desiredPpm));
        long consumedMg = Math.min(solidMassMg, Math.round((appliedPpm * (double) cellVolumeMb) / 1000.0D));
        return new DissolutionResult(appliedPpm, solidMassMg - consumedMg, appliedPpm >= headroomPpm);
    }
}
