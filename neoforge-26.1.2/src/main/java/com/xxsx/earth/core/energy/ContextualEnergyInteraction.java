package com.xxsx.earth.core.energy;

import java.util.Objects;

/**
 * Opt-in, world-consistent interaction between two distinct energy types under a concrete
 * physical or lore-grounded mechanism. Never an unconditional universal exchange rate.
 */
public record ContextualEnergyInteraction(
        String id,
        String sourceEnergyTypeId,
        String targetEnergyTypeId,
        String requiredMechanismTag,
        String descriptionKey,
        InteractionEvaluator evaluator
) {
    @FunctionalInterface
    public interface InteractionEvaluator {
        long evaluate(long sourceConsumed, EnergyInteractionContext context);
    }

    public ContextualEnergyInteraction {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(sourceEnergyTypeId, "sourceEnergyTypeId");
        Objects.requireNonNull(targetEnergyTypeId, "targetEnergyTypeId");
        Objects.requireNonNull(requiredMechanismTag, "requiredMechanismTag");
        Objects.requireNonNull(descriptionKey, "descriptionKey");
        Objects.requireNonNull(evaluator, "evaluator");
        if (requiredMechanismTag.isBlank()) {
            throw new IllegalArgumentException("ContextualEnergyInteraction requires a non-blank mechanismTag");
        }
    }

    public boolean appliesTo(String srcType, String dstType, EnergyInteractionContext context) {
        return context != null
                && sourceEnergyTypeId.equals(srcType)
                && targetEnergyTypeId.equals(dstType)
                && context.matchesMechanism(requiredMechanismTag);
    }
}
