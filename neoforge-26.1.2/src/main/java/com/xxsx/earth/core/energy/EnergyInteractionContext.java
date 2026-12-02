package com.xxsx.earth.core.energy;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Physical or world-lore context required before any cross-domain energy interaction can trigger.
 */
public record EnergyInteractionContext(
        String mechanismTag,
        double ambientTemperatureK,
        double couplingEfficiency,
        Set<String> environmentTags,
        Map<String, Double> parameters
) {
    public EnergyInteractionContext {
        Objects.requireNonNull(mechanismTag, "mechanismTag");
        couplingEfficiency = Math.max(0.0D, Math.min(1.0D, couplingEfficiency));
        environmentTags = environmentTags == null ? Set.of() : Set.copyOf(environmentTags);
        parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
    }

    public static EnergyInteractionContext simple(String mechanismTag, double couplingEfficiency) {
        return new EnergyInteractionContext(mechanismTag, 293.0D, couplingEfficiency, Set.of(), Map.of());
    }

    public boolean matchesMechanism(String expected) {
        return expected != null && (expected.equals(mechanismTag) || environmentTags.contains(expected));
    }

    public double parameterOrDefault(String key, double fallback) {
        return parameters.getOrDefault(key, fallback);
    }
}
