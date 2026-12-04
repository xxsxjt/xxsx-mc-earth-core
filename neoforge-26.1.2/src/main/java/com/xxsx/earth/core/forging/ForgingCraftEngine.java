package com.xxsx.earth.core.forging;

import com.xxsx.earth.core.api.v1.ForgingPresetApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.matter.MatterMixture;
import com.xxsx.earth.core.matter.MatterMixtureEngine;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure deterministic bladesmithing & metallurgy physics engine ("Forged in Fire" freeform craft).
 *
 * <p>No forced recipe railroading: the player's alloy proportions (Fe/C/Mn/Au/Ancient Debris/Spirit Qi),
 * heating temperature, zone-by-zone hammer strikes (spine/edge/tip), world fluid quench medium
 * (freshwater, seawater brine, diffused Spirit Spring, oil, lava), and post-quench tempering
 * directly determine hardness, toughness, attack damage bonus, durability multiplier, Qi affinity,
 * and brittleness risk.</p>
 */
public final class ForgingCraftEngine {

    public static final int OPTIMAL_FORGE_MIN_K = 900;
    public static final int WARM_FORGE_MIN_K = 700;
    public static final int QUENCH_MIN_K = 950;
    public static final int TEMPER_MIN_K = 450;
    public static final int TEMPER_MAX_K = 660;

    public record FoldOutcome(
            boolean accepted,
            String reasonKey,
            ForgingState nextState) {}

    public record StrikeOutcome(
            ForgingState nextState,
            boolean coldWorked,
            boolean crackedUntempered,
            int stressAdded) {}

    public record QuenchOutcome(
            boolean hardened,
            String mediumId,
            int absorbedSpiritPpm,
            int stressAdded,
            ForgingState nextState) {}

    public record BladeMetrics(
            String gradeKey,
            String gradeLabelZh,
            float hardness,
            float toughness,
            float durabilityMultiplier,
            float attackBonus,
            float qiAffinity,
            float brittlenessRisk,
            boolean hasDefectWarning) {

        public ForgingPresetApi.MaterialProfile toMaterialProfile(ForgingState state) {
            return new ForgingPresetApi.MaterialProfile(
                    "forged_" + gradeKey,
                    gradeLabelZh,
                    hardness,
                    Math.max(0.6F, toughness / 5.0F),
                    qiAffinity,
                    durabilityMultiplier,
                    attackBonus,
                    state.alloyPermille(),
                    false
            );
        }
    }

    /**
     * Newton-law heating toward a forge/campfire/lava source.
     * Also handles two authentic thermal transitions:
     * - Gently reheating a quenched blade into [450..660 K] triggers Tempering (relieves stress!).
     * - Overheating a quenched blade past 960 K anneals/resets the quench so it can be re-quenched.
     */
    public ForgingState heat(ForgingState state, int sourceTempK, double approachFactor) {
        double f = Math.max(0.05D, Math.min(0.85D, approachFactor));
        int nextTemp = (int) Math.round(state.temperatureK() + (sourceTempK - state.temperatureK()) * f);
        nextTemp = Math.max(state.temperatureK(), Math.min(sourceTempK, nextTemp));

        boolean quenched = state.quenched();
        String quenchMedium = state.quenchMedium();
        int quenchSpiritPpm = state.quenchSpiritPpm();
        boolean tempered = state.tempered();
        int temperCycles = state.temperCycles();
        int stress = state.structuralStress();

        if (quenched && nextTemp >= TEMPER_MIN_K && nextTemp <= TEMPER_MAX_K) {
            tempered = true;
            temperCycles = Math.min(8, temperCycles + 1);
            stress = Math.max(0, stress - 28);
        } else if (quenched && nextTemp >= 960) {
            // Re-austenitizing / annealing: resets prior quench and clears thermal stress
            quenched = false;
            quenchMedium = "none";
            quenchSpiritPpm = 0;
            tempered = false;
            stress = Math.max(0, stress - 18);
        }

        return new ForgingState(
                state.alloyPermille(), nextTemp,
                state.spineStrikes(), state.edgeStrikes(), state.tipStrikes(),
                quenched, quenchMedium, quenchSpiritPpm, tempered, temperCycles, stress, state.foldingCount()
        );
    }

    public ForgingState cool(ForgingState state, int ambientTempK, double factor) {
        if (state.temperatureK() <= ambientTempK) {
            return state;
        }
        double f = Math.max(0.01D, Math.min(0.95D, factor));
        int delta = Math.max(1, (int) Math.round((state.temperatureK() - ambientTempK) * f));
        int nextTemp = Math.max(ambientTempK, state.temperatureK() - delta);
        return state.withTemperature(nextTemp);
    }

    /**
     * Folds a mass-conserving alloy additive into the workpiece.
     * Respects real/fantasy metallurgical distinctions:
     * - Native Gold folds cleanly even at warm temperatures (>= 650 K).
     * - Ancient Debris requires ultra-high heat (>= 1400 K) OR Gold already present (>= 50 permille) as binder flux.
     * - Standard carbon/steel additives require forging heat (>= 880 K).
     */
    public FoldOutcome foldAdditive(ForgingState state, MatterMixture additive, int foldPermille) {
        if (additive == null || additive.totalMassMg() <= 0L || foldPermille <= 0) {
            return new FoldOutcome(false, "msg.earth_core.forge.invalid_additive", state);
        }
        boolean isNativeGold = additive.fractionOf("earth_core:gold") >= 0.85D;
        boolean hasAncientDebris = additive.fractionOf("minecraft:ancient_debris") > 0.10D;

        if (hasAncientDebris) {
            boolean hasGoldFlux = state.permilleOf("earth_core:gold") >= 50 || additive.fractionOf("earth_core:gold") >= 0.25D;
            if (!hasGoldFlux && state.temperatureK() < 1400) {
                return new FoldOutcome(false, "msg.earth_core.forge.debris_needs_flux", state);
            }
        } else if (isNativeGold) {
            if (state.temperatureK() < 650) {
                return new FoldOutcome(false, "msg.earth_core.forge.too_cold_gold", state);
            }
        } else if (state.temperatureK() < 880) {
            return new FoldOutcome(false, "msg.earth_core.forge.too_cold", state);
        }

        int clampedFold = Math.max(5, Math.min(400, foldPermille));
        double keepWeight = (1000 - clampedFold) / 1000.0D;
        double addWeight = clampedFold / 1000.0D;

        Map<String, Double> blended = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : state.alloyPermille().entrySet()) {
            blended.merge(e.getKey(), e.getValue() * keepWeight, Double::sum);
        }
        long addTotal = additive.totalMassMg();
        for (Map.Entry<String, Long> e : additive.componentMg().entrySet()) {
            double share = (e.getValue() / (double) addTotal) * 1000.0D * addWeight;
            blended.merge(e.getKey(), share, Double::sum);
        }

        Map<String, Integer> normalized = normalizePermille(blended);
        int nextTemp = Math.max(ForgingState.AMBIENT_TEMP_K, state.temperatureK() - 35);
        ForgingState next = new ForgingState(
                normalized,
                nextTemp,
                state.spineStrikes(),
                state.edgeStrikes(),
                state.tipStrikes(),
                false, "none", 0, false, state.temperCycles(),
                Math.max(0, state.structuralStress() - 4),
                state.foldingCount() + 1
        );
        return new FoldOutcome(true, "msg.earth_core.forge.folded", next);
    }

    /**
     * Strikes a chosen blade zone on the anvil.
     * - Hot (>= 900 K): clean plastic deformation, zero stress.
     * - Warm (700..899 K): mild work-hardening stress (+4).
     * - Cold (< 700 K): cold-work micro-fracture stress (+14).
     * - Hammering a quenched, untempered blade: severe brittle shock (+22)!
     * - Gentle post-temper planishing: refines geometry with negligible stress (+2).
     */
    public StrikeOutcome strike(ForgingState state, StrikeZone zone) {
        int spine = state.spineStrikes();
        int edge = state.edgeStrikes();
        int tip = state.tipStrikes();
        if (zone == StrikeZone.SPINE) spine = Math.min(32, spine + 1);
        else if (zone == StrikeZone.EDGE) edge = Math.min(32, edge + 1);
        else tip = Math.min(32, tip + 1);

        int stressAdded;
        boolean coldWorked = false;
        boolean crackedUntempered = false;
        int tempDrop;

        if (state.quenched() && !state.tempered()) {
            stressAdded = 22;
            crackedUntempered = true;
            tempDrop = 10;
        } else if (state.quenched() && state.tempered()) {
            // Post-temper planishing: fine-tunes blade geometry safely
            stressAdded = 2;
            tempDrop = 8;
        } else if (state.temperatureK() >= OPTIMAL_FORGE_MIN_K) {
            stressAdded = 0;
            tempDrop = 28;
        } else if (state.temperatureK() >= WARM_FORGE_MIN_K) {
            stressAdded = 4;
            tempDrop = 20;
        } else {
            stressAdded = 14;
            coldWorked = true;
            tempDrop = 8;
        }

        int nextTemp = Math.max(ForgingState.AMBIENT_TEMP_K, state.temperatureK() - tempDrop);
        int nextStress = Math.min(100, state.structuralStress() + stressAdded);

        ForgingState next = new ForgingState(
                state.alloyPermille(), nextTemp,
                spine, edge, tip,
                state.quenched(), state.quenchMedium(), state.quenchSpiritPpm(),
                state.tempered(), state.temperCycles(), nextStress, state.foldingCount()
        );
        return new StrikeOutcome(next, coldWorked, crackedUntempered, stressAdded);
    }

    /**
     * Quenches a workpiece in a real world fluid cell (sampled via EarthCoreApi.fluids()).
     * Captures live Spirit Qi concentration, ocean brine salinity, oil, or lava!
     */
    public QuenchOutcome quench(ForgingState state, SolutionComposition worldMedium, boolean isLava) {
        int targetTemp = isLava ? 820 : (worldMedium == null ? 293 : Math.min(360, worldMedium.temperatureK()));
        if (!state.isHotForQuench()) {
            // Too cool to form martensite: simply cools down
            ForgingState cooled = state.withTemperature(Math.min(state.temperatureK(), targetTemp));
            return new QuenchOutcome(false, "cooled", 0, 0, cooled);
        }

        String mediumId;
        int spiritPpm = 0;
        int baseQuenchStress;
        double carbonFrac = state.permilleOf("earth_core:carbon") / 1000.0D;

        if (isLava) {
            mediumId = "lava";
            baseQuenchStress = 4;
        } else {
            int resonantPm = worldMedium == null ? 0 : worldMedium.concentrationOf(SubstanceRegistry.RESONANT_FLUX);
            int spiritPm = worldMedium == null ? 0 : worldMedium.concentrationOf(SubstanceRegistry.SPIRIT_QI);
            int aetherPm = worldMedium == null ? 0 : worldMedium.concentrationOf("earth_magic:liquid_aether");
            int holyPm = worldMedium == null ? 0 : worldMedium.concentrationOf("earth_theology:holy_water");
            int saltPm = worldMedium == null ? 0 : worldMedium.concentrationOf(SubstanceRegistry.SALT);
            int oilPm = worldMedium == null ? 0 : worldMedium.concentrationOf(SubstanceRegistry.CRUDE_OIL);

            if (resonantPm >= 15) {
                mediumId = "resonant_flux";
                spiritPpm = resonantPm * 1000;
                baseQuenchStress = carbonFrac >= 0.014D ? 6 : 3; // Harmonic Resonant Flux dampens martensitic shock
            } else if (spiritPm >= 20) {
                mediumId = "spirit_spring";
                spiritPpm = spiritPm * 1000;
                baseQuenchStress = carbonFrac >= 0.014D ? 10 : 5; // Spirit Qi cushions thermal shock!
            } else if (aetherPm >= 20) {
                mediumId = "liquid_aether";
                spiritPpm = aetherPm * 1000;
                baseQuenchStress = carbonFrac >= 0.014D ? 8 : 4; // Liquid Aether channels arcane conductivity
            } else if (holyPm >= 20) {
                mediumId = "holy_water";
                spiritPpm = holyPm * 1000;
                baseQuenchStress = carbonFrac >= 0.014D ? 7 : 4; // Sanctified water tempers grain cleanly
            } else if (oilPm >= 20) {
                mediumId = "oil";
                baseQuenchStress = 4; // Gentle oil quench!
            } else if (saltPm >= 20) {
                mediumId = "brine";
                baseQuenchStress = carbonFrac >= 0.008D ? 18 : 10; // Brine quenches fastest -> sharp but high stress until tempered
            } else {
                mediumId = "water";
                baseQuenchStress = carbonFrac >= 0.008D ? 12 : 7;
            }
        }

        int nextStress = Math.min(100, state.structuralStress() + baseQuenchStress);
        ForgingState next = new ForgingState(
                state.alloyPermille(),
                targetTemp,
                state.spineStrikes(),
                state.edgeStrikes(),
                state.tipStrikes(),
                true,
                mediumId,
                spiritPpm,
                false,
                state.temperCycles(),
                nextStress,
                state.foldingCount()
        );
        return new QuenchOutcome(true, mediumId, spiritPpm, baseQuenchStress, next);
    }

    /**
     * Evaluates final weapon/implement properties directly from the physical alloy, hammering
     * balance, world-fluid quench medium, and tempering state.
     */
    public BladeMetrics evaluate(ForgingState state, SubstanceRegistry substances, MatterMixtureEngine matter) {
        Map<String, Long> mgMap = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : state.alloyPermille().entrySet()) {
            mgMap.put(e.getKey(), e.getValue() * 1_000L);
        }
        MatterMixture mix = new MatterMixture(SubstancePhase.SOLID, mgMap, state.temperatureK());
        MatterMixtureEngine.DerivedProperties derived = matter.deriveProperties(mix);

        double hardness = derived.mohsHardness();
        double toughness = 4.5D + Math.min(6, state.spineStrikes()) * 0.45D;
        double edgeFactor = Math.min(8, state.edgeStrikes()) * 0.28D;
        double tipFactor = Math.min(6, state.tipStrikes()) * 0.22D;
        double qiAffinity = Math.max(0.65D, derived.qiAffinity());

        // Quench bonuses
        if (state.quenched()) {
            switch (state.quenchMedium()) {
                case "resonant_flux" -> {
                    double ratio = Math.min(1.0D, state.quenchSpiritPpm() / 500_000.0D);
                    hardness += 1.5D + 1.1D * ratio;
                    toughness += 1.1D + 0.7D * ratio;
                    qiAffinity += 0.65D + 0.95D * ratio;
                }
                case "spirit_spring" -> {
                    double spiritRatio = Math.min(1.0D, state.quenchSpiritPpm() / 500_000.0D);
                    hardness += 1.4D + 1.0D * spiritRatio;
                    toughness += 0.8D + 0.6D * spiritRatio;
                    qiAffinity += 0.45D + 0.85D * spiritRatio;
                }
                case "liquid_aether" -> {
                    double ratio = Math.min(1.0D, state.quenchSpiritPpm() / 500_000.0D);
                    hardness += 1.3D + 0.85D * ratio;
                    toughness += 0.7D + 0.5D * ratio;
                    qiAffinity += 0.55D + 0.85D * ratio;
                }
                case "holy_water" -> {
                    double ratio = Math.min(1.0D, state.quenchSpiritPpm() / 500_000.0D);
                    hardness += 1.25D + 0.55D * ratio;
                    toughness += 1.15D + 0.55D * ratio;
                    qiAffinity += 0.35D + 0.50D * ratio;
                }
                case "brine" -> {
                    hardness += 1.7D;
                    edgeFactor += 0.45D;
                }
                case "oil" -> {
                    hardness += 1.0D;
                    toughness += 1.2D;
                }
                case "water" -> hardness += 1.3D;
                case "lava" -> toughness += 0.7D;
                default -> {}
            }
        }

        // Tempering converts excess brittleness into resilience
        if (state.tempered()) {
            toughness += 1.1D + Math.min(3, state.temperCycles()) * 0.2D;
            hardness = Math.max(3.5D, hardness - 0.15D);
        }

        // Brittleness risk from unresolved structural stress & untempered high-carbon quench
        double brittleness = Math.max(0.0D, Math.min(1.0D, state.structuralStress() / 100.0D));
        if (state.quenched() && !state.tempered() && state.permilleOf("earth_core:carbon") >= 8) {
            brittleness = Math.min(1.0D, brittleness + 0.18D);
        }

        double durabilityMul = 0.85D + toughness * 0.085D - brittleness * 0.45D;
        if (state.permilleOf("minecraft:ancient_debris") >= 100) {
            durabilityMul += 0.35D;
        }
        durabilityMul = Math.max(0.45D, Math.min(2.60D, durabilityMul));

        double attackBonus = Math.max(0.0D, (hardness - 4.0D) * 0.42D + edgeFactor + tipFactor * 0.65D - brittleness * 1.2D);
        attackBonus = Math.min(6.5D, attackBonus);

        qiAffinity += Math.min(6, state.tipStrikes()) * 0.04D;
        qiAffinity = Math.max(0.5D, Math.min(3.5D, qiAffinity));

        boolean defect = brittleness >= 0.32D;
        String gradeKey;
        String gradeZh;
        if (defect) {
            gradeKey = "flawed";
            gradeZh = "暗伤脆胚";
        } else if (state.quenched() && "resonant_flux".equals(state.quenchMedium()) && state.tempered() && state.totalStrikes() >= 4) {
            gradeKey = "resonant_forged";
            gradeZh = "谐振绝锻";
        } else if (state.quenched() && "spirit_spring".equals(state.quenchMedium()) && state.tempered() && state.totalStrikes() >= 4) {
            gradeKey = "spirit_forged";
            gradeZh = "灵泉绝锻";
        } else if (state.quenched() && "liquid_aether".equals(state.quenchMedium()) && state.tempered() && state.totalStrikes() >= 4) {
            gradeKey = "aether_forged";
            gradeZh = "以太秘锻";
        } else if (state.quenched() && "holy_water".equals(state.quenchMedium()) && state.tempered() && state.totalStrikes() >= 4) {
            gradeKey = "sanctified_forged";
            gradeZh = "圣泉祝锻";
        } else if (state.quenched() && state.tempered() && state.totalStrikes() >= 5 && attackBonus >= 2.2D) {
            gradeKey = "masterwork";
            gradeZh = "百炼神钢";
        } else if (state.totalStrikes() >= 3 || state.quenched() || state.foldingCount() >= 1) {
            gradeKey = "refined";
            gradeZh = "精锻良材";
        } else {
            gradeKey = "crude";
            gradeZh = "初锻铁胚";
        }

        return new BladeMetrics(
                gradeKey,
                gradeZh,
                (float) hardness,
                (float) toughness,
                (float) durabilityMul,
                (float) attackBonus,
                (float) qiAffinity,
                (float) brittleness,
                defect
        );
    }

    private static Map<String, Integer> normalizePermille(Map<String, Double> raw) {
        double sum = 0.0D;
        for (double v : raw.values()) {
            if (v > 0.0D) sum += v;
        }
        if (sum <= 0.0D) {
            return Map.of("earth_core:iron", 1000);
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        int assigned = 0;
        String topKey = null;
        int topVal = -1;
        for (Map.Entry<String, Double> e : raw.entrySet()) {
            int pm = (int) Math.round((e.getValue() / sum) * 1000.0D);
            if (pm > 0) {
                out.put(e.getKey(), pm);
                assigned += pm;
                if (pm > topVal) {
                    topVal = pm;
                    topKey = e.getKey();
                }
            }
        }
        if (topKey != null && assigned != 1000) {
            int adjusted = Math.max(1, out.get(topKey) + (1000 - assigned));
            out.put(topKey, adjusted);
        }
        return out.isEmpty() ? Map.of("earth_core:iron", 1000) : out;
    }
}
