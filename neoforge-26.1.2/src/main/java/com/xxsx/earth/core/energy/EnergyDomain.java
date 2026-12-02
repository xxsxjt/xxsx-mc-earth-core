package com.xxsx.earth.core.energy;

import java.util.Objects;

/**
 * Open, extensible identifier for an energy domain.
 * <p>
 * Earth Series treats physical energies (mechanical, thermal, electrical, chemical) and supernatural
 * or conceptual energies (qi, mana, faith) as fundamentally distinct heterogeneous systems.
 * {@code earth_core} intentionally provides only this thin open taxonomy and standard SPI — never
 * a black-box universal currency converter (e.g. never silently converting Faith into Electricity).
 */
public record EnergyDomain(String id, String displayKey, boolean physical) {

    public static final EnergyDomain MECHANICAL = new EnergyDomain(
            "earth_core:mechanical", "energy_domain.earth_core.mechanical", true);
    public static final EnergyDomain THERMAL = new EnergyDomain(
            "earth_core:thermal", "energy_domain.earth_core.thermal", true);
    public static final EnergyDomain ELECTRICAL = new EnergyDomain(
            "earth_core:electrical", "energy_domain.earth_core.electrical", true);
    public static final EnergyDomain CHEMICAL = new EnergyDomain(
            "earth_core:chemical", "energy_domain.earth_core.chemical", true);
    public static final EnergyDomain QI = new EnergyDomain(
            "earth_core:qi", "energy_domain.earth_core.qi", false);
    public static final EnergyDomain MANA = new EnergyDomain(
            "earth_core:mana", "energy_domain.earth_core.mana", false);
    public static final EnergyDomain FAITH = new EnergyDomain(
            "earth_core:faith", "energy_domain.earth_core.faith", false);

    public EnergyDomain {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayKey, "displayKey");
        if (id.isBlank()) {
            throw new IllegalArgumentException("EnergyDomain id cannot be blank");
        }
    }
}
