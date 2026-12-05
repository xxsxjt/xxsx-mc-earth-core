package com.xxsx.earth.core.api.v1;

import com.xxsx.earth.core.chemistry.ChemistryProcessRegistry;
import com.xxsx.earth.core.compat.PantheonRelationRegistry;
import com.xxsx.earth.core.compat.ThirdPartyCompatRegistry;
import com.xxsx.earth.core.energy.EnergyInteractionRegistry;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTransferService;
import com.xxsx.earth.core.energy.VanillaAnomalyRegistry;
import com.xxsx.earth.core.engineering.MechanicalKineticApi;
import com.xxsx.earth.core.fluid.FluidReactionRegistry;
import com.xxsx.earth.core.forging.ForgingCraftEngine;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixtureEngine;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import com.xxsx.earth.core.sociology.CivicSettlementRegistry;

/**
 * Stable v1 cross-mod facade for The Earth Core (earth_core).
 * Provides real shared runtime physics, substance, world fluid diffusion, material,
 * chemistry, engineering, and civic settlement SPIs consumed by all Earth Series disciplines.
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
    private static final EnergyRegistry ENERGIES = new EnergyRegistry();
    private static final EnergyInteractionRegistry ENERGY_INTERACTIONS = new EnergyInteractionRegistry();
    private static final EnergyTransferService ENERGY_TRANSFER = new EnergyTransferService(ENERGY_INTERACTIONS);
    private static final VanillaAnomalyRegistry VANILLA_ANOMALIES = new VanillaAnomalyRegistry();
    private static final ThirdPartyCompatRegistry THIRD_PARTY_COMPAT = new ThirdPartyCompatRegistry(COMPAT);
    private static final PantheonRelationRegistry PANTHEONS = new PantheonRelationRegistry();
    private static final ChemistryProcessRegistry CHEMISTRY = new ChemistryProcessRegistry();
    private static final MechanicalKineticApi ENGINEERING = new MechanicalKineticApi();
    private static final CivicSettlementRegistry SOCIOLOGY = new CivicSettlementRegistry();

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
    public static EnergyRegistry energies() { return ENERGIES; }
    public static EnergyInteractionRegistry energyInteractions() { return ENERGY_INTERACTIONS; }
    public static EnergyTransferService energyTransfer() { return ENERGY_TRANSFER; }
    public static VanillaAnomalyRegistry vanillaAnomalies() { return VANILLA_ANOMALIES; }
    public static ThirdPartyCompatRegistry thirdPartyCompat() { return THIRD_PARTY_COMPAT; }
    public static PantheonRelationRegistry pantheons() { return PANTHEONS; }
    public static ChemistryProcessRegistry chemistry() { return CHEMISTRY; }
    public static MechanicalKineticApi engineering() { return ENGINEERING; }
    public static CivicSettlementRegistry sociology() { return SOCIOLOGY; }
}
