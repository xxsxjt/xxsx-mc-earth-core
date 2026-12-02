package com.xxsx.earth.core.energy;

import java.util.Objects;
import java.util.Set;

/**
 * Metadata describing a Vanilla Minecraft persistent/anomalous energy phenomenon
 * (Campfire heat, Redstone signal, Netherrack eternal flame, Magma Block thermal flux).
 */
public record VanillaAnomalySpec(
        String id,
        String blockOrEntityId,
        String manifestedEnergyTypeId,
        double nominalOutputPerSecond,
        double nominalTemperatureK,
        boolean persistentInVanilla,
        Set<String> interactionTags
) {
    public VanillaAnomalySpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(blockOrEntityId, "blockOrEntityId");
        Objects.requireNonNull(manifestedEnergyTypeId, "manifestedEnergyTypeId");
        interactionTags = interactionTags == null ? Set.of() : Set.copyOf(interactionTags);
    }
}
