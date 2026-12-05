package com.xxsx.earth.core.sociology;

import java.util.Objects;

/**
 * Civic policy / settlement decree registered by sociology or allied discipline mods.
 */
public record CivicDecreeSpec(
        String id,
        String ownerModId,
        String displayName,
        double prosperityBonus,
        double trustBonus,
        int tradeDiscountPercent,
        String description
) {
    public CivicDecreeSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerModId, "ownerModId");
        Objects.requireNonNull(displayName, "displayName");
        if (tradeDiscountPercent < 0 || tradeDiscountPercent > 60) {
            throw new IllegalArgumentException("tradeDiscountPercent out of [0, 60]: " + tradeDiscountPercent);
        }
        description = description == null ? "" : description;
    }
}
