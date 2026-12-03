package com.xxsx.earth.core.fluid;

import com.xxsx.earth.core.matter.SubstanceRegistry;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * Cross-mod aqueous/contact chemical & supernatural reaction registry.
 *
 * <p>When two solutes coexist in the same world fluid cell above their threshold ppm
 * (and optional minimum temperature), the reaction consumes reactants and produces
 * product solutes, thermal energy (exothermic/endothermic), and optional precipitates.</p>
 */
public final class FluidReactionRegistry {

    public record FluidReactionRule(
            String id,
            String reactantA,
            int minPpmA,
            String reactantB,
            int minPpmB,
            int consumePpmA,
            int consumePpmB,
            @Nullable String productSoluteId,
            int productPpm,
            int minTempK,
            int deltaTempK,
            @Nullable String precipitateItemId,
            int tintRgb) {

        public FluidReactionRule {
            id = (id == null || id.isBlank()) ? "earth_core:unnamed_reaction" : id.trim();
            minPpmA = Math.max(1, minPpmA);
            minPpmB = Math.max(1, minPpmB);
            consumePpmA = Math.max(0, consumePpmA);
            consumePpmB = Math.max(0, consumePpmB);
            productPpm = Math.max(0, productPpm);
            minTempK = Math.max(1, minTempK);
            tintRgb = tintRgb & 0xFFFFFF;
        }
    }

    public record ReactionOutcome(
            FluidReactionRule rule,
            FluidCellMixture nextCell,
            @Nullable String precipitateItemId) {}

    private final Map<String, FluidReactionRule> rules = new ConcurrentHashMap<>();

    public FluidReactionRegistry() {
        registerBuiltIns();
    }

    private void registerBuiltIns() {
        // Redstone + Spirit Qi -> Exothermic Resonant Qi-Redstone Flux (bridges vanilla anomaly & Xuanxue!)
        // Magic Liquid Aether + Xuanxue Spirit Qi -> Harmonic Endothermic Stabilization
        register(new FluidReactionRule(
                "earth_core:aether_qi_harmonic",
                "earth_magic:liquid_aether", 25_000,
                SubstanceRegistry.SPIRIT_QI, 25_000,
                12_000, 12_000,
                SubstanceRegistry.RESONANT_FLUX, 22_000,
                273, -6,
                null,
                0x8C9EFF
        ));
        // Theology Holy Water + Redstone -> Consecrated Purification (clears chaotic redstone solute)
        register(new FluidReactionRule(
                "earth_core:holy_redstone_purification",
                "earth_theology:holy_water", 20_000,
                "minecraft:redstone", 20_000,
                8_000, 18_000,
                null, 0,
                273, 4,
                null,
                0xFFF59D
        ));
        register(new FluidReactionRule(
                "earth_core:redstone_qi_resonance",
                "minecraft:redstone", 30_000,
                SubstanceRegistry.SPIRIT_QI, 30_000,
                20_000, 15_000,
                SubstanceRegistry.RESONANT_FLUX, 32_000,
                275, 14,
                null,
                0xE85CFF
        ));
        // Glowstone + Salt (Brine) -> Warm luminescent mineral suspension
        register(new FluidReactionRule(
                "earth_core:brine_glow_luminescence",
                "minecraft:glowstone", 30_000,
                SubstanceRegistry.SALT, 25_000,
                15_000, 10_000,
                SubstanceRegistry.RESONANT_FLUX, 18_000,
                280, 6,
                null,
                0xFFE680
        ));
    }

    public void register(FluidReactionRule rule) {
        if (rule != null && rule.id() != null) {
            rules.put(rule.id(), rule);
        }
    }

    public Collection<FluidReactionRule> all() {
        return Collections.unmodifiableCollection(rules.values());
    }

    /**
     * Evaluates the first applicable reaction rule on a cell (including optional ambient baseline solutes
     * like ocean salt) and returns the mass-conserving updated cell state.
     */
    public Optional<ReactionOutcome> evaluateCell(FluidCellMixture cell, Map<String, Integer> ambientBaselinePpm) {
        if (cell == null || cell.isEmpty()) {
            return Optional.empty();
        }
        for (FluidReactionRule rule : rules.values()) {
            if (cell.temperatureK() < rule.minTempK()) {
                continue;
            }
            int sparseA = cell.ppmOf(rule.reactantA());
            int sparseB = cell.ppmOf(rule.reactantB());
            int effA = sparseA + (ambientBaselinePpm == null ? 0 : ambientBaselinePpm.getOrDefault(rule.reactantA(), 0));
            int effB = sparseB + (ambientBaselinePpm == null ? 0 : ambientBaselinePpm.getOrDefault(rule.reactantB(), 0));
            if (effA < rule.minPpmA() || effB < rule.minPpmB()) {
                continue;
            }
            // At least one reactant must be in the sparse cell so infinite ambient ocean never self-reacts endlessly
            if (sparseA <= 0 && sparseB <= 0) {
                continue;
            }
            Map<String, Integer> nextMap = new LinkedHashMap<>(cell.solutePpm());
            if (sparseA > 0 && rule.consumePpmA() > 0) {
                int remA = sparseA - Math.min(sparseA, rule.consumePpmA());
                if (remA <= 0) nextMap.remove(rule.reactantA());
                else nextMap.put(rule.reactantA(), remA);
            }
            if (sparseB > 0 && rule.consumePpmB() > 0) {
                int remB = sparseB - Math.min(sparseB, rule.consumePpmB());
                if (remB <= 0) nextMap.remove(rule.reactantB());
                else nextMap.put(rule.reactantB(), remB);
            }
            if (rule.productSoluteId() != null && rule.productPpm() > 0) {
                int curP = nextMap.getOrDefault(rule.productSoluteId(), 0);
                nextMap.put(rule.productSoluteId(), Math.min(FluidCellMixture.MAX_PPM, curP + rule.productPpm()));
            }
            int nextTemp = Math.max(250, Math.min(1200, cell.temperatureK() + rule.deltaTempK()));
            return Optional.of(new ReactionOutcome(
                    rule,
                    new FluidCellMixture(nextMap, nextTemp),
                    rule.precipitateItemId()
            ));
        }
        return Optional.empty();
    }
}
