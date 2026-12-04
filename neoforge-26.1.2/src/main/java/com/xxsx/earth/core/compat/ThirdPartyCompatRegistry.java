package com.xxsx.earth.core.compat;

import com.xxsx.earth.core.api.v1.AddonCompatApi;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Open third-party ecosystem compatibility registry for the Earth Series.
 * <p>
 * Downstream modules (theology, xuanxue, magic, physical_sciences, etc.) register
 * opt-in soft-compat profiles here without adding hard compile/runtime dependencies on
 * external mods such as The Aether, Create, Iron's Spellbooks, Botania, or GregTech.
 */
public final class ThirdPartyCompatRegistry {
    private final AddonCompatApi addonCompat;
    private final Map<String, ThirdPartyCompatSpec> profiles = new ConcurrentHashMap<>();

    public ThirdPartyCompatRegistry(AddonCompatApi addonCompat) {
        this.addonCompat = addonCompat;
        registerBuiltInTargets();
    }

    private void registerBuiltInTargets() {
        register(new ThirdPartyCompatSpec(
                "earth_core:compat_waystones",
                "waystones",
                "earth_core",
                "worldgen",
                "compat.earth_core.waystones",
                Set.of("settlement_marker", "double_block_safe_place")
        ));
        register(new ThirdPartyCompatSpec(
                "earth_core:compat_jei",
                "jei",
                "earth_core",
                "ui",
                "compat.earth_core.jei",
                Set.of("recipe_lookup", "lore_tooltip_bridge")
        ));
    }

    public ThirdPartyCompatSpec register(ThirdPartyCompatSpec spec) {
        profiles.put(spec.id(), spec);
        return spec;
    }

    public Optional<ThirdPartyCompatSpec> find(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(profiles.get(id));
    }

    public List<ThirdPartyCompatSpec> findByTargetMod(String targetModId) {
        if (targetModId == null || targetModId.isBlank()) {
            return List.of();
        }
        return profiles.values().stream()
                .filter(spec -> targetModId.equals(spec.targetModId()))
                .toList();
    }

    public List<ThirdPartyCompatSpec> activeProfiles() {
        return activeProfiles(addonCompat::isModLoaded);
    }

    /**
     * Evaluates active third-party compat profiles using a caller-supplied mod-loaded predicate.
     * Enables deterministic testing and custom runtime probes without requiring a live ModList.
     */
    public List<ThirdPartyCompatSpec> activeProfiles(Predicate<String> isModLoaded) {
        if (isModLoaded == null) {
            return List.of();
        }
        return profiles.values().stream()
                .filter(spec -> isModLoaded.test(spec.targetModId()))
                .toList();
    }

    public boolean isTargetActive(String targetModId) {
        return addonCompat.isModLoaded(targetModId);
    }

    public Collection<ThirdPartyCompatSpec> all() {
        return Collections.unmodifiableCollection(profiles.values());
    }
}
