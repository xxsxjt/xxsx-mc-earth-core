package com.xxsx.earth.core.energy;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable metadata descriptor for a concrete energy type registered by {@code earth_core},
 * an Earth discipline mod, or a third-party compatibility bridge.
 */
public record EnergyTypeSpec(
        String id,
        EnergyDomain domain,
        String unitSymbol,
        EnergyConservationPolicy conservationPolicy,
        int tintRgb,
        String descriptionKey,
        Set<String> tags
) {
    public EnergyTypeSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(domain, "domain");
        Objects.requireNonNull(unitSymbol, "unitSymbol");
        Objects.requireNonNull(conservationPolicy, "conservationPolicy");
        Objects.requireNonNull(descriptionKey, "descriptionKey");
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        if (id.isBlank()) {
            throw new IllegalArgumentException("EnergyTypeSpec id cannot be blank");
        }
    }

    public boolean isPhysical() {
        return domain.physical();
    }

    public boolean hasTag(String tag) {
        return tag != null && tags.contains(tag);
    }
}
