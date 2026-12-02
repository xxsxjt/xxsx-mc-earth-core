package com.xxsx.earth.core;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.ContextualEnergyInteraction;
import com.xxsx.earth.core.energy.EnergyConservationPolicy;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyInteractionContext;
import com.xxsx.earth.core.energy.EnergyInteractionRegistry;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.core.energy.EnergyTransferService;
import com.xxsx.earth.core.energy.EnergyTypeSpec;
import com.xxsx.earth.core.energy.SimpleEnergyStorage;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.fluid.FluidDiffusionSimulator;
import com.xxsx.earth.core.fluid.FluidWorldAdapter;
import com.xxsx.earth.core.matter.MatterMixtureEngine;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EnergyFrameworkAndHardeningTest {

    @Test
    void heterogeneousEnergyIsolationForbidsDirectFaithToElectricityConversion() {
        EnergyRegistry registry = new EnergyRegistry();
        EnergyInteractionRegistry interactions = new EnergyInteractionRegistry();
        EnergyTransferService transfer = new EnergyTransferService(interactions);

        String faithId = "earth_theology:devotion_faith";
        registry.registerType(new EnergyTypeSpec(
                faithId,
                EnergyDomain.FAITH,
                "Devotion",
                EnergyConservationPolicy.CONCEPTUAL_POOL,
                0xFFD54F,
                "energy.earth_theology.devotion_faith",
                Set.of("supernatural", "devotion")
        ));

        SimpleEnergyStorage altarFaith = new SimpleEnergyStorage(faithId, 1000, 1000, 1000, 500);
        SimpleEnergyStorage copperBattery = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 1000, 1000, 0);

        EnergyTransferResult direct = transfer.transferDirect(altarFaith, copperBattery, 200, false);
        assertFalse(direct.allowed());
        assertEquals("incompatible_energy_type", direct.rejectReason());
        assertEquals(500, altarFaith.stored());
        assertEquals(0, copperBattery.stored());

        EnergyTransferResult genericContextual = transfer.interactContextually(
                altarFaith, copperBattery, 200, EnergyInteractionContext.simple("arbitrary_wire", 1.0D), false);
        assertFalse(genericContextual.allowed());
        assertEquals("no_registered_contextual_interaction", genericContextual.rejectReason());
        assertEquals(500, altarFaith.stored());
        assertEquals(0, copperBattery.stored());
    }

    @Test
    void optInContextualInteractionRequiresConcreteWorldMechanism() {
        EnergyInteractionRegistry interactions = new EnergyInteractionRegistry();
        EnergyTransferService transfer = new EnergyTransferService(interactions);

        String qiId = "earth_xuanxue:heaven_earth_qi";
        interactions.register(new ContextualEnergyInteraction(
                "earth_xuanxue:spirit_flame_boiler_heating",
                qiId,
                EnergyRegistry.THERMAL_HEAT_ID,
                "steam_boiler",
                "energy_interaction.earth_xuanxue.spirit_flame_boiler",
                (consumed, ctx) -> Math.round(consumed * 2.5D * ctx.couplingEfficiency())
        ));

        SimpleEnergyStorage qiPool = new SimpleEnergyStorage(qiId, 500, 500, 500, 200);
        SimpleEnergyStorage boilerHeat = new SimpleEnergyStorage(EnergyRegistry.THERMAL_HEAT_ID, 1000, 1000, 1000, 0);

        EnergyTransferResult wrongCtx = transfer.interactContextually(
                qiPool, boilerHeat, 100, EnergyInteractionContext.simple("bare_wire", 0.8D), false);
        assertFalse(wrongCtx.allowed());
        assertEquals(200, qiPool.stored());
        assertEquals(0, boilerHeat.stored());

        EnergyInteractionContext boilerCtx = EnergyInteractionContext.simple("steam_boiler", 0.8D);
        EnergyTransferResult sim = transfer.interactContextually(qiPool, boilerHeat, 100, boilerCtx, true);
        assertTrue(sim.allowed());
        assertEquals(100, sim.sourceExtracted());
        assertEquals(200, sim.targetInserted());
        assertEquals(200, qiPool.stored());
        assertEquals(0, boilerHeat.stored());

        EnergyTransferResult exec = transfer.interactContextually(qiPool, boilerHeat, 100, boilerCtx, false);
        assertTrue(exec.allowed());
        assertEquals(100, exec.sourceExtracted());
        assertEquals(200, exec.targetInserted());
        assertEquals(100, qiPool.stored());
        assertEquals(200, boilerHeat.stored());
    }

    @Test
    void earthCoreApiExposesOpenEnergySpiAndVanillaAnomalies() {
        assertTrue(EarthCoreApi.energies().findType(EnergyRegistry.THERMAL_HEAT_ID).isPresent());
        assertTrue(EarthCoreApi.energies().findDomain(EnergyDomain.FAITH.id()).isPresent());
        assertTrue(EarthCoreApi.energyInteractions().find(EnergyInteractionRegistry.RESISTIVE_JOULE_HEATING_ID).isPresent());
        assertTrue(EarthCoreApi.vanillaAnomalies().findByBlockId("minecraft:campfire").isPresent());
        assertTrue(EarthCoreApi.vanillaAnomalies().findByBlockId("minecraft:redstone_torch").isPresent());
    }

    @Test
    void unloadedChunkCellsArePreservedWithoutMassLoss() {
        SubstanceRegistry substances = new SubstanceRegistry();
        FluidDiffusionSimulator sim = new FluidDiffusionSimulator(substances);
        sim.inject(0, 64, 0, "earth_xuanxue:spirit_qi", 400_000, 295);

        FluidWorldAdapter unloadedWorld = new FluidWorldAdapter() {
            @Override
            public boolean isPositionLoaded(int x, int y, int z) {
                return false;
            }

            @Override
            public boolean isMiscibleFluid(int x, int y, int z) {
                return false;
            }
        };

        sim.step(unloadedWorld, 16);
        FluidCellMixture cell = sim.get(0, 64, 0);
        assertEquals(400_000, cell.ppmOf("earth_xuanxue:spirit_qi"),
                "Unloaded chunk fluid solutes must never be pruned or lost");
    }

    @Test
    void wholeItemDissolutionPreventsPartialMassLossNearSaturation() {
        SubstanceRegistry substances = new SubstanceRegistry();
        MatterMixtureEngine matter = new MatterMixtureEngine(substances);

        MatterMixtureEngine.DissolutionResult res = matter.computeWholeItemDissolution(
                "earth_core:sugar", 50_000L, 640_000, 1000);
        assertEquals(0, res.dissolvedMicroUnits());
        assertEquals(50_000L, res.remainingSolidMg());
        assertTrue(res.saturated());

        MatterMixtureEngine.DissolutionResult full = matter.computeWholeItemDissolution(
                "earth_core:sugar", 50_000L, 100_000, 1000);
        assertEquals(50_000, full.dissolvedMicroUnits());
        assertEquals(0L, full.remainingSolidMg());
    }
}
