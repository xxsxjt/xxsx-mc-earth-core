package com.xxsx.earth.core.fluid;

/**
 * Pure world-topology adapter decoupling {@link FluidDiffusionSimulator} from Minecraft's
 * {@code ServerLevel} so 3D ocean, river, and enclosed-pool diffusion can be exhaustively
 * unit-tested in plain JVM JUnit 5 tests.
 */
public interface FluidWorldAdapter {
    /**
     * Returns true if the block at packed coordinates {@code (x, y, z)} contains an aqueous /
     * miscible fluid capable of participating in solute diffusion.
     */
    boolean isMiscibleFluid(int x, int y, int z);

    /**
     * Returns true when chunk/position {@code (x, y, z)} is currently loaded in the world.
     * Unloaded boundary cells are skipped and re-enqueued rather than pruned or force-loaded.
     */
    default boolean isPositionLoaded(int x, int y, int z) {
        return true;
    }

    /**
     * Directional advection multiplier along {@code (dx, dy, dz)} due to flowing water currents.
     * Return {@code 1.0} for still water, {@code > 1.0} downstream (up to 1.85), {@code < 1.0} upstream.
     */
    default double flowBias(int x, int y, int z, int dx, int dy, int dz) {
        return 1.0D;
    }
}
