package com.xxsx.earth.core.matter;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry mapping vanilla and addon Item IDs (e.g. "minecraft:coal", "earth_xuanxue:spirit_stone_raw")
 * to their physical/fantasy {@link MatterMixture} composition, water-dissolution behavior, and
 * forge alloy additive weights.
 *
 * <p>Key design principle: native elemental metals (Gold) differ from compound ores (Raw Iron)
 * and MC/fantasy materials (Ancient Debris, Redstone, Spirit Stone) using the exact same schema.</p>
 */
public final class ItemSubstanceRegistry {

    public record ItemSubstanceProfile(
            String itemId,
            MatterMixture composition,
            String primarySoluteId,
            int dissolvePpmPerItem,
            boolean forgeAlloyAdditive,
            int forgeFoldPermille,
            boolean forgeableBlank) {

        public ItemSubstanceProfile {
            itemId = (itemId == null || itemId.isBlank()) ? "minecraft:air" : itemId.trim();
            composition = composition == null ? MatterMixture.single("earth_core:iron", SubstancePhase.SOLID, 100_000L, 293) : composition;
            primarySoluteId = (primarySoluteId == null || primarySoluteId.isBlank()) ? null : primarySoluteId.trim();
            dissolvePpmPerItem = Math.max(0, Math.min(1_000_000, dissolvePpmPerItem));
            forgeFoldPermille = Math.max(0, Math.min(500, forgeFoldPermille));
        }

        public boolean isWaterSoluble() {
            return primarySoluteId != null && dissolvePpmPerItem > 0;
        }
    }

    private final Map<String, ItemSubstanceProfile> profiles = new ConcurrentHashMap<>();
    private final Map<String, String> soluteToPrecipitateItem = new ConcurrentHashMap<>();

    public ItemSubstanceRegistry() {
        registerBuiltIns();
    }

    private void registerBuiltIns() {
        // Real-world metals: native Gold vs oxide-bearing Raw Iron vs refined Iron/Copper
        register(new ItemSubstanceProfile(
                "minecraft:iron_ingot",
                MatterMixture.single("earth_core:iron", SubstancePhase.SOLID, 1_000_000L, 293),
                null, 0, true, 120, true
        ));
        register(new ItemSubstanceProfile(
                "minecraft:iron_nugget",
                MatterMixture.single("earth_core:iron", SubstancePhase.SOLID, 111_000L, 293),
                null, 0, true, 30, false
        ));
        register(new ItemSubstanceProfile(
                "minecraft:raw_iron",
                new MatterMixture(SubstancePhase.SOLID, Map.of("earth_core:iron", 700_000L, "earth_core:slag_oxide", 300_000L), 293),
                null, 0, false, 0, false
        ));
        // Native Gold: elemental Au, works cleanly without compound reduction
        register(new ItemSubstanceProfile(
                "minecraft:gold_ingot",
                MatterMixture.single("earth_core:gold", SubstancePhase.SOLID, 1_000_000L, 293),
                null, 0, true, 100, true
        ));
        register(new ItemSubstanceProfile(
                "minecraft:gold_nugget",
                MatterMixture.single("earth_core:gold", SubstancePhase.SOLID, 111_000L, 293),
                null, 0, true, 25, false
        ));
        register(new ItemSubstanceProfile(
                "minecraft:raw_gold",
                new MatterMixture(SubstancePhase.SOLID, Map.of("earth_core:gold", 960_000L, "earth_core:slag_oxide", 40_000L), 293),
                null, 0, true, 80, false
        ));
        register(new ItemSubstanceProfile(
                "minecraft:copper_ingot",
                MatterMixture.single("earth_core:copper", SubstancePhase.SOLID, 1_000_000L, 293),
                null, 0, true, 100, false
        ));

        // Carbon & Manganese alloying additives (steelmaking!)
        register(new ItemSubstanceProfile(
                "minecraft:coal",
                MatterMixture.single("earth_core:carbon", SubstancePhase.POWDER, 200_000L, 293),
                null, 0, true, 10, false // +1.0% C per fold — crisp steel control!
        ));
        register(new ItemSubstanceProfile(
                "minecraft:charcoal",
                MatterMixture.single("earth_core:carbon", SubstancePhase.POWDER, 150_000L, 293),
                null, 0, true, 6, false // +0.6% C per fold — fine carbon tuning!
        ));
        register(new ItemSubstanceProfile(
                "minecraft:flint",
                new MatterMixture(SubstancePhase.SOLID, Map.of("earth_core:manganese", 120_000L, "earth_core:carbon", 30_000L), 293),
                null, 0, true, 18, false // Easy vanilla manganese/hardener additive
        ));

        // MC / Fantasy materials sharing the exact same schema
        register(new ItemSubstanceProfile(
                "minecraft:ancient_debris",
                MatterMixture.single("minecraft:ancient_debris", SubstancePhase.SOLID, 1_000_000L, 293),
                null, 0, true, 150, false
        ));
        register(new ItemSubstanceProfile(
                "minecraft:netherite_scrap",
                MatterMixture.single("minecraft:ancient_debris", SubstancePhase.SOLID, 1_000_000L, 293),
                null, 0, true, 150, true
        ));
        register(new ItemSubstanceProfile(
                "minecraft:netherite_ingot",
                new MatterMixture(SubstancePhase.SOLID, Map.of("minecraft:ancient_debris", 500_000L, "earth_core:gold", 500_000L), 293),
                null, 0, true, 180, true
        ));

        // Water-soluble solids (throw into ponds/oceans/rivers -> dissolves into 3D diffusion field!)
        register(new ItemSubstanceProfile(
                "minecraft:redstone",
                MatterMixture.single("minecraft:redstone", SubstancePhase.POWDER, 250_000L, 293),
                "minecraft:redstone", 60_000, true, 40, false
        ));
        register(new ItemSubstanceProfile(
                "minecraft:glowstone_dust",
                MatterMixture.single("minecraft:glowstone", SubstancePhase.POWDER, 250_000L, 293),
                "minecraft:glowstone", 55_000, true, 35, false
        ));
        register(new ItemSubstanceProfile(
                "minecraft:sugar",
                MatterMixture.single(SubstanceRegistry.SUGAR, SubstancePhase.POWDER, 300_000L, 293),
                SubstanceRegistry.SUGAR, 120_000, false, 0, false
        ));

        // Evaporation / supersaturation precipitate defaults
        registerPrecipitate(SubstanceRegistry.SUGAR, "minecraft:sugar");
        registerPrecipitate("minecraft:redstone", "minecraft:redstone");
        registerPrecipitate("minecraft:glowstone", "minecraft:glowstone_dust");
    }

    public void register(ItemSubstanceProfile profile) {
        if (profile != null && profile.itemId() != null) {
            profiles.put(profile.itemId(), profile);
        }
    }

    public void registerPrecipitate(String soluteId, String itemId) {
        if (soluteId != null && !soluteId.isBlank() && itemId != null && !itemId.isBlank()) {
            soluteToPrecipitateItem.put(soluteId.trim(), itemId.trim());
        }
    }

    public Optional<ItemSubstanceProfile> find(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(profiles.get(itemId.trim()));
    }

    public Optional<String> precipitateItemFor(String soluteId) {
        if (soluteId == null || soluteId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(soluteToPrecipitateItem.get(soluteId.trim()));
    }

    public Collection<ItemSubstanceProfile> all() {
        return Collections.unmodifiableCollection(profiles.values());
    }

    public Map<String, Integer> defaultPermilleFor(String itemId) {
        Optional<ItemSubstanceProfile> opt = find(itemId);
        if (opt.isEmpty()) {
            return Map.of("earth_core:iron", 1000);
        }
        MatterMixture mix = opt.get().composition();
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String sub : mix.componentMg().keySet()) {
            int pm = mix.permilleOf(sub);
            if (pm > 0) {
                out.put(sub, pm);
            }
        }
        return out.isEmpty() ? Map.of("earth_core:iron", 1000) : out;
    }
}
