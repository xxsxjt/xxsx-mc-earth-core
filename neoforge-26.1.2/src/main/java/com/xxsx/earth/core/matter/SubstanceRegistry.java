package com.xxsx.earth.core.matter;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe unified substance registry shared across all Earth Series modules.
 * Pre-registers real-world baseline substances and self-consistent Minecraft/fantasy baselines;
 * discipline addons register their own substances (e.g. earth_xuanxue:spirit_qi) at startup.
 */
public final class SubstanceRegistry {
    public static final String WATER = "minecraft:water";
    public static final String SALT = "earth_core:salt";
    public static final String CRUDE_OIL = "earth_core:crude_oil";
    public static final String SPIRIT_QI = "earth_xuanxue:spirit_qi";
    public static final String SUGAR = "earth_core:sugar";
    public static final String RESONANT_FLUX = "earth_core:resonant_flux";
    public static final String SLAG_OXIDE = "earth_core:slag_oxide";

    private final Map<String, SubstanceSpec> byId = new ConcurrentHashMap<>();

    public SubstanceRegistry() {
        // Real-world solvents, solutes & immiscible fluids
        register(new SubstanceSpec(WATER, "solute.minecraft.water",
                SubstancePhase.LIQUID, MiscibilityGroup.AQUEOUS,
                1000.0D, 273.15D, 373.15D, 0.0D, 0.60D, 0.05D, 0.90D, 1000, 0.25D, 0x3F76E4));
        register(new SubstanceSpec(SALT, "solute.earth_core.salt",
                SubstancePhase.SOLID, MiscibilityGroup.AQUEOUS,
                2160.0D, 1074.0D, 1738.0D, 2.5D, 6.5D, 0.40D, 0.35D, 360, 0.16D, 0xD8EEF5));
        register(new SubstanceSpec(CRUDE_OIL, "solute.earth_core.crude_oil",
                SubstancePhase.LIQUID, MiscibilityGroup.ORGANIC_OIL,
                860.0D, 230.0D, 620.0D, 0.0D, 0.14D, 0.01D, 0.20D, 0, 0.05D, 0x26211D));

        // Real-world metals & alloying elements (single-element vs compound metallurgy baseline)
        register(new SubstanceSpec("earth_core:iron", "substance.earth_core.iron",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                7874.0D, 1811.0D, 3134.0D, 4.0D, 80.4D, 0.85D, 0.75D, 0, 0.0D, 0xB8BEC4));
        register(new SubstanceSpec("earth_core:copper", "substance.earth_core.copper",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                8960.0D, 1357.8D, 2835.0D, 3.0D, 401.0D, 1.35D, 0.85D, 0, 0.0D, 0xD87A56));
        register(new SubstanceSpec("earth_core:gold", "substance.earth_core.gold",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                19300.0D, 1337.3D, 3129.0D, 2.5D, 318.0D, 1.45D, 1.40D, 0, 0.0D, 0xF5C842));
        register(new SubstanceSpec("earth_core:manganese", "substance.earth_core.manganese",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                7210.0D, 1519.0D, 2334.0D, 6.0D, 7.8D, 0.45D, 0.65D, 0, 0.0D, 0x9A8E9E));
        register(new SubstanceSpec("earth_core:carbon", "substance.earth_core.carbon",
                SubstancePhase.POWDER, MiscibilityGroup.MOLTEN_METAL,
                2267.0D, 3823.0D, 4300.0D, 2.2D, 24.0D, 0.30D, 0.50D, 0, 0.0D, 0x2B2B2E));
        register(new SubstanceSpec("earth_core:tin", "substance.earth_core.tin",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                7310.0D, 505.1D, 2875.0D, 1.5D, 66.8D, 0.70D, 0.55D, 0, 0.0D, 0xCFD5DB));
        register(new SubstanceSpec("earth_core:chromium", "substance.earth_core.chromium",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                7190.0D, 2180.0D, 2944.0D, 8.5D, 93.9D, 0.75D, 0.80D, 0, 0.0D, 0xD6E0E8));
        register(new SubstanceSpec("earth_core:zinc", "substance.earth_core.zinc",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                7140.0D, 692.7D, 1180.0D, 2.5D, 116.0D, 0.80D, 0.50D, 0, 0.0D, 0xBAC4CC));

        // Self-consistent Minecraft & fantasy baseline substances
        register(new SubstanceSpec("minecraft:ancient_debris", "substance.minecraft.ancient_debris",
                SubstancePhase.SOLID, MiscibilityGroup.MOLTEN_METAL,
                24500.0D, 3450.0D, 5200.0D, 9.6D, 42.0D, 0.55D, 1.65D, 0, 0.0D, 0x4A3A36));
        register(new SubstanceSpec("minecraft:redstone", "substance.minecraft.redstone",
                SubstancePhase.POWDER, MiscibilityGroup.AQUEOUS,
                3900.0D, 1420.0D, 2400.0D, 3.2D, 18.0D, 1.85D, 1.10D, 180, 0.14D, 0xD42424));
        register(new SubstanceSpec("minecraft:glowstone", "substance.minecraft.glowstone",
                SubstancePhase.POWDER, MiscibilityGroup.AQUEOUS,
                2800.0D, 1680.0D, 2900.0D, 3.0D, 12.0D, 0.90D, 1.35D, 120, 0.12D, 0xF5D26A));
        // Default baseline for spirit_qi so earth_core can reason about it even if queried early;
        // earth_xuanxue may refine or re-register it on mod startup.
        register(new SubstanceSpec(SUGAR, "solute.earth_core.sugar",
                SubstancePhase.POWDER, MiscibilityGroup.AQUEOUS,
                1590.0D, 459.0D, 500.0D, 1.5D, 0.50D, 0.05D, 0.30D, 650, 0.19D, 0xFFF5E6));
        register(new SubstanceSpec(RESONANT_FLUX, "solute.earth_core.resonant_flux",
                SubstancePhase.SOLUTE, MiscibilityGroup.AQUEOUS,
                1040.0D, 260.0D, 420.0D, 0.0D, 2.20D, 2.40D, 2.80D, 900, 0.28D, 0xE85CFF));
        register(new SubstanceSpec(SLAG_OXIDE, "substance.earth_core.slag_oxide",
                SubstancePhase.SOLID, MiscibilityGroup.INERT,
                3200.0D, 1650.0D, 2800.0D, 3.0D, 1.4D, 0.02D, 0.10D, 0, 0.0D, 0x6A6460));
        register(new SubstanceSpec(SPIRIT_QI, "solute.earth_xuanxue.spirit_qi",
                SubstancePhase.SOLUTE, MiscibilityGroup.AQUEOUS,
                980.0D, 270.0D, 385.0D, 0.0D, 1.25D, 0.95D, 2.50D, 1000, 0.30D, 0x3CE8D4));
    }

    public void register(SubstanceSpec spec) {
        if (spec != null && !spec.id().isBlank()) {
            byId.put(spec.id(), spec);
        }
    }

    public Optional<SubstanceSpec> find(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byId.get(id));
    }

    public SubstanceSpec getOrDefaultAqueous(String id) {
        SubstanceSpec found = byId.get(id);
        if (found != null) {
            return found;
        }
        return new SubstanceSpec(
                id,
                "solute." + id.replace(':', '.'),
                SubstancePhase.SOLUTE,
                MiscibilityGroup.AQUEOUS,
                1000.0D,
                273.15D,
                373.15D,
                0.0D,
                0.60D,
                0.10D,
                1.00D,
                1000,
                0.22D,
                0x66D9E8
        );
    }

    public Collection<SubstanceSpec> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    /**
     * Computes a concentration-weighted RGB tint for dissolved solutes.
     */
    public int blendSoluteTintRgb(Map<String, Integer> solutePpm) {
        if (solutePpm == null || solutePpm.isEmpty()) {
            return 0x3F76E4;
        }
        double rSum = 0.0D;
        double gSum = 0.0D;
        double bSum = 0.0D;
        double weightSum = 0.0D;
        for (Map.Entry<String, Integer> entry : solutePpm.entrySet()) {
            int ppm = entry.getValue() == null ? 0 : entry.getValue();
            if (ppm <= 0) {
                continue;
            }
            SubstanceSpec spec = getOrDefaultAqueous(entry.getKey());
            int rgb = spec.tintRgb();
            // Slightly weight visually active solutes (higher saturation) over neutral salt
            double w = SALT.equals(entry.getKey()) ? ppm * 0.25D : ppm;
            rSum += ((rgb >> 16) & 0xFF) * w;
            gSum += ((rgb >> 8) & 0xFF) * w;
            bSum += (rgb & 0xFF) * w;
            weightSum += w;
        }
        if (weightSum <= 0.0D) {
            return 0x3F76E4;
        }
        int r = Math.max(0, Math.min(255, (int) Math.round(rSum / weightSum)));
        int g = Math.max(0, Math.min(255, (int) Math.round(gSum / weightSum)));
        int b = Math.max(0, Math.min(255, (int) Math.round(bSum / weightSum)));
        return (r << 16) | (g << 8) | b;
    }
}
