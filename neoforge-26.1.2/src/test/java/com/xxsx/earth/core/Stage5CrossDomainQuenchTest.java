package com.xxsx.earth.core;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.compat.ThirdPartyCompatSpec;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.forging.ForgingCraftEngine;
import com.xxsx.earth.core.forging.ForgingState;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Stage5CrossDomainQuenchTest {

    private static ForgingState preparedHotBlade() {
        return new ForgingState(
                Map.of("earth_core:iron", 988, "earth_core:carbon", 12),
                1120,
                2, 2, 1,
                false, "none", 0,
                false, 0, 4, 2
        );
    }

    @Test
    void quenchesHotBladeInLiquidAetherHolyWaterAndResonantFlux() {
        ForgingCraftEngine engine = EarthCoreApi.forgingCraft();

        SolutionComposition aetherPool = new SolutionComposition("minecraft:water", Map.of("earth_magic:liquid_aether", 120), 1000, 293);
        ForgingCraftEngine.QuenchOutcome aetherOut = engine.quench(preparedHotBlade(), aetherPool, false);
        assertTrue(aetherOut.hardened());
        assertEquals("liquid_aether", aetherOut.mediumId());
        assertEquals(120_000, aetherOut.absorbedSpiritPpm());
        ForgingState temperedAether = engine.heat(aetherOut.nextState(), 580, 0.8D);
        ForgingCraftEngine.BladeMetrics aetherMetrics = engine.evaluate(temperedAether, EarthCoreApi.substances(), EarthCoreApi.matter());
        assertEquals("aether_forged", aetherMetrics.gradeKey());
        assertTrue(aetherMetrics.qiAffinity() > 1.2F);

        SolutionComposition holyPool = new SolutionComposition("minecraft:water", Map.of("earth_theology:holy_water", 100), 1000, 293);
        ForgingCraftEngine.QuenchOutcome holyOut = engine.quench(preparedHotBlade(), holyPool, false);
        assertTrue(holyOut.hardened());
        assertEquals("holy_water", holyOut.mediumId());
        ForgingState temperedHoly = engine.heat(holyOut.nextState(), 580, 0.8D);
        ForgingCraftEngine.BladeMetrics holyMetrics = engine.evaluate(temperedHoly, EarthCoreApi.substances(), EarthCoreApi.matter());
        assertEquals("sanctified_forged", holyMetrics.gradeKey());
        assertTrue(holyMetrics.toughness() > 6.5F);

        SolutionComposition fluxPool = new SolutionComposition("minecraft:water", Map.of(SubstanceRegistry.RESONANT_FLUX, 90), 1000, 293);
        ForgingCraftEngine.QuenchOutcome fluxOut = engine.quench(preparedHotBlade(), fluxPool, false);
        assertTrue(fluxOut.hardened());
        assertEquals("resonant_flux", fluxOut.mediumId());
        assertTrue(fluxOut.stressAdded() <= 6);
        ForgingState temperedFlux = engine.heat(fluxOut.nextState(), 580, 0.8D);
        ForgingCraftEngine.BladeMetrics fluxMetrics = engine.evaluate(temperedFlux, EarthCoreApi.substances(), EarthCoreApi.matter());
        assertEquals("resonant_forged", fluxMetrics.gradeKey());
        assertTrue(fluxMetrics.qiAffinity() >= aetherMetrics.qiAffinity());
    }

    @Test
    void thirdPartyCompatActiveProfilesSupportsPredicateFiltering() {
        Set<String> loaded = Set.of("waystones", "jei");
        List<ThirdPartyCompatSpec> active = EarthCoreApi.thirdPartyCompat().activeProfiles(loaded::contains);
        assertTrue(active.stream().anyMatch(s -> "waystones".equals(s.targetModId())));
        assertTrue(active.stream().anyMatch(s -> "jei".equals(s.targetModId())));
        assertTrue(EarthCoreApi.thirdPartyCompat().activeProfiles(id -> false).isEmpty());
        assertTrue(EarthCoreApi.thirdPartyCompat().activeProfiles(null).isEmpty());
    }
}
