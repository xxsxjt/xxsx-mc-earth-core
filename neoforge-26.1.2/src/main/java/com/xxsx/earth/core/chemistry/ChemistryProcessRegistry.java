package com.xxsx.earth.core.chemistry;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thin-core registry for cross-mod chemical processes, pH estimation, and reagent contracts.
 * Active lab gameplay and machines live in the standalone Earth: Chemistry (earth_chemistry) mod.
 */
public final class ChemistryProcessRegistry {
    private final Map<String, ChemicalProcessSpec> processes = new ConcurrentHashMap<>();

    public ChemistryProcessRegistry() {
        registerDefaults();
    }

    private void registerDefaults() {
        register(new ChemicalProcessSpec(
                "earth_core:brine_electrolysis",
                "earth_core",
                ChemicalProcessType.ELECTROLYSIS,
                List.of("earth_core:water", "earth_core:sea_salt"),
                List.of("earth_core:alkali_base", "earth_core:chlorine_gas"),
                25.0,
                7.0,
                +422.0,
                "Chlor-alkali electrolysis of saline brine into caustic alkali and chlorine"
        ));
        register(new ChemicalProcessSpec(
                "earth_core:crude_fractional_distillation",
                "earth_core",
                ChemicalProcessType.DISTILLATION,
                List.of("earth_core:crude_oil"),
                List.of("earth_core:naphtha_fraction", "earth_core:pitch_residue"),
                180.0,
                7.0,
                +145.0,
                "Thermal fractional distillation of crude oil into light fuel and heavy residue"
        ));
        register(new ChemicalProcessSpec(
                "earth_core:acid_ore_leaching",
                "earth_core",
                ChemicalProcessType.LEACHING,
                List.of("earth_core:iron", "earth_core:oxide_slag"),
                List.of("earth_core:iron"),
                60.0,
                1.8,
                -68.0,
                "Hydrometallurgical acid leaching separating oxide slag from metallic iron"
        ));
        register(new ChemicalProcessSpec(
                "earth_core:acid_alkali_neutralization",
                "earth_core",
                ChemicalProcessType.NEUTRALIZATION,
                List.of("earth_core:acid_solution", "earth_core:alkali_base"),
                List.of("earth_core:water", "earth_core:sea_salt"),
                20.0,
                7.0,
                -57.3,
                "Exothermic neutralization returning aqueous solution toward pH 7.0"
        ));
    }

    public void register(ChemicalProcessSpec spec) {
        processes.put(spec.id(), spec);
    }

    public Optional<ChemicalProcessSpec> find(String id) {
        return Optional.ofNullable(processes.get(id));
    }

    public Collection<ChemicalProcessSpec> all() {
        return Collections.unmodifiableCollection(processes.values());
    }

    public List<ChemicalProcessSpec> byType(ChemicalProcessType type) {
        return processes.values().stream()
                .filter(p -> p.processType() == type)
                .toList();
    }

    public List<ChemicalProcessSpec> byOwner(String modId) {
        return processes.values().stream()
                .filter(p -> p.ownerModId().equals(modId))
                .toList();
    }

    /**
     * Estimates solution pH from solute ppm concentrations (acidic vs alkaline solutes).
     */
    public double estimatePh(int acidPpm, int alkaliPpm, int saltPpm) {
        double net = (alkaliPpm - acidPpm) / 100_000.0;
        double ph = 7.0 + Math.tanh(net * 2.4) * 5.8;
        if (saltPpm > 30_000) {
            ph += 0.15;
        }
        return Math.max(0.5, Math.min(13.5, Math.round(ph * 100.0) / 100.0));
    }
}
