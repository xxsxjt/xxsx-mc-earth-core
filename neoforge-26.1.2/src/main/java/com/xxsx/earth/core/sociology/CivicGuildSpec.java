package com.xxsx.earth.core.sociology;

import java.util.Objects;

/**
 * Declarative guild / civic faction contract registered by any Earth Series discipline mod.
 */
public record CivicGuildSpec(
        String id,
        String ownerModId,
        String displayName,
        String disciplineCode,
        double prosperityWeight,
        String description
) {
    public CivicGuildSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerModId, "ownerModId");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(disciplineCode, "disciplineCode");
        if (prosperityWeight < 0.0) {
            throw new IllegalArgumentException("prosperityWeight must be >= 0");
        }
        description = description == null ? "" : description;
    }
}
