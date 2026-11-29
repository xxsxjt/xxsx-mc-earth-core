package com.xxsx.earth.core.api.v1;

import com.xxsx.earth.core.fluid.FluidReactionRegistry;
import com.xxsx.earth.core.forging.ForgingCraftEngine;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixtureEngine;
import com.xxsx.earth.core.matter.SubstanceRegistry;

/**
 * Stable v1 cross-mod facade for The Earth Core (earth_core).
 * Provides real shared runtime physics, substance, world fluid diffusion, and material engines
 * consumed by earth_geography, earth_xuanxue, earth_chemistry, earth_engineering, earth_life_sciences,
 * earth_magic, earth_theology, etc.
 */
public final class EarthCoreApi {
    private static final SubstanceRegistry SUBSTANCES = new SubstanceRegistry();
    private static final MatterMixtureEngine MATTER = new MatterMixtureEngine(SUBSTANCES);
    private static final ItemSubstanceRegistry ITEM_SUBSTANCES = new ItemSubstanceRegistry();
    private static final FluidReactionRegistry REACTIONS = new FluidReactionRegistry();
    private static final ForgingCraftEngine FORGING_CRAFT = new ForgingCraftEngine();
    private static final GeologyQueryApi GEOLOGY = new GeologyQueryApi();
    private static final ThermalUnitsApi THERMAL = new ThermalUnitsApi();
    private static final MaterialPropertyApi MATERIALS = new MaterialPropertyApi();
    private static final RealitySupportApi SUPPORT = new RealitySupportApi();
    private static final FluidMixtureApi FLUIDS = new FluidMixtureApi();
    private static final ForgingPresetApi FORGING = new ForgingPresetApi();
    private static final AddonCompatApi COMPAT = new AddonCompatApi();

    private EarthCoreApi() {}

    public static SubstanceRegistry substances() { return SUBSTANCES; }
    public static MatterMixtureEngine matter() { return MATTER; }
    public static ItemSubstanceRegistry itemSubstances() { return ITEM_SUBSTANCES; }
    public static FluidReactionRegistry reactions() { return REACTIONS; }
    public static ForgingCraftEngine forgingCraft() { return FORGING_CRAFT; }
    public static GeologyQueryApi geology() { return GEOLOGY; }
    public static ThermalUnitsApi thermal() { return THERMAL; }
    public static MaterialPropertyApi materials() { return MATERIALS; }
    public static RealitySupportApi support() { return SUPPORT; }
    public static FluidMixtureApi fluids() { return FLUIDS; }
    public static ForgingPresetApi forging() { return FORGING; }
    public static AddonCompatApi compat() { return COMPAT; }
}
