package com.xxsx.earth.core;

import com.mojang.logging.LogUtils;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.EarthCoreComponents;
import com.xxsx.earth.core.fluid.WorldFluidMixtureHooks;
import com.xxsx.earth.core.forging.WorldForgingHooks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(EarthCore.MODID)
public final class EarthCore {
    public static final String MODID = "earth_core";
    public static final String VERSION = "0.7.4";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EarthCore(IEventBus modBus) {
        EarthCoreComponents.DATA_COMPONENTS.register(modBus);
        EarthCoreContent.BLOCKS.register(modBus);
        EarthCoreContent.ITEMS.register(modBus);
        EarthCoreContent.BLOCK_ENTITIES.register(modBus);
        EarthCoreContent.CREATIVE_TABS.register(modBus);

        // 3D World Fluid Diffusion, Dissolution, Reactions & Sampling hooks
        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks::onLevelTick);
        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks::onNeighborNotify);
        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks.pickupPriority(), WorldFluidMixtureHooks::onBottleOrBucketSample);

        // Thin-core boundary (v0.7.3): active world forging interactions (heating, anvil folding/hammering, quenching)
        // are owned by the standalone Earth: Forging (earth_forging) discipline mod. Core only keeps passive
        // evaluation/cooling/inheritance for items that already carry a ForgingState data component.
        NeoForge.EVENT_BUS.addListener(WorldForgingHooks::onPlayerTickCooling);
        NeoForge.EVENT_BUS.addListener(WorldForgingHooks::onItemCrafted);
        NeoForge.EVENT_BUS.addListener(WorldForgingHooks::onLivingIncomingDamage);

        LOGGER.info("[earth_core] loaded foundation v{} ({} substances, {} item-substance profiles, {} fluid reactions, freeform ForgingCraftEngine, {} deposits)",
                VERSION,
                EarthCoreApi.substances().all().size(),
                EarthCoreApi.itemSubstances().all().size(),
                EarthCoreApi.reactions().all().size(),
                EarthCoreApi.geology().catalog().size());
    }
}
