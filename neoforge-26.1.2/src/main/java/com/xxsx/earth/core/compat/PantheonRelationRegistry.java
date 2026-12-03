package com.xxsx.earth.core.compat;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Neutral registry allowing theology, xuanxue, and third-party addon bridges to declare
 * pantheon alignments, faith conflicts, and reconciliation rites without hard coupling.
 */
public final class PantheonRelationRegistry {
    private final Map<String, PantheonRelationSpec> relations = new ConcurrentHashMap<>();

    public PantheonRelationSpec register(PantheonRelationSpec spec) {
        relations.put(spec.id(), spec);
        return spec;
    }

    public Optional<PantheonRelationSpec> find(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(relations.get(id));
    }

    public List<PantheonRelationSpec> findBetween(String pantheonA, String pantheonB) {
        if (pantheonA == null || pantheonB == null) {
            return List.of();
        }
        return relations.values().stream()
                .filter(r -> (r.sourcePantheonId().equals(pantheonA) && r.targetPantheonId().equals(pantheonB))
                        || (r.sourcePantheonId().equals(pantheonB) && r.targetPantheonId().equals(pantheonA)))
                .toList();
    }

    public Collection<PantheonRelationSpec> all() {
        return Collections.unmodifiableCollection(relations.values());
    }
}
