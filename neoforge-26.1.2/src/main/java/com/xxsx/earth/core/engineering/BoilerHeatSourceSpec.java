package com.xxsx.earth.core.engineering;

import java.util.Objects;

/**
 * Describes a block that can supply thermal power to steam boilers or industrial heat exchangers.
 */
public record BoilerHeatSourceSpec(
        String blockId,
        String ownerModId,
        double heatOutputWatts,
        double maxTempCelsius,
        boolean continuous,
        String description
) {
    public BoilerHeatSourceSpec {
        Objects.requireNonNull(blockId, "blockId");
        Objects.requireNonNull(ownerModId, "ownerModId");
        if (heatOutputWatts < 0.0) {
            throw new IllegalArgumentException("heatOutputWatts must be >= 0");
        }
        description = description == null ? "" : description;
    }
}
