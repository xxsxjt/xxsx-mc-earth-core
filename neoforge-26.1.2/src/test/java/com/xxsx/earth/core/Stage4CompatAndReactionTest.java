package com.xxsx.earth.core;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.compat.PantheonRelationSpec;
import com.xxsx.earth.core.compat.ThirdPartyCompatSpec;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.fluid.FluidReactionRegistry;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class Stage4CompatAndReactionTest {
    @Test
    void thirdPartyCompatAndPantheonRegistriesAreOpenAndQuerySafe() {
        assertTrue(EarthCoreApi.thirdPartyCompat().find("earth_core:compat_waystones").isPresent());
        assertTrue(EarthCoreApi.thirdPartyCompat().find("earth_core:compat_jei").isPresent());

        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                "test:aether_probe",
                "aether",
                "earth_theology",
                "faith",
                "compat.test.aether",
                Set.of("valkyrie_devotion")
        ));
        assertEquals(1, EarthCoreApi.thirdPartyCompat().findByTargetMod("aether").size());
        assertFalse(EarthCoreApi.thirdPartyCompat().isTargetActive("aether"));

        PantheonRelationSpec rel = EarthCoreApi.pantheons().register(new PantheonRelationSpec(
                "test:dao_ortho",
                "earth_theology:orthodox_sanctum",
                "earth_xuanxue:heavenly_dao",
                PantheonRelationSpec.RelationType.TENSION,
                "ecumenical_concord_rite",
                0.75D,
                Set.of("cross_mod", "mythology")
        ));
        assertTrue(rel.canReconcileWith("ecumenical_concord_rite"));
        assertFalse(rel.canReconcileWith("forced_conversion"));
        assertFalse(EarthCoreApi.pantheons().findBetween("earth_xuanxue:heavenly_dao", "earth_theology:orthodox_sanctum").isEmpty());
    }

    @Test
    void crossDomainFluidReactionsWorkConservatively() {
        FluidCellMixture aetherQi = new FluidCellMixture(
                Map.of("earth_magic:liquid_aether", 40_000, SubstanceRegistry.SPIRIT_QI, 40_000),
                300
        );
        Optional<FluidReactionRegistry.ReactionOutcome> outcome = EarthCoreApi.reactions().evaluateCell(aetherQi, Map.of());
        assertTrue(outcome.isPresent());
        assertEquals("earth_core:aether_qi_harmonic", outcome.get().rule().id());
        assertEquals(294, outcome.get().nextCell().temperatureK());
        assertTrue(outcome.get().nextCell().ppmOf(SubstanceRegistry.RESONANT_FLUX) > 0);

        FluidCellMixture holyRedstone = new FluidCellMixture(
                Map.of("earth_theology:holy_water", 30_000, "minecraft:redstone", 30_000),
                293
        );
        Optional<FluidReactionRegistry.ReactionOutcome> purified = EarthCoreApi.reactions().evaluateCell(holyRedstone, Map.of());
        assertTrue(purified.isPresent());
        assertEquals("earth_core:holy_redstone_purification", purified.get().rule().id());
        assertEquals(12_000, purified.get().nextCell().ppmOf("minecraft:redstone"));
        assertEquals(297, purified.get().nextCell().temperatureK());
    }
}
