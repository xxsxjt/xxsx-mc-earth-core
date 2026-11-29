package com.xxsx.earth.core.client;

import com.xxsx.earth.core.EarthCore;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.SolutionComposition;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Client-only tooltip enrichment so ANY vanilla or addon container carrying a
 * {@link SolutionComposition} component (such as seawater bottles/buckets or diffused water)
 * displays its exact solute breakdown without duplicating tooltips already rendered by addons.
 */
@EventBusSubscriber(modid = EarthCore.MODID, value = Dist.CLIENT)
public final class EarthCoreClient {
    private EarthCoreClient() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Optional<SolutionComposition> opt = EarthCoreApi.fluids().readComposition(stack);
        if (opt.isEmpty()) {
            return;
        }
        List<Component> lines = event.getToolTip();
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents tc
                    && "tooltip.earth_core.solution_header".equals(tc.getKey())) {
                return; // Already rendered by an addon tooltip handler
            }
        }
        EarthCoreApi.fluids().appendCompositionTooltip(stack, lines::add);
    }
}
