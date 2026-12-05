package com.xxsx.earth.core.engineering;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thin-core SPI allowing engineering, forging, physics, and supernatural disciplines to share
 * boiler heat sources and kinetic/electromechanical load specs without hard coupling.
 */
public final class MechanicalKineticApi {
    private final Map<String, BoilerHeatSourceSpec> heatSources = new ConcurrentHashMap<>();
    private final Map<String, KineticLoadSpec> kineticLoads = new ConcurrentHashMap<>();

    public MechanicalKineticApi() {
        registerDefaults();
    }

    private void registerDefaults() {
        registerHeatSource(new BoilerHeatSourceSpec(
                "minecraft:campfire", "minecraft", 450.0, 420.0, true, "Campfire low-pressure heat"));
        registerHeatSource(new BoilerHeatSourceSpec(
                "minecraft:soul_campfire", "minecraft", 650.0, 560.0, true, "Soul campfire steady heat"));
        registerHeatSource(new BoilerHeatSourceSpec(
                "minecraft:magma_block", "minecraft", 900.0, 720.0, true, "Geothermal magma block heat"));
        registerHeatSource(new BoilerHeatSourceSpec(
                "minecraft:lava", "minecraft", 1400.0, 1100.0, true, "Molten lava high-pressure boiler heat"));
        registerHeatSource(new BoilerHeatSourceSpec(
                "minecraft:blast_furnace", "minecraft", 1250.0, 1050.0, false, "Lit blast furnace exhaust heat"));
    }

    public void registerHeatSource(BoilerHeatSourceSpec spec) {
        heatSources.put(spec.blockId(), spec);
    }

    public Optional<BoilerHeatSourceSpec> findHeatSource(String blockId) {
        return Optional.ofNullable(heatSources.get(blockId));
    }

    public Collection<BoilerHeatSourceSpec> allHeatSources() {
        return Collections.unmodifiableCollection(heatSources.values());
    }

    public void registerKineticLoad(KineticLoadSpec spec) {
        kineticLoads.put(spec.id(), spec);
    }

    public Optional<KineticLoadSpec> findKineticLoad(String id) {
        return Optional.ofNullable(kineticLoads.get(id));
    }

    public Collection<KineticLoadSpec> allKineticLoads() {
        return Collections.unmodifiableCollection(kineticLoads.values());
    }

    /**
     * Computes saturated steam pressure (bar) from boiler water temperature (°C) using a smooth Antoine-like curve.
     */
    public double steamPressureBar(double tempCelsius) {
        if (tempCelsius < 100.0) {
            return 0.0;
        }
        double delta = Math.min(300.0, tempCelsius - 100.0);
        return Math.round((1.0 + Math.pow(delta / 42.0, 2.15)) * 100.0) / 100.0;
    }
}
