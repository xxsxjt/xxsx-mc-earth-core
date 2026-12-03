package com.xxsx.earth.core.compat;

import java.util.Set;

/**
 * Metadata descriptor for an opt-in third-party ecosystem integration profile
 * (e.g. The Aether, Create, Iron's Spellbooks, Botania, Occultism, GregTech, Waystones, JEI).
 */
public record ThirdPartyCompatSpec(
        String id,
        String targetModId,
        String providerModId,
        String domainTag,
        String descriptionKey,
        Set<String> capabilities
) {
    public ThirdPartyCompatSpec {
        id = (id == null || id.isBlank()) ? "earth_core:unnamed_compat" : id.trim();
        targetModId = (targetModId == null || targetModId.isBlank()) ? "unknown" : targetModId.trim();
        providerModId = (providerModId == null || providerModId.isBlank()) ? "earth_core" : providerModId.trim();
        domainTag = (domainTag == null || domainTag.isBlank()) ? "general" : domainTag.trim();
        descriptionKey = (descriptionKey == null || descriptionKey.isBlank()) ? "compat.earth_core.generic" : descriptionKey.trim();
        capabilities = capabilities == null ? Set.of() : Set.copyOf(capabilities);
    }
}
