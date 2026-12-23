package com.xxsx.earth.core;

import static org.junit.jupiter.api.Assertions.*;

import com.xxsx.earth.core.energy.ContextualEnergyInteraction;
import com.xxsx.earth.core.energy.EnergyInteractionContext;
import com.xxsx.earth.core.energy.EnergyInteractionRegistry;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyStorage;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.core.energy.EnergyTransferService;
import com.xxsx.earth.core.energy.SimpleEnergyStorage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * v0.7.7 regression tests ensuring {@link EnergyTransferService#transferDirect} and
 * {@link EnergyTransferService#interactContextually} explicitly enforce {@link EnergyStorage#canExtract()}
 * and {@link EnergyStorage#canInsert()} before invoking extract/insert, while keeping normal transfers intact.
 */
final class CoreV077EnergyTransferTest {

    private static Path moduleRoot() {
        Path p = Path.of("").toAbsolutePath();
        return Files.exists(p.resolve("src/main/java")) ? p : p.resolve("neoforge-26.1.2");
    }

    /**
     * Deliberately permissive extract/insert implementation whose capability flags can be toggled
     * independently, proving EnergyTransferService checks canExtract()/canInsert() before calling them.
     */
    private static final class GuardedStorage implements EnergyStorage {
        private final String energyTypeId;
        private final boolean allowInsert;
        private final boolean allowExtract;
        private final long capacity;
        private long stored;
        int insertCalls;
        int extractCalls;

        GuardedStorage(String energyTypeId, boolean allowInsert, boolean allowExtract, long capacity, long stored) {
            this.energyTypeId = energyTypeId;
            this.allowInsert = allowInsert;
            this.allowExtract = allowExtract;
            this.capacity = capacity;
            this.stored = stored;
        }

        @Override public String energyTypeId() { return energyTypeId; }
        @Override public long stored() { return stored; }
        @Override public long capacity() { return capacity; }
        @Override public boolean canInsert() { return allowInsert; }
        @Override public boolean canExtract() { return allowExtract; }

        @Override
        public long insert(long maxAmount, boolean simulate) {
            insertCalls++;
            long accepted = Math.min(maxAmount, capacity - stored);
            if (!simulate) stored += accepted;
            return accepted;
        }

        @Override
        public long extract(long maxAmount, boolean simulate) {
            extractCalls++;
            long taken = Math.min(maxAmount, stored);
            if (!simulate) stored -= taken;
            return taken;
        }
    }

    @Test
    void transferDirectRejectsNonExtractableSourceBeforeCallingExtract() {
        EnergyTransferService svc = new EnergyTransferService(new EnergyInteractionRegistry());
        GuardedStorage consumerSrc = new GuardedStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, true, false, 1000, 500);
        GuardedStorage consumerDst = new GuardedStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, true, false, 1000, 0);

        EnergyTransferResult sim = svc.transferDirect(consumerSrc, consumerDst, 200, true);
        assertFalse(sim.allowed());
        assertEquals("source_cannot_extract", sim.rejectReason());
        assertEquals(0L, sim.sourceExtracted());
        assertEquals(0L, sim.targetInserted());

        EnergyTransferResult exec = svc.transferDirect(consumerSrc, consumerDst, 200, false);
        assertFalse(exec.allowed());
        assertEquals("source_cannot_extract", exec.rejectReason());
        assertEquals(0, consumerSrc.extractCalls, "extract() must not be invoked when canExtract() is false");
        assertEquals(0, consumerDst.insertCalls, "insert() must not be invoked when source cannot extract");
        assertEquals(500L, consumerSrc.stored());
        assertEquals(0L, consumerDst.stored());

        // SimpleEnergyStorage with maxExtract=0 also cleanly rejects
        SimpleEnergyStorage simpleNonExtract = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 1000, 0, 400);
        SimpleEnergyStorage simpleDst = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 1000, 0, 0);
        EnergyTransferResult simpleRes = svc.transferDirect(simpleNonExtract, simpleDst, 100, false);
        assertFalse(simpleRes.allowed());
        assertEquals("source_cannot_extract", simpleRes.rejectReason());
        assertEquals(400L, simpleNonExtract.stored());
    }

    @Test
    void transferDirectRejectsNonInsertableTargetBeforeCallingExtractOrInsert() {
        EnergyTransferService svc = new EnergyTransferService(new EnergyInteractionRegistry());
        GuardedStorage genSrc = new GuardedStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, false, true, 1000, 500);
        GuardedStorage genDst = new GuardedStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, false, true, 1000, 100);

        EnergyTransferResult sim = svc.transferDirect(genSrc, genDst, 200, true);
        assertFalse(sim.allowed());
        assertEquals("target_cannot_insert", sim.rejectReason());

        EnergyTransferResult exec = svc.transferDirect(genSrc, genDst, 200, false);
        assertFalse(exec.allowed());
        assertEquals("target_cannot_insert", exec.rejectReason());
        assertEquals(0, genSrc.extractCalls, "extract() must not be invoked when target cannot insert");
        assertEquals(0, genDst.insertCalls, "insert() must not be invoked when canInsert() is false");
        assertEquals(500L, genSrc.stored());
        assertEquals(100L, genDst.stored());

        // SimpleEnergyStorage with maxInsert=0 also cleanly rejects
        SimpleEnergyStorage simpleSrc = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 0, 1000, 400);
        SimpleEnergyStorage simpleGenDst = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 0, 1000, 0);
        EnergyTransferResult simpleRes = svc.transferDirect(simpleSrc, simpleGenDst, 100, false);
        assertFalse(simpleRes.allowed());
        assertEquals("target_cannot_insert", simpleRes.rejectReason());
        assertEquals(400L, simpleSrc.stored());
    }

    @Test
    void transferDirectAllowsNormalGeneratorToCableToConsumerFlow() {
        EnergyTransferService svc = new EnergyTransferService(new EnergyInteractionRegistry());
        SimpleEnergyStorage generator = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 0, 500, 600);
        SimpleEnergyStorage cable = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 500, 500, 0);
        SimpleEnergyStorage consumer = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 500, 0, 0);

        EnergyTransferResult sim1 = svc.transferDirect(generator, cable, 250, true);
        assertTrue(sim1.allowed());
        assertEquals(250L, sim1.targetInserted());
        assertEquals(600L, generator.stored());

        EnergyTransferResult leg1 = svc.transferDirect(generator, cable, 250, false);
        assertTrue(leg1.allowed());
        assertEquals(250L, leg1.sourceExtracted());
        assertEquals(250L, leg1.targetInserted());
        assertEquals(350L, generator.stored());
        assertEquals(250L, cable.stored());

        EnergyTransferResult leg2 = svc.transferDirect(cable, consumer, 200, false);
        assertTrue(leg2.allowed());
        assertEquals(200L, leg2.targetInserted());
        assertEquals(50L, cable.stored());
        assertEquals(200L, consumer.stored());
    }

    @Test
    void interactContextuallyRejectsNonExtractableSourceAndNonInsertableTarget() {
        EnergyInteractionRegistry interactions = new EnergyInteractionRegistry();
        interactions.register(new ContextualEnergyInteraction(
                "earth_core:test_thermoelectric",
                EnergyRegistry.THERMAL_HEAT_ID,
                EnergyRegistry.ELECTRICAL_CHARGE_ID,
                "thermoelectric_coupler",
                "energy_interaction.test.thermoelectric",
                (consumed, ctx) -> Math.round(consumed * 0.5D * ctx.couplingEfficiency())
        ));
        EnergyTransferService svc = new EnergyTransferService(interactions);
        EnergyInteractionContext ctx = EnergyInteractionContext.simple("thermoelectric_coupler", 1.0D);

        // 1) Source canExtract == false
        GuardedStorage lockedHeat = new GuardedStorage(EnergyRegistry.THERMAL_HEAT_ID, true, false, 1000, 400);
        GuardedStorage validElec = new GuardedStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, true, false, 1000, 0);
        EnergyTransferResult r1 = svc.interactContextually(lockedHeat, validElec, 100, ctx, false);
        assertFalse(r1.allowed());
        assertEquals("source_cannot_extract", r1.rejectReason());
        assertEquals(0, lockedHeat.extractCalls);
        assertEquals(0, validElec.insertCalls);

        // 2) Target canInsert == false
        GuardedStorage validHeat = new GuardedStorage(EnergyRegistry.THERMAL_HEAT_ID, false, true, 1000, 400);
        GuardedStorage genElec = new GuardedStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, false, true, 1000, 0);
        EnergyTransferResult r2 = svc.interactContextually(validHeat, genElec, 100, ctx, false);
        assertFalse(r2.allowed());
        assertEquals("target_cannot_insert", r2.rejectReason());
        assertEquals(0, validHeat.extractCalls);
        assertEquals(0, genElec.insertCalls);
    }

    @Test
    void interactContextuallyAllowsNormalGeneratorToConsumerCrossDomainFlow() {
        EnergyInteractionRegistry interactions = new EnergyInteractionRegistry();
        interactions.register(new ContextualEnergyInteraction(
                "earth_core:test_thermoelectric",
                EnergyRegistry.THERMAL_HEAT_ID,
                EnergyRegistry.ELECTRICAL_CHARGE_ID,
                "thermoelectric_coupler",
                "energy_interaction.test.thermoelectric",
                (consumed, ctx) -> Math.round(consumed * 0.5D * ctx.couplingEfficiency())
        ));
        EnergyTransferService svc = new EnergyTransferService(interactions);
        EnergyInteractionContext ctx = EnergyInteractionContext.simple("thermoelectric_coupler", 1.0D);

        SimpleEnergyStorage heatGen = new SimpleEnergyStorage(EnergyRegistry.THERMAL_HEAT_ID, 1000, 0, 500, 400);
        SimpleEnergyStorage elecConsumer = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 500, 0, 0);

        EnergyTransferResult sim = svc.interactContextually(heatGen, elecConsumer, 200, ctx, true);
        assertTrue(sim.allowed());
        assertEquals(200L, sim.sourceExtracted());
        assertEquals(100L, sim.targetInserted());
        assertEquals(400L, heatGen.stored());
        assertEquals(0L, elecConsumer.stored());

        EnergyTransferResult exec = svc.interactContextually(heatGen, elecConsumer, 200, ctx, false);
        assertTrue(exec.allowed());
        assertEquals(200L, exec.sourceExtracted());
        assertEquals(100L, exec.targetInserted());
        assertEquals(200L, heatGen.stored());
        assertEquals(100L, elecConsumer.stored());
    }

    @Test
    void versionSyncedTo077AcrossBuildEarthCoreAndModsToml() throws IOException {
        assertEquals("0.7.7", EarthCore.VERSION);
        String gradle = Files.readString(moduleRoot().resolve("build.gradle"), StandardCharsets.UTF_8);
        String toml = Files.readString(
                moduleRoot().resolve("src/main/resources/META-INF/neoforge.mods.toml"),
                StandardCharsets.UTF_8);
        assertTrue(gradle.contains("version = '0.7.7'"));
        assertTrue(toml.contains("version=\"0.7.7\""));
    }
}
