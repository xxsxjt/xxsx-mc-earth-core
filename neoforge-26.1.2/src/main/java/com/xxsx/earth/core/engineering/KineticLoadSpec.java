package com.xxsx.earth.core.engineering;

import com.xxsx.earth.core.energy.EnergyDomain;
import java.util.Objects;

/**
 * Describes a machine or shaft consumer participating in cross-mod kinetic / electromechanical transfer.
 */
public record KineticLoadSpec(
        String id,
        String ownerModId,
        double minRpm,
        double torqueRequirementNm,
        EnergyDomain energyDomain,
        String description
) {
    public KineticLoadSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerModId, "ownerModId");
        Objects.requireNonNull(energyDomain, "energyDomain");
        if (minRpm < 0.0 || torqueRequirementNm < 0.0) {
            throw new IllegalArgumentException("minRpm and torqueRequirementNm must be >= 0");
        }
        description = description == null ? "" : description;
    }

    public double requiredMechanicalWatts() {
        return torqueRequirementNm * (minRpm * 2.0 * Math.PI / 60.0);
    }
}
