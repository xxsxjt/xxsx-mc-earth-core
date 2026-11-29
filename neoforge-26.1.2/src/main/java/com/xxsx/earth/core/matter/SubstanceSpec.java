package com.xxsx.earth.core.matter;

/**
 * Unified physical and supernatural baseline descriptor for any substance in the Earth Series.
 * Real-world elements/compounds (iron, gold, salt, water, oil) and Minecraft/fantasy substances
 * (ancient_debris, redstone, spirit_qi) share the exact same property schema so mixing, diffusion,
 * metallurgy, and cross-mod interop operate without fragmented special cases.
 */
public record SubstanceSpec(
        String id,
        String displayNameKey,
        SubstancePhase defaultPhase,
        MiscibilityGroup miscibilityGroup,
        double densityKgM3,
        double meltingPointK,
        double boilingPointK,
        double mohsHardness,
        double thermalConductivityWmK,
        double electricalConductivity,
        double qiAffinity,
        int waterSolubilityPermille,
        double diffusivityCoeff,
        int tintRgb
) {
    public SubstanceSpec {
        id = (id == null || id.isBlank()) ? "earth_core:unknown" : id.trim();
        displayNameKey = (displayNameKey == null || displayNameKey.isBlank())
                ? "solute." + id.replace(':', '.')
                : displayNameKey.trim();
        defaultPhase = defaultPhase == null ? SubstancePhase.SOLID : defaultPhase;
        miscibilityGroup = miscibilityGroup == null ? MiscibilityGroup.INERT : miscibilityGroup;
        densityKgM3 = Math.max(0.1D, densityKgM3);
        meltingPointK = Math.max(1.0D, meltingPointK);
        boilingPointK = Math.max(meltingPointK, boilingPointK);
        mohsHardness = Math.max(0.0D, mohsHardness);
        thermalConductivityWmK = Math.max(0.0D, thermalConductivityWmK);
        electricalConductivity = Math.max(0.0D, electricalConductivity);
        qiAffinity = Math.max(0.0D, qiAffinity);
        waterSolubilityPermille = Math.max(0, Math.min(1000, waterSolubilityPermille));
        diffusivityCoeff = Math.max(0.0D, Math.min(1.0D, diffusivityCoeff));
        tintRgb = tintRgb & 0xFFFFFF;
    }

    public boolean isWaterMiscible() {
        return miscibilityGroup == MiscibilityGroup.AQUEOUS && waterSolubilityPermille > 0;
    }
}
