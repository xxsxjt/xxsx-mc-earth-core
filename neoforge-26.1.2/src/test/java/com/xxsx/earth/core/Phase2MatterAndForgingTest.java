package com.xxsx.earth.core;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.fluid.FluidDiffusionSimulator;
import com.xxsx.earth.core.fluid.FluidReactionRegistry;
import com.xxsx.earth.core.fluid.FluidWorldAdapter;
import com.xxsx.earth.core.forging.ForgingCraftEngine;
import com.xxsx.earth.core.forging.ForgingState;
import com.xxsx.earth.core.forging.StrikeZone;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixture;
import com.xxsx.earth.core.matter.MatterMixtureEngine;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class Phase2MatterAndForgingTest {

    @Test
    void crudeOilRisesToWaterSurfaceAndSpreadsAsSlickWithoutSinking() {
        SubstanceRegistry registry = new SubstanceRegistry();
        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(registry);

        // 5x1 horizontal pool, depth y=0..2 (y=2 is surface)
        FluidWorldAdapter tank = new FluidWorldAdapter() {
            @Override
            public boolean isMiscibleFluid(int x, int y, int z) {
                return x >= 0 && x <= 4 && y >= 0 && y <= 2 && z == 0;
            }

            @Override
            public double flowBias(int x, int y, int z, int dx, int dy, int dz) {
                return 1.0D;
            }
        };

        // Inject crude oil at bottom cell (x=2, y=0, z=0)
        sim.inject(2, 0, 0, SubstanceRegistry.CRUDE_OIL, 600_000, 293);
        long initialTotal = sim.totalSolutePpm(SubstanceRegistry.CRUDE_OIL);

        for (int i = 0; i < 60; i++) {
            sim.step(tank, 128);
        }

        long surfaceSum = 0L;
        long deepSum = 0L;
        for (int x = 0; x <= 4; x++) {
            surfaceSum += sim.get(x, 2, 0).ppmOf(SubstanceRegistry.CRUDE_OIL);
            deepSum += sim.get(x, 1, 0).ppmOf(SubstanceRegistry.CRUDE_OIL);
            deepSum += sim.get(x, 0, 0).ppmOf(SubstanceRegistry.CRUDE_OIL);
        }

        // Exact mass conservation (since pool is bounded and cells stay well above 1500 ppm)
        assertEquals(initialTotal, surfaceSum + deepSum, "Oil mass must be strictly conserved");
        // All oil must float to the top y=2 layer without sinking back down
        assertEquals(initialTotal, surfaceSum, "All buoyant crude oil must rise to the water surface layer");
        assertEquals(0L, deepSum, "Crude oil must not sink back into deep water layers");
        // Horizontal surface slick spreading across surface cells
        assertTrue(sim.get(1, 2, 0).ppmOf(SubstanceRegistry.CRUDE_OIL) > 20_000,
                "Surface oil should spread horizontally into neighboring surface cells");
        assertTrue(sim.get(3, 2, 0).ppmOf(SubstanceRegistry.CRUDE_OIL) > 20_000,
                "Surface oil should spread symmetrically on the surface");
    }

    @Test
    void redstoneAndSpiritQiReactExothermicallyIntoResonantFlux() {
        FluidReactionRegistry reactions = new FluidReactionRegistry();
        FluidCellMixture cell = new FluidCellMixture(Map.of(
                "minecraft:redstone", 120_000,
                SubstanceRegistry.SPIRIT_QI, 150_000
        ), 293);

        Optional<FluidReactionRegistry.ReactionOutcome> outOpt = reactions.evaluateCell(cell, Map.of());
        assertTrue(outOpt.isPresent(), "Redstone + Spirit Qi above thresholds must trigger resonant reaction");
        FluidReactionRegistry.ReactionOutcome out = outOpt.get();
        assertEquals("earth_core:redstone_qi_resonance", out.rule().id());
        assertTrue(out.nextCell().ppmOf(SubstanceRegistry.RESONANT_FLUX) > 0, "Must yield earth_core:resonant_flux");
        assertTrue(out.nextCell().ppmOf("minecraft:redstone") < 120_000, "Must consume redstone reactant");
        assertTrue(out.nextCell().ppmOf(SubstanceRegistry.SPIRIT_QI) < 150_000, "Must consume spirit_qi reactant");
        assertTrue(out.nextCell().temperatureK() > 293, "Exothermic reaction must warm the water cell");
    }

    @Test
    void itemSubstanceRegistryDistinguishesNativeGoldVsOxideRawIronAndSolublePowders() {
        ItemSubstanceRegistry items = EarthCoreApi.itemSubstances();
        MatterMixtureEngine matter = EarthCoreApi.matter();

        var gold = items.find("minecraft:gold_ingot").orElseThrow();
        var rawIron = items.find("minecraft:raw_iron").orElseThrow();
        var redstone = items.find("minecraft:redstone").orElseThrow();

        // Native gold has no oxide slag; raw iron carries oxide slag
        assertEquals(0L, gold.composition().componentMg().getOrDefault(SubstanceRegistry.SLAG_OXIDE, 0L));
        assertTrue(rawIron.composition().componentMg().getOrDefault(SubstanceRegistry.SLAG_OXIDE, 0L) > 0L,
                "Raw iron ore must carry oxide slag distinguishing compound ore from native gold");

        // Redstone is water-soluble and obeys saturation ceiling
        assertTrue(redstone.isWaterSoluble());
        MatterMixtureEngine.DissolutionResult first = matter.computeDissolution(
                redstone.primarySoluteId(), redstone.dissolvePpmPerItem(), 0, 1000);
        assertTrue(first.dissolvedMicroUnits() > 0);
        MatterMixtureEngine.DissolutionResult atCeiling = matter.computeDissolution(
                redstone.primarySoluteId(), redstone.dissolvePpmPerItem(), 200_000, 1000);
        assertEquals(0, atCeiling.dissolvedMicroUnits(), "Must stop dissolving once solubility ceiling is reached");
        assertTrue(atCeiling.saturated());
    }

    @Test
    void fullFreeformForgingLifecycleWithAlloyFoldingZoneStrikesSpiritQuenchAndTempering() {
        SubstanceRegistry substances = EarthCoreApi.substances();
        MatterMixtureEngine matter = EarthCoreApi.matter();
        ForgingCraftEngine engine = EarthCoreApi.forgingCraft();

        // Start with an iron ingot blank
        ForgingState st = ForgingState.ofAlloy(EarthCoreApi.itemSubstances().defaultPermilleFor("minecraft:iron_ingot"));
        // Heat over forge/lava until forging-hot
        for (int i = 0; i < 6; i++) {
            st = engine.heat(st, 1380, 0.35D);
        }
        assertTrue(st.isHotForForging(), "Blank should reach forging temperature");

        // Fold in carbon (charcoal) and manganese (manganite) to craft high-grade manganese steel
        var foldCarbon = engine.foldAdditive(st, MatterMixture.single("earth_core:carbon", SubstancePhase.POWDER, 100_000L, 293), 25);
        assertTrue(foldCarbon.accepted());
        st = foldCarbon.nextState();

        var foldMn = engine.foldAdditive(st, MatterMixture.single("earth_core:manganese", SubstancePhase.SOLID, 100_000L, 293), 40);
        assertTrue(foldMn.accepted());
        st = foldMn.nextState();
        assertTrue(st.alloyPermille().getOrDefault("earth_core:manganese", 0) > 10);

        // Balanced hot zone hammering across Spine, Edge, and Tip
        for (int i = 0; i < 4; i++) {
            st = engine.heat(st, 1380, 0.25D);
            var s1 = engine.strike(st, StrikeZone.SPINE);
            assertFalse(s1.coldWorked());
            assertFalse(s1.crackedUntempered());
            st = s1.nextState();

            var s2 = engine.strike(st, StrikeZone.EDGE);
            st = s2.nextState();

            var s3 = engine.strike(st, StrikeZone.TIP);
            st = s3.nextState();
        }

        // Bring up to quench temperature and quench in rich 65% Spirit Spring water
        st = engine.heat(st, 1380, 0.60D);
        assertTrue(st.isHotForQuench());

        SolutionComposition spiritSpring = new SolutionComposition(
                SubstanceRegistry.WATER, Map.of(SubstanceRegistry.SPIRIT_QI, 650), 1000, 293);
        var quench = engine.quench(st, spiritSpring, false);
        assertTrue(quench.hardened());
        assertEquals("spirit_spring", quench.mediumId());
        assertTrue(quench.absorbedSpiritPpm() > 100_000, "Must absorb Spirit Qi from world Spirit Spring");
        st = quench.nextState();
        assertTrue(st.quenched());
        assertFalse(st.tempered());

        // Verify striking untempered quenched blade spikes structural stress (crack danger!)
        var riskyStrike = engine.strike(st, StrikeZone.EDGE);
        assertTrue(riskyStrike.crackedUntempered(), "Hammering quenched untempered blade must trigger crack warning");
        assertTrue(riskyStrike.nextState().structuralStress() > st.structuralStress() + 10);

        // Now temper the uncracked quenched blade gently over campfire (~550 K)
        ForgingState tempered = engine.heat(st, 780, 0.45D);
        assertTrue(tempered.tempered(), "Gentle reheat into tempering band must temper the blade");
        assertTrue(tempered.structuralStress() < st.structuralStress(), "Tempering must relieve internal stress");

        // Evaluate final metrics
        ForgingCraftEngine.BladeMetrics metrics = engine.evaluate(tempered, substances, matter);
        assertFalse(metrics.hasDefectWarning(), "Properly forged & tempered blade should have no defect warning");
        assertTrue(metrics.attackBonus() >= 2.0F, "Fine/masterwork forged steel should grant strong attack bonus");
        assertTrue(metrics.qiAffinity() >= 1.35F, "Spirit Spring quench should significantly boost Qi affinity");
        assertEquals("spirit_forged", metrics.gradeKey(),
                "Balanced alloy + strikes + Spirit Spring quench + temper should achieve spirit_forged grade");
    }
}
