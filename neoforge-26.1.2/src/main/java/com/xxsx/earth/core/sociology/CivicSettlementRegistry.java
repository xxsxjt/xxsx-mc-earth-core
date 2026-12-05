package com.xxsx.earth.core.sociology;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thin-core civic guild and settlement decree SPI.
 * Active town charters, guild contracts, and civic prosperity live in Earth: Sociology (earth_sociology).
 */
public final class CivicSettlementRegistry {
    private final Map<String, CivicGuildSpec> guilds = new ConcurrentHashMap<>();
    private final Map<String, CivicDecreeSpec> decrees = new ConcurrentHashMap<>();

    public CivicSettlementRegistry() {
        registerDefaults();
    }

    private void registerDefaults() {
        registerGuild(new CivicGuildSpec(
                "earth_core:freeholders_assembly",
                "earth_core",
                "Freeholders Assembly",
                "CIV",
                1.0,
                "Baseline village council representing farmers, masons, and local settlers"
        ));
        registerDecree(new CivicDecreeSpec(
                "earth_core:open_market_charter",
                "earth_core",
                "Open Market Charter",
                1.10,
                1.05,
                10,
                "Standard charter encouraging fair trade and steady settlement growth"
        ));
    }

    public void registerGuild(CivicGuildSpec spec) {
        guilds.put(spec.id(), spec);
    }

    public Optional<CivicGuildSpec> findGuild(String id) {
        return Optional.ofNullable(guilds.get(id));
    }

    public Collection<CivicGuildSpec> allGuilds() {
        return Collections.unmodifiableCollection(guilds.values());
    }

    public void registerDecree(CivicDecreeSpec spec) {
        decrees.put(spec.id(), spec);
    }

    public Optional<CivicDecreeSpec> findDecree(String id) {
        return Optional.ofNullable(decrees.get(id));
    }

    public Collection<CivicDecreeSpec> allDecrees() {
        return Collections.unmodifiableCollection(decrees.values());
    }
}
