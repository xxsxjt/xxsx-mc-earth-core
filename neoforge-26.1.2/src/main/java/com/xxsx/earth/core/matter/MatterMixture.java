package com.xxsx.earth.core.matter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mass-conserving multi-component substance mixture (solid, powder, molten metal, or slurry).
 * All component amounts are stored in integer milligrams (mg) for exact mass conservation.
 */
public record MatterMixture(
        SubstancePhase phase,
        Map<String, Long> componentMg,
        int temperatureK
) {
    public MatterMixture {
        phase = phase == null ? SubstancePhase.SOLID : phase;
        Map<String, Long> clean = new LinkedHashMap<>();
        if (componentMg != null) {
            for (Map.Entry<String, Long> e : componentMg.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null && e.getValue() > 0L) {
                    clean.put(e.getKey(), e.getValue());
                }
            }
        }
        componentMg = Collections.unmodifiableMap(clean);
        temperatureK = Math.max(1, temperatureK);
    }

    public static MatterMixture single(String substanceId, SubstancePhase phase, long massMg, int temperatureK) {
        if (massMg <= 0L) {
            return new MatterMixture(phase, Map.of(), temperatureK);
        }
        return new MatterMixture(phase, Map.of(substanceId, massMg), temperatureK);
    }

    public long totalMassMg() {
        long sum = 0L;
        for (long v : componentMg.values()) {
            sum += v;
        }
        return sum;
    }

    public double fractionOf(String substanceId) {
        long total = totalMassMg();
        if (total <= 0L) {
            return 0.0D;
        }
        return componentMg.getOrDefault(substanceId, 0L) / (double) total;
    }

    public int permilleOf(String substanceId) {
        return (int) Math.round(fractionOf(substanceId) * 1000.0D);
    }
}
