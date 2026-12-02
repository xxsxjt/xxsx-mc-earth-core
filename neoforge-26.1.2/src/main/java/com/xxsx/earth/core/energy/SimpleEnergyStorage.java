package com.xxsx.earth.core.energy;

import java.util.Objects;

/**
 * Reference in-memory {@link EnergyStorage} implementation usable by machines, curios, items,
 * and pure JVM unit tests.
 */
public final class SimpleEnergyStorage implements EnergyStorage {

    private final String energyTypeId;
    private final long capacity;
    private final long maxInsert;
    private final long maxExtract;
    private long stored;

    public SimpleEnergyStorage(String energyTypeId, long capacity) {
        this(energyTypeId, capacity, capacity, capacity, 0L);
    }

    public SimpleEnergyStorage(String energyTypeId, long capacity, long maxInsert, long maxExtract, long initialStored) {
        this.energyTypeId = Objects.requireNonNull(energyTypeId, "energyTypeId");
        if (energyTypeId.isBlank()) {
            throw new IllegalArgumentException("energyTypeId cannot be blank");
        }
        this.capacity = Math.max(0L, capacity);
        this.maxInsert = Math.max(0L, maxInsert);
        this.maxExtract = Math.max(0L, maxExtract);
        this.stored = Math.max(0L, Math.min(this.capacity, initialStored));
    }

    @Override
    public String energyTypeId() {
        return energyTypeId;
    }

    @Override
    public long stored() {
        return stored;
    }

    @Override
    public long capacity() {
        return capacity;
    }

    @Override
    public boolean canInsert() {
        return maxInsert > 0L;
    }

    @Override
    public boolean canExtract() {
        return maxExtract > 0L;
    }

    @Override
    public long insert(long maxAmount, boolean simulate) {
        if (maxAmount <= 0L || !canInsert()) {
            return 0L;
        }
        long accepted = Math.min(capacity - stored, Math.min(maxAmount, maxInsert));
        if (!simulate && accepted > 0L) {
            stored += accepted;
        }
        return accepted;
    }

    @Override
    public long extract(long maxAmount, boolean simulate) {
        if (maxAmount <= 0L || !canExtract()) {
            return 0L;
        }
        long taken = Math.min(stored, Math.min(maxAmount, maxExtract));
        if (!simulate && taken > 0L) {
            stored -= taken;
        }
        return taken;
    }
}
