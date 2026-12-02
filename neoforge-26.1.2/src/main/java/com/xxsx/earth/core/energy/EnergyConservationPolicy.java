package com.xxsx.earth.core.energy;

/**
 * Declares how an energy type behaves within its own native discipline rules.
 */
public enum EnergyConservationPolicy {
    /** Strictly conserved inside closed systems (e.g. electrical charge, mechanical work). */
    STRICT_CONSERVED,
    /** Naturally dissipates toward ambient equilibrium over time (e.g. thermal heat). */
    DISSIPATIVE,
    /** Exists as a spatial world/chunk field that regenerates or flows across space (e.g. Qi, Leyline Mana). */
    AMBIENT_FIELD,
    /** Conceptual or devotional resource governed by non-physical rules (e.g. Faith / Sanctity). */
    CONCEPTUAL_POOL
}
