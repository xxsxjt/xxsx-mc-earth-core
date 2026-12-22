package com.xxsx.earth.core.api.v1;

import com.xxsx.earth.core.component.EarthCoreComponents;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.fluid.FluidCellMixture;
import com.xxsx.earth.core.fluid.WorldFluidMixtureData;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FluidState;

/**
 * Core miscible fluid mixing, world-space 3D concentration diffusion, implicit environmental
 * baselines (e.g. ocean salinity with zero chunk overhead), and container composition engine.
 * Shared across earth_xuanxue, earth_geography, earth_chemistry, earth_physics, and future addons.
 */
public final class FluidMixtureApi {

    public record DiffusionStep(int nextA, int nextB, boolean changed) {}

    /**
     * Implicit environmental solute baseline provider (zero storage overhead for natural oceans/rivers).
     */
    @FunctionalInterface
    public interface BaselineSolventProvider {
        void populateBaseline(Level level, BlockPos pos, FluidState fluidState, Map<String, Integer> solutePpmOut);
    }

    /**
     * Callback invoked when a player is immersed in world water containing sparse diffused solutes.
     */
    @FunctionalInterface
    public interface SoluteImmersionHook {
        void onPlayerImmersed(
                ServerLevel level,
                Player player,
                BlockPos pos,
                FluidCellMixture sparseCell,
                SolutionComposition effectiveComposition
        );
    }

    private final List<BaselineSolventProvider> baselineProviders = new CopyOnWriteArrayList<>();
    private final List<SoluteImmersionHook> immersionHooks = new CopyOnWriteArrayList<>();

    public FluidMixtureApi() {
        // Default implicit ocean/beach salinity baseline: 3.5% sea salt (35,000 ppm), zero chunk storage
        registerBaselineProvider((level, pos, fluidState, out) -> {
            if (!fluidState.is(FluidTags.WATER)) {
                return;
            }
            Holder<Biome> biome = level.getBiome(pos);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_BEACH)) {
                out.merge(SubstanceRegistry.SALT, 35_000, Integer::max);
            }
        });
    }

    public void registerBaselineProvider(BaselineSolventProvider provider) {
        if (provider != null) {
            baselineProviders.add(provider);
        }
    }

    public void registerImmersionHook(SoluteImmersionHook hook) {
        if (hook != null) {
            immersionHooks.add(hook);
        }
    }

    public List<SoluteImmersionHook> immersionHooks() {
        return Collections.unmodifiableList(immersionHooks);
    }

    // --- World-space 3D fluid mixture & diffusion operations ---

    /**
     * Injects solute mass (in ppm, where 1,000,000 = 100% of 1 bucket) into a world water block
     * and schedules 3D mass-conserving diffusion to connected water neighbors.
     */
    public void injectSolute(ServerLevel level, BlockPos pos, String soluteId, int microUnitsPpm, int tempK) {
        if (level == null || pos == null || soluteId == null || soluteId.isBlank() || microUnitsPpm <= 0) {
            return;
        }
        WorldFluidMixtureData.get(level).injectSolute(pos, soluteId, microUnitsPpm, tempK);
    }

    /**
     * Injects all solutes from a container {@link SolutionComposition} scaled by its volume
     * (1000 mB = 1.0 full block equivalent) into a world water cell.
     */
    public void injectSolution(ServerLevel level, BlockPos pos, SolutionComposition composition) {
        if (level == null || pos == null || composition == null || composition.volumeMb() <= 0) {
            return;
        }
        double volScale = composition.volumeMb() / 1000.0D;
        WorldFluidMixtureData data = WorldFluidMixtureData.get(level);
        for (Map.Entry<String, Integer> e : composition.solutePermille().entrySet()) {
            int microUnits = (int) Math.round(e.getValue() * 1000.0D * volScale);
            if (microUnits > 0) {
                data.injectSolute(pos, e.getKey(), microUnits, composition.temperatureK());
            }
        }
    }

    /**
     * Reads sparse diffused solute ppm at a world block (excluding implicit ocean baseline).
     */
    public Map<String, Integer> sampleSparseSolutes(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel && pos != null) {
            return WorldFluidMixtureData.get(serverLevel).getSparse(pos).solutePpm();
        }
        return Map.of();
    }

    /**
     * Reads exact ppm (0..1,000,000) of a specific solute at a world block (merging implicit baseline + diffused solutes).
     */
    public int solutePpmAt(Level level, BlockPos pos, String soluteId) {
        if (level == null || pos == null || soluteId == null || soluteId.isBlank()) {
            return 0;
        }
        FluidState fs = level.getFluidState(pos);
        Map<String, Integer> merged = new LinkedHashMap<>();
        if (!fs.isEmpty()) {
            for (BaselineSolventProvider p : baselineProviders) {
                p.populateBaseline(level, pos, fs, merged);
            }
        }
        if (level instanceof ServerLevel serverLevel) {
            FluidCellMixture sparse = WorldFluidMixtureData.get(serverLevel).getSparse(pos);
            for (Map.Entry<String, Integer> e : sparse.solutePpm().entrySet()) {
                merged.merge(e.getKey(), e.getValue(), (a, b) -> Math.min(FluidCellMixture.MAX_PPM, a + b));
            }
        }
        return merged.getOrDefault(soluteId, 0);
    }

    /**
     * Samples the complete effective {@link SolutionComposition} of a world fluid block
     * (merging implicit biome baselines such as seawater salt with sparse diffused solutes).
     */
    public Map<String, Integer> sampleAmbientBaselinePpm(Level level, BlockPos pos) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (level == null || pos == null) {
            return out;
        }
        FluidState fs = level.getFluidState(pos);
        if (fs.isEmpty()) {
            return out;
        }
        for (BaselineSolventProvider provider : baselineProviders) {
            provider.populateBaseline(level, pos, fs, out);
        }
        return out;
    }

    public SolutionComposition sampleWorldFluid(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return SolutionComposition.PURE_WATER_BUCKET;
        }
        FluidState fs = level.getFluidState(pos);
        Map<String, Integer> mergedPpm = new LinkedHashMap<>();
        if (!fs.isEmpty()) {
            for (BaselineSolventProvider p : baselineProviders) {
                p.populateBaseline(level, pos, fs, mergedPpm);
            }
        }
        int tempK = 293;
        if (level instanceof ServerLevel serverLevel) {
            FluidCellMixture sparse = WorldFluidMixtureData.get(serverLevel).getSparse(pos);
            if (!sparse.isEmpty()) {
                tempK = sparse.temperatureK();
                for (Map.Entry<String, Integer> e : sparse.solutePpm().entrySet()) {
                    mergedPpm.merge(e.getKey(), e.getValue(), (a, b) -> Math.min(FluidCellMixture.MAX_PPM, a + b));
                }
            }
        }
        return new FluidCellMixture(mergedPpm, tempK).toSolutionComposition(SubstanceRegistry.WATER, 1000);
    }

    /**
     * Extracts {@code extractVolumeMb} (e.g. 333 mB for glass bottle, 1000 mB for bucket) from a
     * world fluid cell, deducting proportional sparse solute mass so scooping cannot duplicate solutes.
     */
    public SolutionComposition extractWorldSolutes(ServerLevel level, BlockPos pos, int extractVolumeMb) {
        int vol = Math.max(1, Math.min(1000, extractVolumeMb));
        FluidState fs = level.getFluidState(pos);
        Map<String, Integer> mergedPpm = new LinkedHashMap<>();
        if (!fs.isEmpty()) {
            for (BaselineSolventProvider p : baselineProviders) {
                p.populateBaseline(level, pos, fs, mergedPpm);
            }
        }
        double fraction = vol / 1000.0D;
        WorldFluidMixtureData data = WorldFluidMixtureData.get(level);
        FluidCellMixture beforeSparse = data.getSparse(pos);
        int tempK = beforeSparse.isEmpty() ? 293 : beforeSparse.temperatureK();
        // Record concentration at pickup moment, then deduct extracted share from the world cell
        for (Map.Entry<String, Integer> e : beforeSparse.solutePpm().entrySet()) {
            mergedPpm.merge(e.getKey(), e.getValue(), (a, b) -> Math.min(FluidCellMixture.MAX_PPM, a + b));
        }
        if (!beforeSparse.isEmpty()) {
            data.extractFraction(pos, fraction);
        }
        return new FluidCellMixture(mergedPpm, tempK).toSolutionComposition(SubstanceRegistry.WATER, vol);
    }

    public void wakeNeighbors(ServerLevel level, BlockPos pos) {
        if (level != null && pos != null) {
            WorldFluidMixtureData.get(level).wakeAround(pos);
        }
    }

    // --- Container-level SolutionComposition operations (v1 backward-compatible) ---

    /**
     * Exact mass-conserving mixture of two miscible liquid volumes.
     */
    public SolutionComposition mix(SolutionComposition a, SolutionComposition b) {
        if (a == null || a.volumeMb() <= 0) {
            return b == null ? SolutionComposition.PURE_WATER_BUCKET.withVolume(0) : b;
        }
        if (b == null || b.volumeMb() <= 0) {
            return a;
        }
        int totalVol = a.volumeMb() + b.volumeMb();
        Set<String> solutes = new LinkedHashSet<>();
        solutes.addAll(a.solutePermille().keySet());
        solutes.addAll(b.solutePermille().keySet());

        Map<String, Integer> mixed = new LinkedHashMap<>();
        for (String id : solutes) {
            long weighted = (long) a.concentrationOf(id) * a.volumeMb()
                    + (long) b.concentrationOf(id) * b.volumeMb();
            int permille = (int) Math.round(weighted / (double) totalVol);
            if (permille > 0) {
                mixed.put(id, Math.min(1000, permille));
            }
        }
        int mixedTemp = (int) Math.round(
                ((long) a.temperatureK() * a.volumeMb() + (long) b.temperatureK() * b.volumeMb())
                        / (double) totalVol
        );
        return new SolutionComposition(a.solventId(), mixed, totalVol, mixedTemp);
    }

    /**
     * Dilutes a solution with pure solvent while strictly conserving solute mass.
     */
    public SolutionComposition diluteWithSolvent(SolutionComposition source, int addedSolventMb, int solventTempK) {
        if (addedSolventMb <= 0) {
            return source;
        }
        SolutionComposition pure = new SolutionComposition(source.solventId(), Map.of(), addedSolventMb, solventTempK);
        return mix(source, pure);
    }

    /**
     * Legacy discrete 1D helper retained for backward compatibility; new world fluid code should use
     * {@link #injectSolute} / {@link #injectSolution} backed by {@link com.xxsx.earth.core.fluid.FluidDiffusionSimulator}.
     */
    public DiffusionStep diffuseStep(int levelA, int levelB, int maxLevel) {
        int a = Math.max(0, Math.min(maxLevel, levelA));
        int b = Math.max(0, Math.min(maxLevel, levelB));
        if (a - b >= 2) {
            return new DiffusionStep(a - 1, b + 1, true);
        }
        if (b - a >= 2) {
            return new DiffusionStep(a + 1, b - 1, true);
        }
        return new DiffusionStep(a, b, false);
    }

    public Optional<SolutionComposition> readComposition(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(stack.get(EarthCoreComponents.SOLUTION_COMPOSITION.get()));
    }

    public void writeComposition(ItemStack stack, SolutionComposition composition) {
        if (stack != null && !stack.isEmpty() && composition != null) {
            stack.set(EarthCoreComponents.SOLUTION_COMPOSITION.get(), composition);
        }
    }

    public void appendCompositionTooltip(ItemStack stack, Consumer<Component> out) {
        Optional<SolutionComposition> opt = readComposition(stack);
        if (opt.isEmpty()) {
            return;
        }
        SolutionComposition c = opt.get();
        double tempC = c.temperatureK() - 273.15D;
        out.accept(Component.translatable(
                "tooltip.earth_core.solution_header",
                c.volumeMb(),
                String.format("%.1f", tempC)
        ).withStyle(ChatFormatting.AQUA));
        if (c.solutePermille().isEmpty()) {
            out.accept(Component.translatable("tooltip.earth_core.solution_pure", soluteDisplayName(c.solventId()))
                    .withStyle(ChatFormatting.GRAY));
        } else {
            for (Map.Entry<String, Integer> e : c.solutePermille().entrySet()) {
                out.accept(Component.translatable(
                        "tooltip.earth_core.solution_solute",
                        soluteDisplayName(e.getKey()),
                        String.format("%.1f%%", e.getValue() / 10.0D)
                ).withStyle(ChatFormatting.GOLD));
            }
            int solventPct = Math.max(0, 1000 - c.totalSolutePermille());
            if (solventPct > 0) {
                out.accept(Component.translatable(
                        "tooltip.earth_core.solution_solvent",
                        soluteDisplayName(c.solventId()),
                        String.format("%.1f%%", solventPct / 10.0D)
                ).withStyle(ChatFormatting.GRAY));
            }
        }
    }

    public static Component soluteDisplayName(String id) {
        String key = "solute." + id.replace(':', '.');
        return Component.translatableWithFallback(key, id);
    }
}
