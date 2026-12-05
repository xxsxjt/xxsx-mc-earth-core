package com.xxsx.earth.core;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.chemistry.ChemicalProcessSpec;
import com.xxsx.earth.core.chemistry.ChemicalProcessType;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.engineering.BoilerHeatSourceSpec;
import com.xxsx.earth.core.engineering.KineticLoadSpec;
import com.xxsx.earth.core.sociology.CivicDecreeSpec;
import com.xxsx.earth.core.sociology.CivicGuildSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Stage7CrossDisciplineSpiTest {

    @Test
    void chemistrySpiProvidesDefaultsAndPhCalculation() {
        var chem = EarthCoreApi.chemistry();
        assertTrue(chem.all().size() >= 4);
        assertTrue(chem.find("earth_core:brine_electrolysis").isPresent());
        assertTrue(chem.estimatePh(150_000, 0, 0) < 3.0);
        assertTrue(chem.estimatePh(0, 150_000, 0) > 11.0);
        assertEquals(7.0, chem.estimatePh(0, 0, 0), 0.01);

        chem.register(new ChemicalProcessSpec(
                "earth_chemistry:test_nitration",
                "earth_chemistry",
                ChemicalProcessType.SYNTHESIS,
                List.of("earth_core:water"),
                List.of("earth_core:acid_solution"),
                40.0, 2.0, -35.0, "Test synthesis"
        ));
        assertTrue(chem.find("earth_chemistry:test_nitration").isPresent());
        assertTrue(chem.find("earth_chemistry:test_nitration").orElseThrow().isExothermic());
    }

    @Test
    void engineeringSpiProvidesHeatSourcesAndSteamCurve() {
        var eng = EarthCoreApi.engineering();
        assertTrue(eng.findHeatSource("minecraft:lava").isPresent());
        assertEquals(0.0, eng.steamPressureBar(99.0));
        assertTrue(eng.steamPressureBar(220.0) > eng.steamPressureBar(140.0));

        eng.registerHeatSource(new BoilerHeatSourceSpec(
                "earth_forging:forge_hearth", "earth_forging", 1850.0, 1500.0, false, "Superheated forge hearth"
        ));
        assertTrue(eng.findHeatSource("earth_forging:forge_hearth").isPresent());

        var load = new KineticLoadSpec("earth_engineering:test_crusher", "earth_engineering", 120.0, 50.0, EnergyDomain.MECHANICAL, "Test crusher");
        eng.registerKineticLoad(load);
        assertTrue(load.requiredMechanicalWatts() > 600.0);
    }

    @Test
    void sociologySpiProvidesGuildAndDecreeRegistration() {
        var soc = EarthCoreApi.sociology();
        assertTrue(soc.findGuild("earth_core:freeholders_assembly").isPresent());
        assertTrue(soc.findDecree("earth_core:open_market_charter").isPresent());

        soc.registerGuild(new CivicGuildSpec("earth_sociology:smiths_guild", "earth_forging", "Smiths Guild", "FRG", 1.25, "Master blacksmiths"));
        soc.registerDecree(new CivicDecreeSpec("earth_sociology:sanctuary_truce", "earth_theology", "Sanctuary Truce", 1.15, 1.30, 15, "Sacred civic truce"));
        assertTrue(soc.findGuild("earth_sociology:smiths_guild").isPresent());
        assertTrue(soc.findDecree("earth_sociology:sanctuary_truce").isPresent());
    }
}
