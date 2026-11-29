package com.xxsx.earth.core.forging;

/**
 * Targeted anvil forging zone inspired by real bladesmithing:
 * - {@link #SPINE}: reinforces structural toughness and durability.
 * - {@link #EDGE}: draws out cutting geometry and raw attack damage.
 * - {@link #TIP}: refines point alignment, reach balance, and Qi/energy channeling.
 */
public enum StrikeZone {
    SPINE("spine"),
    EDGE("edge"),
    TIP("tip");

    private final String id;

    StrikeZone(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
