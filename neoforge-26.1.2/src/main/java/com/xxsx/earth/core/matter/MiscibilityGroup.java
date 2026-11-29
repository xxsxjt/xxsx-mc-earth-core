package com.xxsx.earth.core.matter;

/**
 * Miscibility classification governing whether two fluid-phase substances diffuse together
 * or separate into density-ordered layers.
 */
public enum MiscibilityGroup {
    AQUEOUS,
    ORGANIC_OIL,
    MOLTEN_METAL,
    MAGMA,
    INERT;

    public boolean isMiscibleWith(MiscibilityGroup other) {
        if (other == null) {
            return false;
        }
        return this == other && this != INERT;
    }
}
