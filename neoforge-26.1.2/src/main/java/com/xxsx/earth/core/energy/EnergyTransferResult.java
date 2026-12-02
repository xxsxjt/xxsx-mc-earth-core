package com.xxsx.earth.core.energy;

/**
 * Outcome of either a same-type energy transfer or an explicit contextual cross-domain interaction.
 */
public record EnergyTransferResult(
        boolean allowed,
        long sourceExtracted,
        long targetInserted,
        String mechanismId,
        String rejectReason
) {
    public static EnergyTransferResult rejected(String reason) {
        return new EnergyTransferResult(false, 0L, 0L, "", reason);
    }

    public static EnergyTransferResult direct(long moved) {
        return new EnergyTransferResult(moved > 0L, moved, moved, "direct_same_type", moved > 0L ? "" : "zero_flow");
    }

    public static EnergyTransferResult contextual(long extracted, long inserted, String mechanismId) {
        return new EnergyTransferResult(
                extracted > 0L && inserted > 0L,
                extracted,
                inserted,
                mechanismId,
                extracted > 0L && inserted > 0L ? "" : "zero_flow"
        );
    }
}
