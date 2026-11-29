package com.xxsx.earth.core.client;

import com.xxsx.earth.core.EarthCore;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.EarthCoreComponents;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.forging.ForgingCraftEngine;
import com.xxsx.earth.core.forging.ForgingState;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Client-only tooltip presenter for {@link SolutionComposition} and {@link ForgingState} components.
 */
@EventBusSubscriber(modid = EarthCore.MODID, value = Dist.CLIENT)
public final class EarthCoreClient {
    private EarthCoreClient() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();

        Optional<SolutionComposition> solOpt = EarthCoreApi.fluids().readComposition(stack);
        if (solOpt.isPresent()) {
            boolean alreadyShown = false;
            for (Component line : lines) {
                if (line.getContents() instanceof TranslatableContents tc
                        && "tooltip.earth_core.solution_header".equals(tc.getKey())) {
                    alreadyShown = true;
                    break;
                }
            }
            if (!alreadyShown) {
                EarthCoreApi.fluids().appendCompositionTooltip(stack, lines::add);
            }
        }

        ForgingState forged = stack.get(EarthCoreComponents.FORGING_STATE.get());
        if (forged != null) {
            appendForgingTooltip(forged, lines);
        }
    }

    private static void appendForgingTooltip(ForgingState state, List<Component> lines) {
        ForgingCraftEngine.BladeMetrics metrics = EarthCoreApi.forgingCraft()
                .evaluate(state, EarthCoreApi.substances(), EarthCoreApi.matter());

        ChatFormatting gradeColor = switch (metrics.gradeKey()) {
            case "spirit_forged" -> ChatFormatting.AQUA;
            case "masterwork" -> ChatFormatting.LIGHT_PURPLE;
            case "refined" -> ChatFormatting.GREEN;
            case "crude" -> ChatFormatting.YELLOW;
            default -> ChatFormatting.RED;
        };

        lines.add(Component.translatable(
                "tooltip.earth_core.forge.header",
                Component.translatable("tooltip.earth_core.forge.grade." + metrics.gradeKey()),
                state.temperatureK(),
                state.temperatureK() - 273
        ).withStyle(gradeColor));

        if (!state.alloyPermille().isEmpty()) {
            StringBuilder alloyText = new StringBuilder();
            state.alloyPermille().entrySet().stream()
                    .sorted(Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).reversed())
                    .limit(4)
                    .forEach(e -> {
                        if (!alloyText.isEmpty()) {
                            alloyText.append(" · ");
                        }
                        String key = EarthCoreApi.substances().find(e.getKey())
                                .map(s -> s.displayNameKey())
                                .orElse("substance." + e.getKey().replace(':', '.'));
                        String name = Component.translatable(key).getString();
                        alloyText.append(name).append(' ').append(String.format("%.1f%%", e.getValue() / 10.0D));
                    });
            lines.add(Component.translatable("tooltip.earth_core.forge.alloy", alloyText.toString())
                    .withStyle(ChatFormatting.GRAY));
        }

        lines.add(Component.translatable(
                "tooltip.earth_core.forge.strikes",
                state.spineStrikes(),
                state.edgeStrikes(),
                state.tipStrikes(),
                state.foldingCount()
        ).withStyle(ChatFormatting.GRAY));

        if (state.quenched()) {
            Component mediumName = Component.translatable("msg.earth_core.forge.medium." + state.quenchMedium());
            Component temperTag = state.tempered()
                    ? Component.translatable("tooltip.earth_core.forge.tempered_yes").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("tooltip.earth_core.forge.tempered_no").withStyle(ChatFormatting.RED);
            if (state.quenchSpiritPpm() > 0) {
                lines.add(Component.translatable(
                        "tooltip.earth_core.forge.quench_spirit",
                        mediumName,
                        String.format("%.1f%%", state.quenchSpiritPpm() / 10_000.0D),
                        temperTag
                ).withStyle(ChatFormatting.AQUA));
            } else {
                lines.add(Component.translatable(
                        "tooltip.earth_core.forge.quench_status",
                        mediumName,
                        temperTag
                ).withStyle(ChatFormatting.YELLOW));
            }
        }

        lines.add(Component.translatable(
                "tooltip.earth_core.forge.metrics",
                String.format("%+.1f", metrics.attackBonus()),
                String.format("x%.2f", metrics.durabilityMultiplier()),
                String.format("x%.2f", metrics.qiAffinity())
        ).withStyle(ChatFormatting.GREEN));

        if (metrics.hasDefectWarning()) {
            lines.add(Component.translatable("tooltip.earth_core.forge.defect_warning", state.structuralStress())
                    .withStyle(ChatFormatting.RED));
        }
    }
}
