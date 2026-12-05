package com.xxsx.earth.core.chemistry;

import java.util.List;
import java.util.Objects;

/**
 * Declarative specification of a cross-mod chemical process.
 */
public record ChemicalProcessSpec(
        String id,
        String ownerModId,
        ChemicalProcessType processType,
        List<String> inputSubstanceIds,
        List<String> outputSubstanceIds,
        double minTempCelsius,
        double targetPh,
        double enthalpyKj,
        String description
) {
    public ChemicalProcessSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerModId, "ownerModId");
        Objects.requireNonNull(processType, "processType");
        inputSubstanceIds = List.copyOf(Objects.requireNonNull(inputSubstanceIds, "inputSubstanceIds"));
        outputSubstanceIds = List.copyOf(Objects.requireNonNull(outputSubstanceIds, "outputSubstanceIds"));
        if (targetPh < 0.0 || targetPh > 14.0) {
            throw new IllegalArgumentException("targetPh out of [0, 14]: " + targetPh);
        }
        description = description == null ? "" : description;
    }

    public boolean isExothermic() {
        return enthalpyKj < 0.0;
    }
}
