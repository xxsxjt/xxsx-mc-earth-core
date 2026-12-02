package com.xxsx.earth.core.energy;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Open registry for explicit, mechanism-grounded {@link ContextualEnergyInteraction}s.
 * <p>
 * Pre-registers ONLY physically universal baseline hooks inside physical domains
 * (resistive Joule heating; mechanical friction heating). Deliberately registers ZERO
 * supernatural-to-electrical or Faith-to-Electricity conversions.
 */
public final class EnergyInteractionRegistry {

    public static final String RESISTIVE_JOULE_HEATING_ID = "earth_core:resistive_joule_heating";
    public static final String FRICTION_HEATING_ID = "earth_core:friction_heating";

    private final Map<String, ContextualEnergyInteraction> interactions = new ConcurrentHashMap<>();

    public EnergyInteractionRegistry() {
        register(new ContextualEnergyInteraction(
                RESISTIVE_JOULE_HEATING_ID,
                EnergyRegistry.ELECTRICAL_CHARGE_ID,
                EnergyRegistry.THERMAL_HEAT_ID,
                "resistor_coil",
                "energy_interaction.earth_core.resistive_joule_heating",
                (consumed, ctx) -> Math.max(0L, Math.round(consumed * ctx.couplingEfficiency()))
        ));
        register(new ContextualEnergyInteraction(
                FRICTION_HEATING_ID,
                EnergyRegistry.MECHANICAL_WORK_ID,
                EnergyRegistry.THERMAL_HEAT_ID,
                "friction_contact",
                "energy_interaction.earth_core.friction_heating",
                (consumed, ctx) -> Math.max(0L, Math.round(consumed * ctx.couplingEfficiency() * 0.85D))
        ));
    }

    public ContextualEnergyInteraction register(ContextualEnergyInteraction interaction) {
        interactions.put(interaction.id(), interaction);
        return interaction;
    }

    public Optional<ContextualEnergyInteraction> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(interactions.get(id));
    }

    public Optional<ContextualEnergyInteraction> findApplicable(
            String sourceEnergyTypeId, String targetEnergyTypeId, EnergyInteractionContext context) {
        if (sourceEnergyTypeId == null || targetEnergyTypeId == null || context == null) {
            return Optional.empty();
        }
        return interactions.values().stream()
                .filter(i -> i.appliesTo(sourceEnergyTypeId, targetEnergyTypeId, context))
                .findFirst();
    }

    public List<ContextualEnergyInteraction> listForPair(String sourceEnergyTypeId, String targetEnergyTypeId) {
        return interactions.values().stream()
                .filter(i -> i.sourceEnergyTypeId().equals(sourceEnergyTypeId)
                        && i.targetEnergyTypeId().equals(targetEnergyTypeId))
                .toList();
    }

    public Collection<ContextualEnergyInteraction> all() {
        return Collections.unmodifiableCollection(interactions.values());
    }
}
