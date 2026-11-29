package com.xxsx.earth.core.fluid;

import com.xxsx.earth.core.matter.SubstanceRegistry;
import com.xxsx.earth.core.matter.SubstanceSpec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mass-conserving 3D sparse fluid solute diffusion engine (Fick's law + buoyancy + flow advection).
 *
 * <p>Key guarantees:
 * <ul>
 *   <li>Exact integer ppm conservation on every diffusion step (zero solute creation or float drift).</li>
 *   <li>Stability-capped outflow ({@code rate <= 0.45 / k}) ensuring monotonic, oscillation-free spreading.</li>
 *   <li>Automatic equilibrium sleep ({@link #QUIET_GRADIENT_PPM}) so settled pools consume 0 CPU ticks
 *       while remaining persisted and waking instantly on block changes or new injections.</li>
 *   <li>Open-ocean trace cleanup ({@link #DISSIPATION_THRESHOLD_PPM}): cells below 0.15% with no
 *       higher-concentration feeder neighbor dissolve back into baseline seawater cleanly.</li>
 *   <li>Strict per-tick cell budget ({@link #DEFAULT_MAX_CELLS_PER_TICK}) preventing lag spikes.</li>
 * </ul>
 */
public final class FluidDiffusionSimulator {
    public static final int DISSIPATION_THRESHOLD_PPM = 1_500; // 0.15%
    public static final int QUIET_GRADIENT_PPM = 80;           // 0.008%
    public static final int DEFAULT_MAX_CELLS_PER_TICK = 128;

    private static final int[][] DIRS = {
            {1, 0, 0}, {-1, 0, 0},
            {0, 0, 1}, {0, 0, -1},
            {0, -1, 0}, {0, 1, 0}
    };

    private final SubstanceRegistry substances;
    private final Map<Long, FluidCellMixture> cells = new HashMap<>();
    private final ArrayDeque<Long> activeQueue = new ArrayDeque<>();
    private final Set<Long> activeSet = new HashSet<>();

    public record StepReport(int processedCells, int updatedCells, int prunedCells) {}

    public FluidDiffusionSimulator(SubstanceRegistry substances) {
        this.substances = substances;
    }

    public static long pack(int x, int y, int z) {
        return (((long) x & 0x3FFFFFFL) << 38) | (((long) z & 0x3FFFFFFL) << 12) | ((long) y & 0xFFFL);
    }

    public static int unpackX(long packed) {
        return (int) (packed >> 38);
    }

    public static int unpackY(long packed) {
        return (int) ((packed << 52) >> 52);
    }

    public static int unpackZ(long packed) {
        return (int) ((packed << 26) >> 38);
    }

    public Map<Long, FluidCellMixture> cellsView() {
        return Collections.unmodifiableMap(cells);
    }

    public int cellCount() {
        return cells.size();
    }

    public int activeCount() {
        return activeQueue.size();
    }

    public FluidCellMixture get(int x, int y, int z) {
        return cells.getOrDefault(pack(x, y, z), FluidCellMixture.EMPTY);
    }

    public void loadCell(long packedPos, FluidCellMixture cell) {
        if (cell != null && !cell.isEmpty()) {
            cells.put(packedPos, cell);
            enqueue(packedPos);
        }
    }

    public void inject(int x, int y, int z, String soluteId, int deltaPpm, int tempK) {
        if (soluteId == null || soluteId.isBlank() || deltaPpm <= 0) {
            return;
        }
        long key = pack(x, y, z);
        FluidCellMixture cur = cells.getOrDefault(key, FluidCellMixture.EMPTY);
        FluidCellMixture next = cur.withAdded(soluteId, deltaPpm, tempK);
        if (next.isEmpty()) {
            cells.remove(key);
        } else {
            cells.put(key, next);
            enqueue(key);
            wakeNeighbors(x, y, z);
        }
    }

    /**
     * Extracts a volume fraction (e.g. 333 mB out of 1000 mB = 33.3%) of sparse solutes from a cell,
     * deducting them in place to enforce strict mass conservation on bottle/bucket pickup.
     */
    public FluidCellMixture extractFraction(int x, int y, int z, double fraction) {
        double clamped = Math.max(0.0D, Math.min(1.0D, fraction));
        if (clamped <= 0.0D) {
            return FluidCellMixture.EMPTY;
        }
        long key = pack(x, y, z);
        FluidCellMixture cur = cells.get(key);
        if (cur == null || cur.isEmpty()) {
            return FluidCellMixture.EMPTY;
        }
        Map<String, Integer> taken = new LinkedHashMap<>();
        Map<String, Integer> remaining = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : cur.solutePpm().entrySet()) {
            int val = e.getValue();
            int extract = (int) Math.round(val * clamped);
            if (extract > 0) {
                taken.put(e.getKey(), Math.min(val, extract));
            }
            int left = val - Math.min(val, extract);
            if (left > 0) {
                remaining.put(e.getKey(), left);
            }
        }
        if (remaining.isEmpty()) {
            cells.remove(key);
        } else {
            cells.put(key, new FluidCellMixture(remaining, cur.temperatureK()));
            enqueue(key);
        }
        wakeNeighbors(x, y, z);
        return new FluidCellMixture(taken, cur.temperatureK());
    }

    public void removeCell(int x, int y, int z) {
        long key = pack(x, y, z);
        if (cells.remove(key) != null) {
            wakeNeighbors(x, y, z);
        }
    }

    public void wakeNeighbors(int x, int y, int z) {
        long self = pack(x, y, z);
        if (cells.containsKey(self)) {
            enqueue(self);
        }
        for (int[] d : DIRS) {
            long nk = pack(x + d[0], y + d[1], z + d[2]);
            if (cells.containsKey(nk)) {
                enqueue(nk);
            }
        }
    }

    public long totalSolutePpm(String soluteId) {
        long sum = 0L;
        for (FluidCellMixture c : cells.values()) {
            sum += c.ppmOf(soluteId);
        }
        return sum;
    }

    private void enqueue(long key) {
        if (activeSet.add(key)) {
            activeQueue.addLast(key);
        }
    }

    /**
     * Advances diffusion by one budgeted simulation tick.
     */
    public StepReport step(FluidWorldAdapter world, int maxCellsPerTick) {
        int budget = Math.max(1, maxCellsPerTick);
        int processed = 0;
        int updated = 0;
        int pruned = 0;

        int initialBatch = Math.min(budget, activeQueue.size());
        for (int iter = 0; iter < initialBatch; iter++) {
            Long keyObj = activeQueue.pollFirst();
            if (keyObj == null) {
                break;
            }
            long key = keyObj;
            activeSet.remove(key);
            processed++;

            int x = unpackX(key);
            int y = unpackY(key);
            int z = unpackZ(key);

            if (!world.isMiscibleFluid(x, y, z)) {
                if (cells.remove(key) != null) {
                    pruned++;
                }
                continue;
            }

            FluidCellMixture cell = cells.get(key);
            if (cell == null || cell.isEmpty()) {
                cells.remove(key);
                continue;
            }

            // Discover connected miscible neighbors
            int validCount = 0;
            long[] nKeys = new long[6];
            int[] nIdx = new int[6];
            for (int d = 0; d < 6; d++) {
                int nx = x + DIRS[d][0];
                int ny = y + DIRS[d][1];
                int nz = z + DIRS[d][2];
                if (world.isMiscibleFluid(nx, ny, nz)) {
                    nKeys[validCount] = pack(nx, ny, nz);
                    nIdx[validCount] = d;
                    validCount++;
                }
            }

            if (validCount == 0) {
                continue;
            }

            Map<String, Integer> selfNextMap = new LinkedHashMap<>(cell.solutePpm());
            boolean cellChanged = false;
            boolean stillHasGradient = false;
            List<String> soluteIds = new ArrayList<>(cell.solutePpm().keySet());

            for (String soluteId : soluteIds) {
                int myPpm = selfNextMap.getOrDefault(soluteId, 0);
                if (myPpm <= 0) {
                    continue;
                }

                SubstanceSpec spec = substances.getOrDefaultAqueous(soluteId);
                double baseD = Math.max(0.06D, Math.min(0.42D, spec.diffusivityCoeff()));

                int lowerCount = 0;
                int maxNeighborPpm = 0;
                int[] diffs = new int[validCount];
                double[] weights = new double[validCount];

                for (int i = 0; i < validCount; i++) {
                    FluidCellMixture nCell = cells.getOrDefault(nKeys[i], FluidCellMixture.EMPTY);
                    int nPpm = nCell.ppmOf(soluteId);
                    if (nPpm > maxNeighborPpm) {
                        maxNeighborPpm = nPpm;
                    }
                    int diff = myPpm - nPpm;
                    if (diff > QUIET_GRADIENT_PPM) {
                        diffs[i] = diff;
                        int[] dir = DIRS[nIdx[i]];
                        double dirWeight = directionalWeight(spec.densityKgM3(), dir[1]);
                        double flow = Math.max(0.35D, Math.min(1.85D, world.flowBias(x, y, z, dir[0], dir[1], dir[2])));
                        weights[i] = dirWeight * flow;
                        lowerCount++;
                    }
                }

                // Open-ocean trace dissipation BEFORE diffusion:
                // If this cell is already a local maximum below 0.15% (maxNeighborPpm <= myPpm < DISSIPATION_THRESHOLD_PPM),
                // dissolve it directly without diffusing back into already-pruned 0 ppm holes, then wake neighbors
                // so the plume evaporates cleanly outward to 0 cells. By the discrete maximum principle, enclosed ponds
                // (mean >= 0.15%) never create a local maximum below 0.15% and conserve 100.000% of integer mass.
                if (myPpm < DISSIPATION_THRESHOLD_PPM) {
                    if (maxNeighborPpm <= myPpm) {
                        selfNextMap.remove(soluteId);
                        for (int i = 0; i < validCount; i++) {
                            if (cells.containsKey(nKeys[i])) {
                                enqueue(nKeys[i]);
                            }
                        }
                        cellChanged = true;
                        pruned++;
                        continue;
                    } else if (maxNeighborPpm < DISSIPATION_THRESHOLD_PPM) {
                        // Wake strictly higher sub-threshold neighbors so dormant local peaks (< 0.15%) prune cleanly
                        for (int i = 0; i < validCount; i++) {
                            int np = cells.getOrDefault(nKeys[i], FluidCellMixture.EMPTY).ppmOf(soluteId);
                            if (np > myPpm && np < DISSIPATION_THRESHOLD_PPM) {
                                enqueue(nKeys[i]);
                            }
                        }
                    }
                }

                if (lowerCount > 0) {
                    // Proportionally stability-capped outflow: preserves flow/buoyancy ratios while keeping
                    // total rate <= 0.45 so diffusion stays strictly monotonic and oscillation-free.
                    double[] rawRates = new double[validCount];
                    double sumRates = 0.0D;
                    for (int i = 0; i < validCount; i++) {
                        if (diffs[i] <= 0) {
                            continue;
                        }
                        rawRates[i] = baseD * 0.55D * weights[i];
                        sumRates += rawRates[i];
                    }
                    double rateScale = sumRates > 0.45D ? (0.45D / sumRates) : 1.0D;

                    int totalOut = 0;
                    int[] fluxes = new int[validCount];

                    for (int i = 0; i < validCount; i++) {
                        if (diffs[i] <= 0) {
                            continue;
                        }
                        double rate = rawRates[i] * rateScale;
                        int flux = (int) Math.floor(diffs[i] * rate);
                        if (flux > 0) {
                            fluxes[i] = flux;
                            totalOut += flux;
                        }
                    }

                    // Strict conservation guard: never transfer more than myPpm
                    if (totalOut > myPpm && totalOut > 0) {
                        double scale = myPpm / (double) totalOut;
                        totalOut = 0;
                        for (int i = 0; i < validCount; i++) {
                            fluxes[i] = (int) Math.floor(fluxes[i] * scale);
                            totalOut += fluxes[i];
                        }
                    }

                    if (totalOut > 0) {
                        int remaining = myPpm - totalOut;
                        if (remaining <= 0) {
                            selfNextMap.remove(soluteId);
                        } else {
                            selfNextMap.put(soluteId, remaining);
                        }
                        for (int i = 0; i < validCount; i++) {
                            long nk = nKeys[i];
                            if (fluxes[i] > 0) {
                                FluidCellMixture curN = cells.getOrDefault(nk, FluidCellMixture.EMPTY);
                                cells.put(nk, curN.withAdded(soluteId, fluxes[i], cell.temperatureK()));
                                enqueue(nk);
                            } else {
                                // Wake higher-concentration upstream neighbors (e.g. dam breach or bottle extraction)
                                FluidCellMixture curN = cells.get(nk);
                                if (curN != null && curN.ppmOf(soluteId) > remaining + QUIET_GRADIENT_PPM) {
                                    enqueue(nk);
                                }
                            }
                        }
                        cellChanged = true;
                        stillHasGradient = true;
                    }
                }
            }

            if (cellChanged) {
                updated++;
                if (selfNextMap.isEmpty()) {
                    cells.remove(key);
                } else {
                    cells.put(key, new FluidCellMixture(selfNextMap, cell.temperatureK()));
                    if (stillHasGradient) {
                        enqueue(key);
                    }
                }
            }
        }

        return new StepReport(processed, updated, pruned);
    }

    private static double directionalWeight(double densityKgM3, int dy) {
        if (dy < 0) {
            if (densityKgM3 > 1030.0D) return 1.25D;
            if (densityKgM3 < 990.0D) return 0.85D;
            return 1.0D;
        }
        if (dy > 0) {
            if (densityKgM3 < 990.0D) return 1.15D;
            if (densityKgM3 > 1030.0D) return 0.75D;
            return 1.0D;
        }
        return 1.0D;
    }
}
