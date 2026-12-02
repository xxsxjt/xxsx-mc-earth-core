package com.xxsx.earth.core.energy;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Open catalog of Minecraft vanilla anomalous/persistent energy phenomena.
 */
public final class VanillaAnomalyRegistry {

    private final Map<String, VanillaAnomalySpec> anomalies = new ConcurrentHashMap<>();

    public VanillaAnomalyRegistry() {
        register(new VanillaAnomalySpec(
                "earth_core:vanilla_campfire",
                "minecraft:campfire",
                EnergyRegistry.THERMAL_HEAT_ID,
                120.0D,
                760.0D,
                true,
                Set.of("gentle_heat", "tempering", "cooking", "boiling")
        ));
        register(new VanillaAnomalySpec(
                "earth_core:vanilla_soul_campfire",
                "minecraft:soul_campfire",
                EnergyRegistry.THERMAL_HEAT_ID,
                185.0D,
                980.0D,
                true,
                Set.of("soul_heat", "boiling", "supernatural_resonance")
        ));
        register(new VanillaAnomalySpec(
                "earth_core:vanilla_netherrack_fire",
                "minecraft:fire",
                EnergyRegistry.THERMAL_HEAT_ID,
                260.0D,
                1120.0D,
                true,
                Set.of("eternal_flame", "forging_heat", "boiling")
        ));
        register(new VanillaAnomalySpec(
                "earth_core:vanilla_magma_block",
                "minecraft:magma_block",
                EnergyRegistry.THERMAL_HEAT_ID,
                210.0D,
                1050.0D,
                true,
                Set.of("geothermal", "underwater_boiling", "forging_heat")
        ));
        register(new VanillaAnomalySpec(
                "earth_core:vanilla_redstone_torch",
                "minecraft:redstone_torch",
                EnergyRegistry.ELECTRICAL_CHARGE_ID,
                15.0D,
                298.0D,
                true,
                Set.of("logic_signal", "low_power_excitation", "redstone_anomaly")
        ));
    }

    public VanillaAnomalySpec register(VanillaAnomalySpec spec) {
        anomalies.put(spec.id(), spec);
        return spec;
    }

    public Optional<VanillaAnomalySpec> find(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(anomalies.get(id));
    }

    public Optional<VanillaAnomalySpec> findByBlockId(String blockId) {
        if (blockId == null) {
            return Optional.empty();
        }
        return anomalies.values().stream()
                .filter(spec -> spec.blockOrEntityId().equals(blockId))
                .findFirst();
    }

    public Collection<VanillaAnomalySpec> all() {
        return Collections.unmodifiableCollection(anomalies.values());
    }
}
