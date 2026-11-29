package com.xxsx.earth.core.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xxsx.earth.core.EarthCore;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/**
 * Per-dimension sparse persistent storage and tick driver for the Earth Core 3D world fluid
 * solute concentration & diffusion field.
 *
 * <p>Ordinary pure water blocks take 0 bytes and 0 CPU ticks; only blocks containing injected
 * or diffusing solutes exist in the sparse table.</p>
 */
public final class WorldFluidMixtureData extends SavedData {
    private static final int DIFFUSION_INTERVAL_TICKS = 6;
    private static final int PARTICLE_INTERVAL_TICKS = 8;
    private static final int MAX_PARTICLE_CELLS_PER_PULSE = 48;

    private static final Codec<WorldFluidMixtureData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.unboundedMap(Codec.STRING, FluidCellMixture.CODEC)
                    .optionalFieldOf("cells", Map.of())
                    .forGetter(WorldFluidMixtureData::encodeCells)
    ).apply(inst, WorldFluidMixtureData::new));

    private static final SavedDataType<WorldFluidMixtureData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(EarthCore.MODID, "world_fluid_mixtures"),
            WorldFluidMixtureData::new,
            CODEC
    );

    private final FluidDiffusionSimulator simulator = new FluidDiffusionSimulator(EarthCoreApi.substances());

    private WorldFluidMixtureData() {}

    private WorldFluidMixtureData(Map<String, FluidCellMixture> encoded) {
        if (encoded != null) {
            for (Map.Entry<String, FluidCellMixture> e : encoded.entrySet()) {
                try {
                    long packed = Long.parseLong(e.getKey());
                    simulator.loadCell(packed, e.getValue());
                } catch (NumberFormatException ignored) {
                    // Ignore malformed keys from older test saves
                }
            }
        }
    }

    private Map<String, FluidCellMixture> encodeCells() {
        Map<String, FluidCellMixture> out = new HashMap<>();
        for (Map.Entry<Long, FluidCellMixture> e : simulator.cellsView().entrySet()) {
            if (!e.getValue().isEmpty()) {
                out.put(Long.toString(e.getKey()), e.getValue());
            }
        }
        return out;
    }

    public static WorldFluidMixtureData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public FluidDiffusionSimulator simulator() {
        return simulator;
    }

    public void injectSolute(BlockPos pos, String soluteId, int deltaPpm, int tempK) {
        simulator.inject(pos.getX(), pos.getY(), pos.getZ(), soluteId, deltaPpm, tempK);
        setDirty();
    }

    public FluidCellMixture getSparse(BlockPos pos) {
        return simulator.get(pos.getX(), pos.getY(), pos.getZ());
    }

    public FluidCellMixture extractFraction(BlockPos pos, double fraction) {
        FluidCellMixture taken = simulator.extractFraction(pos.getX(), pos.getY(), pos.getZ(), fraction);
        if (!taken.isEmpty()) {
            setDirty();
        }
        return taken;
    }

    public void wakeAround(BlockPos pos) {
        simulator.wakeNeighbors(pos.getX(), pos.getY(), pos.getZ());
    }

    public void removeIfNotFluid(ServerLevel level, BlockPos pos) {
        if (!isMiscibleWaterCell(level, pos.getX(), pos.getY(), pos.getZ())) {
            simulator.removeCell(pos.getX(), pos.getY(), pos.getZ());
            setDirty();
        }
    }

    public void tick(ServerLevel level) {
        long gameTime = level.getGameTime();
        if (simulator.activeCount() > 0 && gameTime % DIFFUSION_INTERVAL_TICKS == 0L) {
            FluidWorldAdapter adapter = new ServerLevelAdapter(level);
            FluidDiffusionSimulator.StepReport report = simulator.step(
                    adapter, FluidDiffusionSimulator.DEFAULT_MAX_CELLS_PER_TICK);
            if (report.updatedCells() > 0 || report.prunedCells() > 0) {
                setDirty();
            }
        }

        if (simulator.cellCount() > 0 && gameTime % PARTICLE_INTERVAL_TICKS == 0L) {
            emitConcentrationShimmer(level);
        }
    }

    private void emitConcentrationShimmer(ServerLevel level) {
        if (level.players().isEmpty()) {
            return;
        }
        int emitted = 0;
        SubstanceRegistry substances = EarthCoreApi.substances();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (Map.Entry<Long, FluidCellMixture> entry : simulator.cellsView().entrySet()) {
            if (emitted >= MAX_PARTICLE_CELLS_PER_PULSE) {
                break;
            }
            FluidCellMixture cell = entry.getValue();
            int totalPpm = cell.totalPpm();
            if (totalPpm < FluidDiffusionSimulator.DISSIPATION_THRESHOLD_PPM) {
                continue;
            }
            long packed = entry.getKey();
            int x = FluidDiffusionSimulator.unpackX(packed);
            int y = FluidDiffusionSimulator.unpackY(packed);
            int z = FluidDiffusionSimulator.unpackZ(packed);
            cursor.set(x, y, z);

            if (!level.isLoaded(cursor)) {
                continue;
            }
            if (!hasNearbyPlayer(level, x, y, z, 32.0D)) {
                continue;
            }
            // Only emit shimmer on surface cells or near top so underwater plumes stay crisp and light
            BlockState above = level.getBlockState(cursor.above());
            boolean surfaceVisible = above.isAir() || !above.getFluidState().is(FluidTags.WATER);
            if (!surfaceVisible && level.getRandom().nextInt(4) != 0) {
                continue;
            }

            double ratio = Math.min(1.0D, totalPpm / (double) FluidCellMixture.MAX_PPM);
            // Higher concentration = more frequent & slightly larger luminous shimmer particles
            if (ratio < 0.08D && level.getRandom().nextFloat() > 0.35F) {
                continue;
            }
            int rgb = substances.blendSoluteTintRgb(cell.solutePpm());
            float scale = (float) (0.45D + 0.85D * Math.sqrt(ratio));
            int count = ratio >= 0.45D ? 3 : (ratio >= 0.12D ? 2 : 1);
            DustParticleOptions dust = new DustParticleOptions(rgb, scale);
            level.sendParticles(
                    dust,
                    x + 0.5D,
                    y + (surfaceVisible ? 0.92D : 0.55D),
                    z + 0.5D,
                    count,
                    0.30D,
                    0.08D,
                    0.30D,
                    0.01D
            );
            emitted++;
        }
    }

    private static boolean hasNearbyPlayer(ServerLevel level, int x, int y, int z, double radius) {
        double maxDistSq = radius * radius;
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - (x + 0.5D);
            double dy = player.getY() - (y + 0.5D);
            double dz = player.getZ() - (z + 0.5D);
            if (dx * dx + dy * dy + dz * dz <= maxDistSq) {
                return true;
            }
        }
        return false;
    }

    public static boolean isMiscibleWaterCell(ServerLevel level, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.isLoaded(pos)) {
            return false;
        }
        FluidState fs = level.getFluidState(pos);
        return !fs.isEmpty() && fs.is(FluidTags.WATER);
    }

    private record ServerLevelAdapter(ServerLevel level) implements FluidWorldAdapter {
        @Override
        public boolean isMiscibleFluid(int x, int y, int z) {
            return isMiscibleWaterCell(level, x, y, z);
        }

        @Override
        public double flowBias(int x, int y, int z, int dx, int dy, int dz) {
            BlockPos pos = new BlockPos(x, y, z);
            FluidState fs = level.getFluidState(pos);
            Vec3 flow = fs.getFlow(level, pos);
            double len = flow.length();
            if (len < 0.05D) {
                return 1.0D;
            }
            double dot = (flow.x * dx + flow.y * dy + flow.z * dz) / len;
            // Downstream up to 1.80x, upstream damped to 0.40x
            return Math.max(0.40D, Math.min(1.80D, 1.0D + dot * 0.80D));
        }
    }
}
