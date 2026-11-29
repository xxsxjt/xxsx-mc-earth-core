package com.xxsx.earth.core.forging;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Persistent freeform metallurgy & bladesmithing state carried as a DataComponent on
 * metal blanks, ingots, weapons, and supernatural implements.
 *
 * <p>Records the exact mass-conserving alloy composition (in permille), live workpiece
 * temperature, zone-by-zone anvil strike history, world-fluid quench medium & captured
 * solute concentration, post-quench tempering cycles, and accumulated cold-work/thermal stress.</p>
 */
public record ForgingState(
        Map<String, Integer> alloyPermille,
        int temperatureK,
        int spineStrikes,
        int edgeStrikes,
        int tipStrikes,
        boolean quenched,
        String quenchMedium,
        int quenchSpiritPpm,
        boolean tempered,
        int temperCycles,
        int structuralStress,
        int foldingCount) {

    public static final int AMBIENT_TEMP_K = 293;

    public static final Codec<ForgingState> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("alloy_permille", Map.of("earth_core:iron", 1000))
                    .forGetter(ForgingState::alloyPermille),
            Codec.INT.optionalFieldOf("temperature_k", AMBIENT_TEMP_K).forGetter(ForgingState::temperatureK),
            Codec.INT.optionalFieldOf("spine_strikes", 0).forGetter(ForgingState::spineStrikes),
            Codec.INT.optionalFieldOf("edge_strikes", 0).forGetter(ForgingState::edgeStrikes),
            Codec.INT.optionalFieldOf("tip_strikes", 0).forGetter(ForgingState::tipStrikes),
            Codec.BOOL.optionalFieldOf("quenched", false).forGetter(ForgingState::quenched),
            Codec.STRING.optionalFieldOf("quench_medium", "none").forGetter(ForgingState::quenchMedium),
            Codec.INT.optionalFieldOf("quench_spirit_ppm", 0).forGetter(ForgingState::quenchSpiritPpm),
            Codec.BOOL.optionalFieldOf("tempered", false).forGetter(ForgingState::tempered),
            Codec.INT.optionalFieldOf("temper_cycles", 0).forGetter(ForgingState::temperCycles),
            Codec.INT.optionalFieldOf("structural_stress", 0).forGetter(ForgingState::structuralStress),
            Codec.INT.optionalFieldOf("folding_count", 0).forGetter(ForgingState::foldingCount)
    ).apply(inst, ForgingState::new));

    public static final StreamCodec<ByteBuf, ForgingState> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public ForgingState {
        Map<String, Integer> clean = new LinkedHashMap<>();
        if (alloyPermille != null) {
            for (Map.Entry<String, Integer> e : alloyPermille.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null && e.getValue() > 0) {
                    clean.put(e.getKey().trim(), Math.min(1000, e.getValue()));
                }
            }
        }
        if (clean.isEmpty()) {
            clean.put("earth_core:iron", 1000);
        }
        alloyPermille = Collections.unmodifiableMap(clean);
        temperatureK = Math.max(250, Math.min(2400, temperatureK));
        spineStrikes = Math.max(0, Math.min(32, spineStrikes));
        edgeStrikes = Math.max(0, Math.min(32, edgeStrikes));
        tipStrikes = Math.max(0, Math.min(32, tipStrikes));
        quenchMedium = (quenchMedium == null || quenchMedium.isBlank()) ? "none" : quenchMedium.trim();
        quenchSpiritPpm = Math.max(0, Math.min(1_000_000, quenchSpiritPpm));
        temperCycles = Math.max(0, Math.min(8, temperCycles));
        structuralStress = Math.max(0, Math.min(100, structuralStress));
        foldingCount = Math.max(0, Math.min(32, foldingCount));
    }

    public static ForgingState ofAlloy(Map<String, Integer> permille) {
        return new ForgingState(permille, AMBIENT_TEMP_K, 0, 0, 0, false, "none", 0, false, 0, 0, 0);
    }

    public int totalStrikes() {
        return spineStrikes + edgeStrikes + tipStrikes;
    }

    public int permilleOf(String substanceId) {
        return alloyPermille.getOrDefault(substanceId, 0);
    }

    public boolean isHotForForging() {
        return temperatureK >= 880;
    }

    public boolean isHotForQuench() {
        return temperatureK >= 950;
    }

    public ForgingState withTemperature(int nextTempK) {
        return new ForgingState(
                alloyPermille, nextTempK, spineStrikes, edgeStrikes, tipStrikes,
                quenched, quenchMedium, quenchSpiritPpm, tempered, temperCycles, structuralStress, foldingCount
        );
    }
}
