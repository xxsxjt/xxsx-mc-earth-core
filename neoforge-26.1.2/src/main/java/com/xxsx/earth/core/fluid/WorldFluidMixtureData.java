package com.xxsx.earth.core.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xxsx.earth.core.EarthCore;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import com.xxsx.earth.core.matter.SubstanceSpec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/**
 * Per-dimension sparse persistent storage and tick driver for the Earth Core 3D world fluid
 * solute concentration, diffusion, cross-mod contact reactions, and thermal evaporation/precipitation field.
 *
 * <p>Ordinary pure water blocks take 0 bytes and 0 CPU ticks; only blocks containing injected
 * or diffusing solutes exist in the sparse table.</p>
 */
public final class WorldFluidMixtureData extends SavedData {
    private static final int DIFFUSION_INTERVAL_TICKS = 6;
    private static final int PARTICLE_INTERVAL_TICKS = 8;
    private static final int REACTION_INTERVAL_TICKS = 12;
    private static final int THERMAL_INTERVAL_TICKS = 20;
    private static final int MAX_PARTICLE_CELLS_PER_PULSE = 48;
    private static final int MAX_REACTIONS_PER_PULSE = 24;
    private static final int MAX_THERMAL_CELLS_PER_PULSE = 32;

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

    public void replaceCell(BlockPos pos, FluidCellMixture next) {
        simulator.replaceCell(pos.getX(), pos.getY(), pos.getZ(), next);
        setDirty();
    }

    public void setCellTemperature(BlockPos pos, int tempK) {
        simulator.setCellTemperature(pos.getX(), pos.getY(), pos.getZ(), tempK);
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
        if (simulator.cellCount() > 0 && gameTime % REACTION_INTERVAL_TICKS == 0L) {
            tickFluidReactions(level);
        }
        if (simulator.cellCount() > 0 && gameTime % THERMAL_INTERVAL_TICKS == 0L) {
            tickThermalAndPrecipitation(level);
        }
        if (simulator.cellCount() > 0 && gameTime % PARTICLE_INTERVAL_TICKS == 0L) {
            emitConcentrationShimmer(level);
        }
    }

    private void tickFluidReactions(ServerLevel level) {
        List<Map.Entry<Long, FluidCellMixture>> snapshot = new ArrayList<>(simulator.cellsView().entrySet());
        int reacted = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Map.Entry<Long, FluidCellMixture> entry : snapshot) {
            if (reacted >= MAX_REACTIONS_PER_PULSE) {
                break;
            }
            FluidCellMixture cell = entry.getValue();
            if (cell.isEmpty()) {
                continue;
            }
            long packed = entry.getKey();
            int x = FluidDiffusionSimulator.unpackX(packed);
            int y = FluidDiffusionSimulator.unpackY(packed);
            int z = FluidDiffusionSimulator.unpackZ(packed);
            cursor.set(x, y, z);
            if (!level.isLoaded(cursor) || !isMiscibleWaterCell(level, x, y, z)) {
                continue;
            }
            // Include ambient ocean salt baseline if applicable so seawater + glowstone can react cleanly
            Map<String, Integer> ambientPpm = EarthCoreApi.fluids().sampleAmbientBaselinePpm(level, cursor);
            if (cell.solutePpm().size() + ambientPpm.size() < 2) {
                continue;
            }
            Optional<FluidReactionRegistry.ReactionOutcome> outcomeOpt =
                    EarthCoreApi.reactions().evaluateCell(cell, ambientPpm);
            if (outcomeOpt.isEmpty()) {
                continue;
            }
            FluidReactionRegistry.ReactionOutcome outcome = outcomeOpt.get();
            simulator.replaceCell(x, y, z, outcome.nextCell());
            setDirty();
            reacted++;

            if (outcome.precipitateItemId() != null) {
                spawnPrecipitateItem(level, cursor, outcome.precipitateItemId());
            }
            if (hasNearbyPlayer(level, x, y, z, 32.0D)) {
                DustParticleOptions dust = new DustParticleOptions(outcome.rule().tintRgb(), 1.15F);
                level.sendParticles(dust, x + 0.5D, y + 0.92D, z + 0.5D, 5, 0.28D, 0.14D, 0.28D, 0.02D);
                if (outcome.rule().deltaTempK() > 0) {
                    level.sendParticles(ParticleTypes.CLOUD, x + 0.5D, y + 1.05D, z + 0.5D, 2, 0.18D, 0.08D, 0.18D, 0.01D);
                }
                if (level.getRandom().nextInt(3) == 0) {
                    level.playSound(null, cursor, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.45F, 1.35F);
                }
            }
        }
    }

    private void tickThermalAndPrecipitation(ServerLevel level) {
        List<Map.Entry<Long, FluidCellMixture>> snapshot = new ArrayList<>(simulator.cellsView().entrySet());
        int processed = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        SubstanceRegistry substances = EarthCoreApi.substances();
        for (Map.Entry<Long, FluidCellMixture> entry : snapshot) {
            if (processed >= MAX_THERMAL_CELLS_PER_PULSE) {
                break;
            }
            FluidCellMixture cell = entry.getValue();
            if (cell.isEmpty()) {
                continue;
            }
            long packed = entry.getKey();
            int x = FluidDiffusionSimulator.unpackX(packed);
            int y = FluidDiffusionSimulator.unpackY(packed);
            int z = FluidDiffusionSimulator.unpackZ(packed);
            cursor.set(x, y, z);
            if (!level.isLoaded(cursor) || !isMiscibleWaterCell(level, x, y, z)) {
                continue;
            }

            BlockState below = level.getBlockState(cursor.below());
            boolean heated = isFluidHeatSource(below);
            int curTemp = cell.temperatureK();
            if (!heated && curTemp <= 293) {
                continue;
            }
            processed++;

            if (heated) {
                int nextTemp = Math.min(372, curTemp + 14);
                Map<String, Integer> nextPpm = new LinkedHashMap<>(cell.solutePpm());
                boolean changed = nextTemp != curTemp;
                boolean precipitatedAny = false;

                if (nextTemp >= 364) {
                    // Evaporative concentration: boiling away water concentrates dissolved solutes ~8% per pulse
                    for (Map.Entry<String, Integer> se : cell.solutePpm().entrySet()) {
                        String sid = se.getKey();
                        int ppm = se.getValue();
                        SubstanceSpec spec = substances.getOrDefaultAqueous(sid);
                        if (!spec.isWaterMiscible()) {
                            continue;
                        }
                        int concentrated = Math.min(FluidCellMixture.MAX_PPM, (int) Math.round(ppm * 1.08D));
                        int saturationPpm = Math.min(920_000, Math.max(80_000, spec.waterSolubilityPermille() * 1000));
                        Optional<String> precipItem = EarthCoreApi.itemSubstances().precipitateItemFor(sid);
                        if (concentrated >= saturationPpm && precipItem.isPresent()) {
                            int dropCost = Math.min(concentrated, 80_000);
                            int left = concentrated - dropCost;
                            if (left <= 0) {
                                nextPpm.remove(sid);
                            } else {
                                nextPpm.put(sid, left);
                            }
                            spawnPrecipitateItem(level, cursor, precipItem.get());
                            precipitatedAny = true;
                            changed = true;
                        } else if (concentrated != ppm) {
                            nextPpm.put(sid, concentrated);
                            changed = true;
                        }
                    }
                    if (hasNearbyPlayer(level, x, y, z, 28.0D)) {
                        level.sendParticles(ParticleTypes.CLOUD, x + 0.5D, y + 1.05D, z + 0.5D, 2, 0.22D, 0.10D, 0.22D, 0.015D);
                        if (precipitatedAny) {
                            level.playSound(null, cursor, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.55F, 1.4F);
                        }
                    }
                }
                if (changed) {
                    simulator.replaceCell(x, y, z, new FluidCellMixture(nextPpm, nextTemp));
                    setDirty();
                }
            } else if (curTemp > 293) {
                int cooled = Math.max(293, curTemp - 4);
                simulator.setCellTemperature(x, y, z, cooled);
                setDirty();
            }
        }
    }

    private static boolean isFluidHeatSource(BlockState state) {
        return state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.LAVA)
                || state.is(Blocks.LAVA_CAULDRON);
    }

    private static void spawnPrecipitateItem(ServerLevel level, BlockPos pos, String itemIdStr) {
        Identifier id = Identifier.tryParse(itemIdStr);
        if (id == null) {
            return;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) {
            return;
        }
        ItemEntity drop = new ItemEntity(
                level,
                pos.getX() + 0.5D,
                pos.getY() + 1.05D,
                pos.getZ() + 0.5D,
                new ItemStack(item, 1)
        );
        drop.setDeltaMovement(0.0D, 0.16D, 0.0D);
        drop.setPickUpDelay(10);
        level.addFreshEntity(drop);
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
            BlockState above = level.getBlockState(cursor.above());
            boolean surfaceVisible = above.isAir() || !above.getFluidState().is(FluidTags.WATER);
            if (!surfaceVisible && level.getRandom().nextInt(4) != 0) {
                continue;
            }
            double ratio = Math.min(1.0D, totalPpm / (double) FluidCellMixture.MAX_PPM);
            if (ratio < 0.08D && level.getRandom().nextFloat() > 0.35F) {
                continue;
            }
            int tintRgb = substances.blendSoluteTintRgb(cell.solutePpm());
            float scale = (float) Math.max(0.55D, Math.min(1.35D, 0.55D + ratio * 0.80D));
            int count = ratio >= 0.45D ? 3 : (ratio >= 0.15D ? 2 : 1);
            DustParticleOptions dust = new DustParticleOptions(tintRgb, scale);
            level.sendParticles(
                    dust,
                    x + 0.5D,
                    y + (surfaceVisible ? 0.90D : 0.50D),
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
        public boolean isPositionLoaded(int x, int y, int z) {
            return level.isLoaded(new BlockPos(x, y, z));
        }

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
            return Math.max(0.40D, Math.min(1.80D, 1.0D + dot * 0.80D));
        }
    }
}
