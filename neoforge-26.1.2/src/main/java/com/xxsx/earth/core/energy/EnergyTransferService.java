package com.xxsx.earth.core.energy;

/**
 * Enforces Earth Series' heterogeneous energy discipline:
 * direct transfer requires identical {@code energyTypeId}; cross-domain transfer requires
 * an explicitly registered {@link ContextualEnergyInteraction} matching the physical/lore context.
 */
public final class EnergyTransferService {

    private final EnergyInteractionRegistry interactions;

    public EnergyTransferService(EnergyInteractionRegistry interactions) {
        this.interactions = interactions;
    }

    public EnergyTransferResult transferDirect(
            EnergyStorage source, EnergyStorage target, long maxAmount, boolean simulate) {
        if (source == null || target == null) {
            return EnergyTransferResult.rejected("null_storage");
        }
        if (maxAmount <= 0L) {
            return EnergyTransferResult.rejected("non_positive_amount");
        }
        if (!source.energyTypeId().equals(target.energyTypeId())) {
            return EnergyTransferResult.rejected("incompatible_energy_type");
        }
        if (!source.canExtract()) {
            return EnergyTransferResult.rejected("source_cannot_extract");
        }
        if (!target.canInsert()) {
            return EnergyTransferResult.rejected("target_cannot_insert");
        }
        long extractable = source.extract(maxAmount, true);
        if (extractable <= 0L) {
            return EnergyTransferResult.rejected("source_empty");
        }
        long acceptable = target.insert(extractable, true);
        if (acceptable <= 0L) {
            return EnergyTransferResult.rejected("target_full");
        }
        if (simulate) {
            return EnergyTransferResult.direct(acceptable);
        }
        long extracted = source.extract(acceptable, false);
        if (extracted <= 0L) {
            return EnergyTransferResult.rejected("source_empty");
        }
        long inserted = target.insert(extracted, false);
        return EnergyTransferResult.direct(inserted);
    }

    public EnergyTransferResult interactContextually(
            EnergyStorage source,
            EnergyStorage target,
            long maxSourceAmount,
            EnergyInteractionContext context,
            boolean simulate
    ) {
        if (source == null || target == null) {
            return EnergyTransferResult.rejected("null_storage");
        }
        if (maxSourceAmount <= 0L) {
            return EnergyTransferResult.rejected("non_positive_amount");
        }
        if (source.energyTypeId().equals(target.energyTypeId())) {
            return transferDirect(source, target, maxSourceAmount, simulate);
        }
        if (context == null) {
            return EnergyTransferResult.rejected("missing_interaction_context");
        }
        ContextualEnergyInteraction rule = interactions
                .findApplicable(source.energyTypeId(), target.energyTypeId(), context)
                .orElse(null);
        if (rule == null) {
            return EnergyTransferResult.rejected("no_registered_contextual_interaction");
        }
        if (!source.canExtract()) {
            return EnergyTransferResult.rejected("source_cannot_extract");
        }
        if (!target.canInsert()) {
            return EnergyTransferResult.rejected("target_cannot_insert");
        }
        long availableSource = source.extract(maxSourceAmount, true);
        if (availableSource <= 0L) {
            return EnergyTransferResult.rejected("source_empty");
        }
        long predictedOutput = rule.evaluator().evaluate(availableSource, context);
        if (predictedOutput <= 0L) {
            return EnergyTransferResult.rejected("zero_induced_output");
        }
        long acceptableTarget = target.insert(predictedOutput, true);
        if (acceptableTarget <= 0L) {
            return EnergyTransferResult.rejected("target_full");
        }
        long scaledSource = acceptableTarget >= predictedOutput
                ? availableSource
                : Math.max(1L, Math.round(availableSource * (acceptableTarget / (double) predictedOutput)));
        scaledSource = Math.min(availableSource, scaledSource);
        if (simulate) {
            long simOut = Math.min(acceptableTarget, rule.evaluator().evaluate(scaledSource, context));
            return EnergyTransferResult.contextual(scaledSource, simOut, rule.id());
        }
        long extracted = source.extract(scaledSource, false);
        if (extracted <= 0L) {
            return EnergyTransferResult.rejected("source_empty");
        }
        long induced = rule.evaluator().evaluate(extracted, context);
        long inserted = target.insert(induced, false);
        return EnergyTransferResult.contextual(extracted, inserted, rule.id());
    }
}
