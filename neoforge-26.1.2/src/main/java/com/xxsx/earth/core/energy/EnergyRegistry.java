package com.xxsx.earth.core.energy;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Open, thread-safe registry of heterogeneous {@link EnergyDomain}s and {@link EnergyTypeSpec}s.
 * <p>
 * Pre-registers only foundational physical reference descriptors (mechanical work, thermal heat,
 * electrical charge, chemical enthalpy). Supernatural and discipline-specific energies (Qi, Mana,
 * Faith, etc.) are registered by their owning discipline mods via {@link #registerType(EnergyTypeSpec)}.
 */
public final class EnergyRegistry {

    public static final String MECHANICAL_WORK_ID = "earth_core:mechanical_work";
    public static final String THERMAL_HEAT_ID = "earth_core:thermal_heat";
    public static final String ELECTRICAL_CHARGE_ID = "earth_core:electrical_charge";
    public static final String CHEMICAL_ENTHALPY_ID = "earth_core:chemical_enthalpy";

    private final Map<String, EnergyDomain> domains = new ConcurrentHashMap<>();
    private final Map<String, EnergyTypeSpec> types = new ConcurrentHashMap<>();

    public EnergyRegistry() {
        registerDomain(EnergyDomain.MECHANICAL);
        registerDomain(EnergyDomain.THERMAL);
        registerDomain(EnergyDomain.ELECTRICAL);
        registerDomain(EnergyDomain.CHEMICAL);
        registerDomain(EnergyDomain.QI);
        registerDomain(EnergyDomain.MANA);
        registerDomain(EnergyDomain.FAITH);

        registerType(new EnergyTypeSpec(
                MECHANICAL_WORK_ID,
                EnergyDomain.MECHANICAL,
                "J",
                EnergyConservationPolicy.STRICT_CONSERVED,
                0xC7B299,
                "energy.earth_core.mechanical_work",
                Set.of("physical", "kinetic", "rotational")
        ));
        registerType(new EnergyTypeSpec(
                THERMAL_HEAT_ID,
                EnergyDomain.THERMAL,
                "J(th)",
                EnergyConservationPolicy.DISSIPATIVE,
                0xF26D3D,
                "energy.earth_core.thermal_heat",
                Set.of("physical", "heat", "boiling_capable")
        ));
        registerType(new EnergyTypeSpec(
                ELECTRICAL_CHARGE_ID,
                EnergyDomain.ELECTRICAL,
                "J(e)",
                EnergyConservationPolicy.STRICT_CONSERVED,
                0x4FC3F7,
                "energy.earth_core.electrical_charge",
                Set.of("physical", "electromagnetic", "conductive")
        ));
        registerType(new EnergyTypeSpec(
                CHEMICAL_ENTHALPY_ID,
                EnergyDomain.CHEMICAL,
                "J(chem)",
                EnergyConservationPolicy.STRICT_CONSERVED,
                0xA5D6A7,
                "energy.earth_core.chemical_enthalpy",
                Set.of("physical", "reaction", "fuel")
        ));
    }

    public EnergyDomain registerDomain(EnergyDomain domain) {
        domains.put(domain.id(), domain);
        return domain;
    }

    public Optional<EnergyDomain> findDomain(String domainId) {
        if (domainId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(domains.get(domainId));
    }

    public Collection<EnergyDomain> allDomains() {
        return Collections.unmodifiableCollection(domains.values());
    }

    public EnergyTypeSpec registerType(EnergyTypeSpec spec) {
        registerDomain(spec.domain());
        types.put(spec.id(), spec);
        return spec;
    }

    public Optional<EnergyTypeSpec> findType(String typeId) {
        if (typeId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(types.get(typeId));
    }

    public Collection<EnergyTypeSpec> allTypes() {
        return Collections.unmodifiableCollection(types.values());
    }
}
