package com.xxsx.earth.core;

import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.fluid.FluidDiffusionSimulator;
import com.xxsx.earth.core.fluid.FluidWorldAdapter;
import com.xxsx.earth.core.matter.MatterMixture;
import com.xxsx.earth.core.matter.MatterMixtureEngine;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorldFluidAndMatterEngineTest {

    @Test
    void enclosedTenBlockPondConservesExactMassAndSleepsAtEquilibrium() {
        SubstanceRegistry reg = new SubstanceRegistry();
        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(reg);
        // 10-block linear pond: x in [0..9], y=62, z=0
        FluidWorldAdapter pond = (x, y, z) -> y == 62 && z == 0 && x >= 0 && x < 10;

        sim.inject(0, 62, 0, SubstanceRegistry.SPIRIT_QI, FluidCellMixture.MAX_PPM, 295);
        assertEquals(1_000_000L, sim.totalSolutePpm(SubstanceRegistry.SPIRIT_QI));

        for (int step = 0; step < 600; step++) {
            sim.step(pond, 128);
            assertEquals(1_000_000L, sim.totalSolutePpm(SubstanceRegistry.SPIRIT_QI),
                    "Solute mass must be strictly conserved at step " + step);
        }

        // Every block converges cleanly near 100,000 ppm (10.0%) and goes dormant
        for (int x = 0; x < 10; x++) {
            int ppm = sim.get(x, 62, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
            assertTrue(ppm >= 95_000 && ppm <= 105_000,
                    "Expected ~100,000 ppm at x=" + x + ", got " + ppm);
        }
        assertEquals(0, sim.activeCount(), "Settled pond should sleep with 0 active cells");
    }

    @Test
    void damBreachWakesDormantPondAndEquilibratesAcrossExpandedLake() {
        SubstanceRegistry reg = new SubstanceRegistry();
        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(reg);
        AtomicBoolean breached = new AtomicBoolean(false);
        FluidWorldAdapter lake = (x, y, z) -> y == 62 && z == 0 && x >= 0 && x < (breached.get() ? 20 : 10);

        sim.inject(0, 62, 0, SubstanceRegistry.SPIRIT_QI, FluidCellMixture.MAX_PPM, 295);
        for (int i = 0; i < 600; i++) {
            sim.step(lake, 128);
        }
        assertEquals(0, sim.activeCount());

        // Break the dam at x=10 and notify neighbors
        breached.set(true);
        sim.wakeNeighbors(10, 62, 0);
        assertTrue(sim.activeCount() > 0, "Dam breach must wake adjacent dormant fluid cells");

        for (int i = 0; i < 1500; i++) {
            sim.step(lake, 128);
            assertEquals(1_000_000L, sim.totalSolutePpm(SubstanceRegistry.SPIRIT_QI));
        }

        for (int x = 0; x < 20; x++) {
            int ppm = sim.get(x, 62, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
            assertTrue(ppm >= 44_000 && ppm <= 56_000,
                    "Expected ~50,000 ppm after dam breach at x=" + x + ", got " + ppm);
        }
    }

    @Test
    void pouringBucketIntoOpenOceanDiffusesSmoothlyIn3DAndDissipatesCleanly() {
        SubstanceRegistry reg = new SubstanceRegistry();
        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(reg);
        // Large 3D open ocean: x in [-16..16], y in [54..62], z in [-16..16]
        FluidWorldAdapter ocean = (x, y, z) ->
                x >= -16 && x <= 16 && z >= -16 && z <= 16 && y >= 54 && y <= 62;

        sim.inject(0, 62, 0, SubstanceRegistry.SPIRIT_QI, FluidCellMixture.MAX_PPM, 295);

        // Early phase: smooth outward & downward concentration gradient (no stuck 4-block cap)
        for (int i = 0; i < 12; i++) {
            sim.step(ocean, 256);
        }
        int center = sim.get(0, 62, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        int ring1 = sim.get(1, 62, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        int ring2 = sim.get(2, 62, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        int below = sim.get(0, 61, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);

        assertTrue(center < FluidCellMixture.MAX_PPM && center > ring1,
                "Center should drop smoothly while staying above ring1: center=" + center + " ring1=" + ring1);
        assertTrue(ring1 > ring2 && ring2 > 0,
                "Plume must spread continuously beyond 1 block: ring1=" + ring1 + " ring2=" + ring2);
        assertTrue(below > 0, "Plume must diffuse vertically into deeper ocean water: below=" + below);
        assertTrue(sim.cellCount() > 12, "Open ocean plume should span many 3D cells, got " + sim.cellCount());

        // Long-term dissipation: once diluted below 0.15% everywhere, dissolves cleanly back to seawater
        for (int i = 0; i < 400; i++) {
            sim.step(ocean, 512);
        }
        assertEquals(0, sim.cellCount(),
                "Open ocean plume should cleanly dissolve once diluted below 0.15%, remaining cells=" + sim.cellCount());
        assertEquals(0, sim.activeCount());
    }

    @Test
    void flowingRiverCarriesSolutePlumeDownstream() {
        SubstanceRegistry reg = new SubstanceRegistry();
        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(reg);
        FluidWorldAdapter river = new FluidWorldAdapter() {
            @Override
            public boolean isMiscibleFluid(int x, int y, int z) {
                return y == 62 && z == 0 && x >= -10 && x <= 10;
            }

            @Override
            public double flowBias(int x, int y, int z, int dx, int dy, int dz) {
                if (dx > 0) return 1.80D; // downstream (+X)
                if (dx < 0) return 0.40D; // upstream (-X)
                return 1.0D;
            }
        };

        sim.inject(0, 62, 0, SubstanceRegistry.SPIRIT_QI, FluidCellMixture.MAX_PPM, 295);
        for (int i = 0; i < 20; i++) {
            sim.step(river, 128);
        }

        int downstream = sim.get(2, 62, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        int upstream = sim.get(-2, 62, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        assertTrue(downstream > upstream * 1.5,
                "Flowing river must push plume downstream: downstream=" + downstream + " upstream=" + upstream);
        assertEquals(1_000_000L, sim.totalSolutePpm(SubstanceRegistry.SPIRIT_QI));
    }

    @Test
    void multipleSolutesCoexistWithDensityBiasAndMassConservingExtraction() {
        SubstanceRegistry reg = new SubstanceRegistry();
        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(reg);
        FluidWorldAdapter column = (x, y, z) -> x == 0 && z == 0 && y >= 55 && y <= 65;

        // Inject buoyant spirit_qi (980 kg/m3) and dense salt (2160 kg/m3) at center y=60
        sim.inject(0, 60, 0, SubstanceRegistry.SPIRIT_QI, 600_000, 295);
        sim.inject(0, 60, 0, SubstanceRegistry.SALT, 300_000, 293);

        for (int i = 0; i < 6; i++) {
            sim.step(column, 64);
        }

        int qiUp = sim.get(0, 61, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        int qiDown = sim.get(0, 59, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        int saltUp = sim.get(0, 61, 0).ppmOf(SubstanceRegistry.SALT);
        int saltDown = sim.get(0, 59, 0).ppmOf(SubstanceRegistry.SALT);

        assertTrue(qiUp > qiDown, "Buoyant spirit_qi should spread slightly faster upward: up=" + qiUp + " down=" + qiDown);
        assertTrue(saltDown > saltUp, "Dense salt should settle slightly faster downward: down=" + saltDown + " up=" + saltUp);

        // Verify mass-conserving bottle extraction (1/3 volume)
        int before = sim.get(0, 60, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        FluidCellMixture extracted = sim.extractFraction(0, 60, 0, 1.0D / 3.0D);
        int after = sim.get(0, 60, 0).ppmOf(SubstanceRegistry.SPIRIT_QI);
        assertEquals(before, extracted.ppmOf(SubstanceRegistry.SPIRIT_QI) + after,
                "Bottle extraction must conserve solute mass with zero duplication");
    }

    @Test
    void unifiedMatterEngineComputesAlloysNetheriteFluxAndSolubilityCaps() {
        SubstanceRegistry reg = new SubstanceRegistry();
        MatterMixtureEngine engine = new MatterMixtureEngine(reg);

        MatterMixture pureIron = MatterMixture.single("earth_core:iron", SubstancePhase.MOLTEN, 970_000L, 1900);
        MatterMixture carbon = MatterMixture.single("earth_core:carbon", SubstancePhase.POWDER, 10_000L, 300);
        MatterMixture manganese = MatterMixture.single("earth_core:manganese", SubstancePhase.SOLID, 20_000L, 300);

        MatterMixture alloy = engine.blend(engine.blend(pureIron, carbon, SubstancePhase.MOLTEN), manganese, SubstancePhase.MOLTEN);
        assertEquals(1_000_000L, alloy.totalMassMg());

        MatterMixtureEngine.DerivedProperties ironProps = engine.deriveProperties(pureIron);
        MatterMixtureEngine.DerivedProperties steelProps = engine.deriveProperties(alloy);
        assertTrue(steelProps.mohsHardness() > ironProps.mohsHardness() + 1.5D,
                "Fe+C+Mn steel must be significantly harder than pure iron");
        assertTrue(steelProps.effectiveMeltingPointK() < ironProps.effectiveMeltingPointK(),
                "Carbon steel should melt lower than pure iron");

        // Netherite: Ancient Debris + Gold lowers effective melting point & boosts Qi affinity
        MatterMixture pureDebris = MatterMixture.single("minecraft:ancient_debris", SubstancePhase.SOLID, 500_000L, 300);
        MatterMixture gold = MatterMixture.single("earth_core:gold", SubstancePhase.SOLID, 500_000L, 300);
        MatterMixture netherite = engine.blend(pureDebris, gold, SubstancePhase.MOLTEN);
        MatterMixtureEngine.DerivedProperties debrisProps = engine.deriveProperties(pureDebris);
        MatterMixtureEngine.DerivedProperties netheriteProps = engine.deriveProperties(netherite);
        assertTrue(netheriteProps.effectiveMeltingPointK() < debrisProps.effectiveMeltingPointK());
        assertTrue(netheriteProps.qiAffinity() > debrisProps.qiAffinity());

        // Salt dissolution saturates at 360 permille (360,000 ppm)
        MatterMixtureEngine.DissolutionResult res = engine.computeDissolution(SubstanceRegistry.SALT, 500_000L, 35_000, 1000);
        assertEquals(325_000, res.dissolvedMicroUnits());
        assertEquals(175_000L, res.remainingSolidMg());
        assertTrue(res.saturated());
    }
}
