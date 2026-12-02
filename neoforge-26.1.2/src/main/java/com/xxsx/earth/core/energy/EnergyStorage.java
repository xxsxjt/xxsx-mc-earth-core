package com.xxsx.earth.core.energy;

/**
 * Standard single-type energy storage SPI contract.
 * <p>
 * Every storage instance declares its exact {@link #energyTypeId()} so heterogeneous energy systems
 * never silently mix or exchange values without an explicit contextual mechanism.
 */
public interface EnergyStorage {

    String energyTypeId();

    long stored();

    long capacity();

    default boolean canInsert() {
        return true;
    }

    default boolean canExtract() {
        return true;
    }

    long insert(long maxAmount, boolean simulate);

    long extract(long maxAmount, boolean simulate);

    default double fillRatio() {
        long cap = capacity();
        return cap <= 0L ? 0.0D : Math.min(1.0D, Math.max(0.0D, stored() / (double) cap));
    }
}
