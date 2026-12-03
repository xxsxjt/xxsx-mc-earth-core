package com.xxsx.earth.core.compat;

import java.util.Set;

/**
 * Cross-mod belief / pantheon relation rule for theology, xuanxue, and third-party
 * mythological ecosystems (such as Aether Valkyrie devotion or Daoist-Orthodox syncretism).
 */
public record PantheonRelationSpec(
        String id,
        String sourcePantheonId,
        String targetPantheonId,
        RelationType relationType,
        String reconciliationMechanismTag,
        double devotionModifier,
        Set<String> tags
) {
    public enum RelationType {
        HARMONIOUS,
        SYNCRETIC,
        TENSION,
        EXCLUSIVE_CONFLICT
    }

    public PantheonRelationSpec {
        id = (id == null || id.isBlank()) ? "earth_core:unnamed_pantheon_relation" : id.trim();
        sourcePantheonId = (sourcePantheonId == null || sourcePantheonId.isBlank()) ? "unknown" : sourcePantheonId.trim();
        targetPantheonId = (targetPantheonId == null || targetPantheonId.isBlank()) ? "unknown" : targetPantheonId.trim();
        relationType = relationType == null ? RelationType.SYNCRETIC : relationType;
        reconciliationMechanismTag = reconciliationMechanismTag == null ? "" : reconciliationMechanismTag.trim();
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }

    public boolean canReconcileWith(String mechanismTag) {
        return !reconciliationMechanismTag.isEmpty()
                && mechanismTag != null
                && reconciliationMechanismTag.equals(mechanismTag.trim());
    }
}
