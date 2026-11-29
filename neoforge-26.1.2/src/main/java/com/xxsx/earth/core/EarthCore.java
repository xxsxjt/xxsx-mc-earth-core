package com.xxsx.earth.core;

import com.mojang.logging.LogUtils;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.EarthCoreComponents;
import com.xxsx.earth.core.fluid.WorldFluidMixtureHooks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(EarthCore.MODID)
public final class EarthCore {
    public static final String MODID = "earth_core";
    public static final String VERSION = "0.5.0";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EarthCore(IEventBus modBus) {
        EarthCoreComponents.DATA_COMPONENTS.register(modBus);
        EarthCoreContent.BLOCKS.register(modBus);
        EarthCoreContent.ITEMS.register(modBus);
        EarthCoreContent.BLOCK_ENTITIES.register(modBus);
        EarthCoreContent.CREATIVE_TABS.register(modBus);

        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks::onLevelTick);
        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks::onNeighborNotify);
        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(WorldFluidMixtureHooks.pickupPriority(), WorldFluidMixtureHooks::onBottleOrBucketSample);

        LOGGER.info("[earth_core] loaded real foundation v{} ({} substances, 3D WorldFluidMixtureField, {} deposits, ForgingPresetApi[{} presets])",
                VERSION,
                EarthCoreApi.substances().all().size(),
                EarthCoreApi.geology().catalog().size(),
                EarthCoreApi.forging().defaultPresets().size());
    }
}
