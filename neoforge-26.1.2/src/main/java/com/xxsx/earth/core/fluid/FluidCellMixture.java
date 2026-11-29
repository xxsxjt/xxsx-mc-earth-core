package com.xxsx.earth.core.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xxsx.earth.core.component.SolutionComposition;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sparse per-block fluid solute state stored in {@link WorldFluidMixtureData}.
 * Concentrations are tracked in integer parts-per-million (ppm):
 * 1,000,000 ppm = 100.000% (= 1,000 permille = 1 full bucket equivalent of pure solute),
 * 10,000 ppm = 1.0%, 1,000 ppm = 0.1%.
 */
public record FluidCellMixture(
        Map<String, Integer> solutePpm,
        int temperatureK
) {
    public static final int MAX_PPM = 1_000_000;
    public static final FluidCellMixture EMPTY = new FluidCellMixture(Map.of(), 293);

    public static final Codec<FluidCellMixture> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                    .optionalFieldOf("solute_ppm", Map.of())
                    .forGetter(FluidCellMixture::solutePpm),
            Codec.INT.optionalFieldOf("temperature_k", 293)
                    .forGetter(FluidCellMixture::temperatureK)
    ).apply(inst, FluidCellMixture::new));

    public FluidCellMixture {
        Map<String, Integer> clean = new LinkedHashMap<>();
        if (solutePpm != null) {
            for (Map.Entry<String, Integer> e : solutePpm.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null && e.getValue() > 0) {
                    clean.put(e.getKey(), Math.min(MAX_PPM, e.getValue()));
                }
            }
        }
        solutePpm = Collections.unmodifiableMap(clean);
        temperatureK = Math.max(1, temperatureK);
    }

    public boolean isEmpty() {
        return solutePpm.isEmpty();
    }

    public int ppmOf(String soluteId) {
        return solutePpm.getOrDefault(soluteId, 0);
    }

    public int permilleOf(String soluteId) {
        return Math.min(1000, (int) Math.round(ppmOf(soluteId) / 1000.0D));
    }

    public int totalPpm() {
        long sum = 0L;
        for (int v : solutePpm.values()) {
            sum += v;
        }
        return (int) Math.min(MAX_PPM, sum);
    }

    public FluidCellMixture withAdded(String soluteId, int deltaPpm, int incomingTempK) {
        if (soluteId == null || soluteId.isBlank() || deltaPpm == 0) {
            return this;
        }
        Map<String, Integer> next = new LinkedHashMap<>(solutePpm);
        int cur = next.getOrDefault(soluteId, 0);
        int updated = Math.max(0, Math.min(MAX_PPM, cur + deltaPpm));
        if (updated <= 0) {
            next.remove(soluteId);
        } else {
            next.put(soluteId, updated);
        }
        int nextTemp = temperatureK;
        if (deltaPpm > 0 && incomingTempK > 0) {
            double weight = Math.min(0.65D, deltaPpm / (double) MAX_PPM);
            nextTemp = (int) Math.round(temperatureK * (1.0D - weight) + incomingTempK * weight);
        }
        return new FluidCellMixture(next, nextTemp);
    }

    public FluidCellMixture withReplacedPpm(String soluteId, int newPpm) {
        Map<String, Integer> next = new LinkedHashMap<>(solutePpm);
        if (newPpm <= 0) {
            next.remove(soluteId);
        } else {
            next.put(soluteId, Math.min(MAX_PPM, newPpm));
        }
        return new FluidCellMixture(next, temperatureK);
    }

    public SolutionComposition toSolutionComposition(String solventId, int volumeMb) {
        Map<String, Integer> permille = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : solutePpm.entrySet()) {
            int pm = Math.max(1, (int) Math.round(e.getValue() / 1000.0D));
            if (e.getValue() >= 500) {
                permille.put(e.getKey(), Math.min(1000, pm));
            }
        }
        return new SolutionComposition(solventId, permille, volumeMb, temperatureK);
    }
}
