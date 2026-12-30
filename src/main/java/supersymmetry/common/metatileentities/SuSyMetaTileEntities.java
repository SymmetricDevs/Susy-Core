package supersymmetry.common.metatileentities;

import static gregtech.api.util.GTUtility.gregtechId;
import static gregtech.common.metatileentities.MetaTileEntities.registerMetaTileEntity;
import static supersymmetry.api.util.SuSyUtility.susyId;

import java.util.ArrayList;
import java.util.function.Function;

import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.items.CapabilityItemHandler;

import gregtech.api.GTValues;
import gregtech.api.GregTechAPI;
import gregtech.api.capability.impl.PropertyFluidFilter;
import gregtech.api.metatileentity.SimpleMachineMetaTileEntity;
import gregtech.api.recipes.RecipeMap;
import gregtech.api.recipes.RecipeMaps;
import gregtech.api.unification.material.Materials;
import gregtech.api.util.GTUtility;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockTurbineCasing;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityEnergyHatch;
import gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityMultiFluidHatch;
import gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityMultiblockPart;
import gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntitySubstationEnergyHatch;
import gregtech.common.metatileentities.storage.MetaTileEntityCrate;
import gregtech.common.metatileentities.storage.MetaTileEntityDrum;
import supersymmetry.api.SusyLog;
import supersymmetry.api.fluids.SuSyFluidAttributes;
import supersymmetry.api.metatileentity.CatalystMachineMetaTileEntity;
import supersymmetry.api.metatileentity.ContinuousMachineMetaTileEntity;
import supersymmetry.api.metatileentity.PseudoMultiMachineMetaTileEntity;
import supersymmetry.api.metatileentity.PseudoMultiSteamMachineMetaTileEntity;
import supersymmetry.api.metatileentity.steam.SuSySteamProgressIndicator;
import supersymmetry.api.metatileentity.steam.SuSySteamProgressIndicators;
import supersymmetry.api.recipes.SuSyRecipeMaps;
import supersymmetry.api.util.SuSyUtility;
import supersymmetry.client.renderer.textures.SusyTextures;
import supersymmetry.common.blocks.BlockTurbineRotor;
import supersymmetry.common.blocks.SuSyBlocks;
import supersymmetry.common.metatileentities.creative.MetaTileEntityCreativeParticleSource;
import supersymmetry.common.metatileentities.logistics.MetaTileEntityBridge;
import supersymmetry.common.metatileentities.logistics.MetaTileEntityExtender;
import supersymmetry.common.metatileentities.multi.electric.*;
import supersymmetry.common.metatileentities.multi.electric.strand.*;
import supersymmetry.common.metatileentities.multi.primitive.MetaTileEntityCoagulationTank;
import supersymmetry.common.metatileentities.multi.primitive.MetaTileEntityCupolaFurnace;
import supersymmetry.common.metatileentities.multi.primitive.MetaTileEntityPrimitiveMudPump;
import supersymmetry.common.metatileentities.multi.primitive.MetaTileEntityPrimitiveSmelter;
import supersymmetry.common.metatileentities.multi.rail.MetaTileEntityLargeRES;
import supersymmetry.common.metatileentities.multi.rocket.*;
import supersymmetry.common.metatileentities.multi.steam.MetaTileEntitySuSyLargeBoiler;
import supersymmetry.common.metatileentities.multi.steam.MetaTileEntitySuSyLargeHammer;
import supersymmetry.common.metatileentities.multi.steam.MetaTileEntitySuSyLogWasher;
import supersymmetry.common.metatileentities.multi.steam.SuSyBoilerType;
import supersymmetry.common.metatileentities.multi.tank.MetaTileEntitySuSyMultiblockTank;
import supersymmetry.common.metatileentities.multi.tank.MetaTileEntitySuSyTankValve;
import supersymmetry.common.metatileentities.multi.tank.SuSyTankType;
import supersymmetry.common.metatileentities.multi.warfare.MetaTileEntityArtillery;
import supersymmetry.common.metatileentities.multi.warfare.MetaTileEntityIronCurtain;
import supersymmetry.common.metatileentities.multi.warfare.MetaTileEntityRadar;
import supersymmetry.common.metatileentities.multi.warfare.MetaTileEntityWarheadWorkshop;
import supersymmetry.common.metatileentities.multiblockpart.*;
import supersymmetry.common.metatileentities.multiblockpart.active.MetaTileEntityActiveMuffler;
import supersymmetry.common.metatileentities.single.active.MetaTileEntityFluidActiveCasing;
import supersymmetry.common.metatileentities.single.electric.*;
import supersymmetry.common.metatileentities.single.railinterfaces.MetaTileEntityLocomotiveController;
import supersymmetry.common.metatileentities.single.railinterfaces.MetaTileEntityRocketProgrammer;
import supersymmetry.common.metatileentities.single.railinterfaces.MetaTileEntityStockFluidExchanger;
import supersymmetry.common.metatileentities.single.railinterfaces.MetaTileEntityStockItemExchanger;
import supersymmetry.common.metatileentities.single.steam.MetaTileEntitySteamLatexCollector;
import supersymmetry.common.metatileentities.single.steam.SuSyCoalBoiler;
import supersymmetry.common.metatileentities.single.steam.SuSyLiquidBoiler;
import supersymmetry.common.metatileentities.single.steam.SuSySimpleSteamMetaTileEntity;
import supersymmetry.common.metatileentities.storage.MetaTileEntityDroneDepositBasket;
import supersymmetry.common.metatileentities.storage.MetaTileEntityFluidSamplesStorage;
import supersymmetry.common.metatileentities.storage.MetaTileEntityLockedCrate;
import supersymmetry.common.metatileentities.storage.MetaTileEntityPlasticCan;

public class SuSyMetaTileEntities {

    public static MetaTileEntityExtendedChiselMaker EXTENDED_CHISEL_MAKER;

    public static MetaTileEntityMagneticRefrigerator MAGNETIC_REFRIGERATOR;

    public static MetaTileEntityCoagulationTank COAGULATION_TANK;

    public static PseudoMultiMachineMetaTileEntity[] LATEX_COLLECTOR;
    public static PseudoMultiSteamMachineMetaTileEntity[] STEAM_LATEX_COLLECTOR;

    public static CatalystMachineMetaTileEntity[] VULCANIZING_PRESS;
    public static SuSySimpleSteamMetaTileEntity[] STEAM_VULCANIZING_PRESS;

    public static SuSySimpleSteamMetaTileEntity[] STEAM_BATCH_REACTOR;
    public static SuSySimpleSteamMetaTileEntity[] STEAM_DISTILLER;

    public static CatalystMachineMetaTileEntity[] ROASTER;
    public static SuSySimpleSteamMetaTileEntity[] STEAM_ROASTER;

    public static MetaTileEntitySinteringOven SINTERING_OVEN;

    public static SuSySimpleSteamMetaTileEntity[] STEAM_MIXER;

    public static SuSySimpleSteamMetaTileEntity[] STEAM_VACUUM_CHAMBER;
    public static SimpleMachineMetaTileEntity[] VACUUM_CHAMBER;

    public static MetaTileEntityDrum LEAD_DRUM;
    public static MetaTileEntityDrum BRASS_DRUM;
    public static MetaTileEntityPlasticCan PE_CAN;
    public static MetaTileEntityPlasticCan PP_CAN;
    public static MetaTileEntityPlasticCan PTFE_CAN;
    public static MetaTileEntityPlasticCan UHMWPE_CAN;

    public static MetaTileEntityCrate HERMETICALLY_SEALED_CRATE;

    public static MetaTileEntityFluidSamplesStorage FLUID_SAMPLES_STORAGE;

    public static MetaTileEntityActiveMuffler ACTIVE_MUFFLER;
    public static MetaTileEntityFluidActiveCasing ACTIVE_CLARIFIER_VAT;

    // Machines for chem overhaul
    public static ContinuousMachineMetaTileEntity[] CONTINUOUS_STIRRED_TANK_REACTOR;
    public static ContinuousMachineMetaTileEntity[] FIXED_BED_REACTOR;
    public static ContinuousMachineMetaTileEntity[] TRICKLE_BED_REACTOR;
    public static ContinuousMachineMetaTileEntity[] BUBBLE_COLUMN_REACTOR;
    public static SimpleMachineMetaTileEntity[] BATCH_REACTOR;
    public static SimpleMachineMetaTileEntity[] CRYSTALLIZER;
    public static SimpleMachineMetaTileEntity[] DRYER;
    public static SimpleMachineMetaTileEntity[] ION_EXCHANGE_COLUMN;
    public static SimpleMachineMetaTileEntity[] ZONE_REFINER;
    public static SimpleMachineMetaTileEntity[] TUBE_FURNACE;
    public static MetaTileEntityFluidizedBedReactor FLUIDIZED_BED_REACTOR;
    public static MetaTileEntityPolymerizationTank POLYMERIZATION_TANK;
    public static MetaTileEntityElectrolyticCell ELECTROLYTIC_CELL;

    // Machines for Oil Overhaul
    public static MetaTileEntityCokingTower COKING_TOWER;
    public static MetaTileEntityVacuumDistillationTower VACUUM_DISTILLATION_TOWER;
    public static MetaTileEntityCatalyticReformer CATALYTIC_REFORMER;
    public static MetaTileEntitySmokeStack SMOKE_STACK;

    public static MetaTileEntityFermentationVat FERMENTATION_VAT;

    public static SimpleMachineMetaTileEntity[] UV_LIGHT_BOX;

    public static SimpleMachineMetaTileEntity[] ION_IMPLANTER;
    public static SimpleMachineMetaTileEntity[] CVD;
    public static SimpleMachineMetaTileEntity[] ALD;
    public static SimpleMachineMetaTileEntity[] SPUTTER_DEPOSITION;
    public static SimpleMachineMetaTileEntity[] SCREEN_PRINTER;
    public static SimpleMachineMetaTileEntity[] EVAPORATION_DEPOSITION;

    public static SimpleMachineMetaTileEntity[] WEAPONS_FACTORY;

    public static SimpleMachineMetaTileEntity[] FLUID_DECOMPRESSOR;

    public static SimpleMachineMetaTileEntity[] FLUID_COMPRESSOR;

    public static MetaTileEntityOreSorter ORE_SORTER;
    public static MetaTileEntityCondenser CONDENSER;
    public static MetaTileEntityNaturalDraftCoolingTower NATURAL_DRAFT_COOLING_TOWER;
    public static MetaTileEntitySUSYLargeTurbine GAS_TURBINE;
    public static MetaTileEntitySUSYLargeTurbine BASIC_STEAM_TURBINE;
    public static MetaTileEntitySUSYLargeTurbine ADVANCED_STEAM_TURBINE;
    public static MetaTileEntityInternalCombustionEngine INTERNAL_COMBUSTION_GENERATOR;

    public static MetaTileEntityHeatExchanger HEAT_EXCHANGER;
    public static MetaTileEntityHeatRadiator HEAT_RADIATOR;
    public static MetaTileEntityLargeWeaponsFactory LARGE_WEAPONS_FACTORY;
    public static MetaTileEntityMagnetohydrodynamicGenerator MAGNETOHYDRODYNAMIC_GENERATOR;
    public static MetaTileEntityMiningDrill MINING_DRILL;
    public static MetaTileEntityQuarry QUARRY;
    public static MetaTileEntityGravitySeparator GRAVITY_SEPARATOR;
    public static MetaTileEntityQuencher QUENCHER;
    public static MetaTileEntityRailroadEngineeringStation RAILROAD_ENGINEERING_STATION;
    public static MetaTileEntityMixerSettler MIXER_SETTLER;
    public static MetaTileEntityMixerSettlerV2 MIXER_SETTLER_V2;

    public static MetaTileEntityEnergyHatch[] NEW_ENERGY_OUTPUT_HATCH_4A = new MetaTileEntityEnergyHatch[3];
    public static MetaTileEntityEnergyHatch[] NEW_ENERGY_OUTPUT_HATCH_16A = new MetaTileEntityEnergyHatch[4];

    public static MetaTileEntityEnergyHatch[] NEW_SUBSTATION_ENERGY_OUTPUT_HATCH_64A = new MetaTileEntitySubstationEnergyHatch[4];
    public static MetaTileEntityEnergyHatch[] NEW_SUBSTATION_ENERGY_OUTPUT_HATCH_256A = new MetaTileEntitySubstationEnergyHatch[5];

    public static MetaTileEntityEnergyHatch[] NEW_SUBSTATION_ENERGY_INPUT_HATCH_64A = new MetaTileEntitySubstationEnergyHatch[4];
    public static MetaTileEntityEnergyHatch[] NEW_SUBSTATION_ENERGY_INPUT_HATCH_256A = new MetaTileEntitySubstationEnergyHatch[5];

    public static MetaTileEntityPrimitiveMudPump PRIMITIVE_MUD_PUMP;

    public static MetaTileEntityPressureSwingAdsorber PRESSURE_SWING_ADSORBER;
    public static MetaTileEntityReactionFurnace REACTION_FURNACE;
    public static MetaTileEntityDronePad DRONE_PAD;

    public static SusyMetaTileEntityDumpingHatch DUMPING_HATCH;

    public static MetaTileEntityAdvancedArcFurnace ADVANCED_ARC_FURNACE;
    public static MetaTileEntityClarifier CLARIFIER;
    public static MetaTileEntityDumper DUMPER;
    public static MetaTileEntityEvaporationPool EVAPORATION_POOL;
    public static MetaTileEntityFlareStack FLARE_STACK;
    public static MetaTileEntityFrothFlotationTank FROTH_FLOTATION_TANK;
    public static MetaTileEntityMultiStageFlashDistiller MULTI_STAGE_FLASH_DISTILLER;

    public static MetaTileEntityLargeFluidPump LARGE_FLUID_PUMP;
    public static MetaTileEntityHighTemperatureDistillationTower HIGH_TEMPERATURE_DISTILLATION_TOWER;
    public static MetaTileEntityRotaryKiln ROTARY_KILN;
    public static MetaTileEntityRotaryKilnV2 ROTARY_KILN_V2;
    public static MetaTileEntityHighPressureCryogenicDistillationPlant HIGH_PRESSURE_CRYOGENIC_DISTILLATION_PLANT;
    public static MetaTileEntityLowPressureCryogenicDistillationPlant LOW_PRESSURE_CRYOGENIC_DISTILLATION_PLANT;
    public static MetaTileEntitySingleColumnCryogenicDistillationPlant SINGLE_COLUMN_CRYOGENIC_DISTILLATION_PLANT;
    public static MetaTileEntityReverberatoryFurnace REVERBERATORY_FURNACE;
    public static MetaTileEntityBlender BLENDER;
    public static SimpleMachineMetaTileEntity[] PHASE_SEPARATOR;
    public static SimpleMachineMetaTileEntity[] BATH_CONDENSER;
    public static SimpleMachineMetaTileEntity[] ELECTROSTATIC_SEPARATOR;
    public static SimpleMachineMetaTileEntity[] TEXTILE_SPINNER;
    public static SimpleMachineMetaTileEntity[] POLISHING_MACHINE;
    public static SimpleMachineMetaTileEntity[] RESISTANCE_FURNACE;

    public static MetaTileEntityPrimitiveSmelter PRIMITIVE_SMELTER;
    public static MetaTileEntityPrimitiveItemBus PRIMITIVE_ITEM_IMPORT;
    public static MetaTileEntityPrimitiveItemBus PRIMITIVE_ITEM_EXPORT;

    public static MetaTileEntityCupolaFurnace CUPOLA_FURNACE;
    public static MetaTileEntityGreenhouse GREENHOUSE;

    public static MetaTileEntityElectricDischargeMachine ELECTRIC_DISCHARGE_MACHINE;

    // Space multis
    public static MetaTileEntityLandingPad LANDING_PAD;
    public static MetaTileEntityScrapRecycler SCRAP_RECYCLER;
    public static MetaTileEntityBuildingCleanroom BUILDING_CLEANROOM;

    // Space singulars
    public static MetaTileEntityComponentScanner COMPONENT_SCANNER;
    public static MetaTileEntityComponentRedstoneController REDSTONE_CONTROLLER;
    public static MetaTileEntityRocketAssembler ROCKET_ASSEMBLER;
    public static MetaTileEntityRocketProgrammer ROCKET_PROGRAMMER;
    public static MetaTileEntitySieveDistillationTower SIEVE_DISTILLATION_TOWER;
    public static MetaTileEntityLaunchPad LAUNCH_PAD;

    public static MetaTileEntityCurtainCoater CURTAIN_COATER;
    public static MetaTileEntityPreciseMillingMachine MILLING;

    public static MetaTileEntityBridge INV_BRIDGE;
    public static MetaTileEntityBridge TANK_BRIDGE;
    public static MetaTileEntityBridge INV_TANK_BRIDGE;
    public static MetaTileEntityBridge UNIVERSAL_BRIDGE;

    public static MetaTileEntityExtender INV_EXTENDER;
    public static MetaTileEntityExtender TANK_EXTENDER;
    public static MetaTileEntityExtender INV_TANK_EXTENDER;
    public static MetaTileEntityExtender UNIVERSAL_EXTENDER;

    public static final MetaTileEntityMultiFluidHatch[] SUSY_QUADRUPLE_IMPORT_HATCH = new MetaTileEntityMultiFluidHatch[3]; // LV-HV
    public static final MetaTileEntityMultiFluidHatch[] SUSY_NONUPLE_IMPORT_HATCH = new MetaTileEntityMultiFluidHatch[3]; // LV-HV
    public static final MetaTileEntityMultiFluidHatch[] SUSY_QUADRUPLE_EXPORT_HATCH = new MetaTileEntityMultiFluidHatch[3]; // LV-HV
    public static final MetaTileEntityMultiFluidHatch[] SUSY_NONUPLE_EXPORT_HATCH = new MetaTileEntityMultiFluidHatch[3]; // LV-HV

    public static MetaTileEntityIncinerator[] INCINERATOR = new MetaTileEntityIncinerator[4];

    public static MetaTileEntityRTG[] RTG = new MetaTileEntityRTG[8];
    public static MetaTileEntitySolarPanel[] SOLAR_PANEL = new MetaTileEntitySolarPanel[3];

    public static MetaTileEntityStrandBus IMPORT_STRAND;
    public static MetaTileEntityStrandBus EXPORT_STRAND;

    public static MetaTileEntityTurningZone TURNING_ZONE;
    public static MetaTileEntityStrandCooler STRAND_COOLER;
    public static MetaTileEntityRollingMill ROLLING_MILL;
    public static MetaTileEntityClusterMill CLUSTER_MILL;
    public static MetaTileEntityHotIsostaticPress HOT_ISOSTATIC_PRESS;
    public static MetaTileEntityFlyingShear FLYING_SHEAR;
    public static MetaTileEntityBilletMold BILLET_MOLD;
    public static MetaTileEntitySlabMold SLAB_MOLD;
    public static MetaTileEntityGasAtomizer GAS_ATOMIZER;
    public static MetaTileEntityArcFurnaceComplex ARC_FURNACE_COMPLEX;
    public static MetaTileEntityMetallurgicalConverter METALLURGICAL_CONVERTER;

    public static MetaTileEntityInjectionMolder INJECTION_MOLDER;
    public static MetaTileEntityLargeBatchReactor LARGE_BATCH_REACTOR;
    public static MetaTileEntityLargeContinuousStirredTankReactor LARGE_CONTINUOUS_STIRRED_TANK_REACTOR;
    public static MetaTileEntityLargeFixedBedReactor LARGE_FIXED_BED_REACTOR;
    public static MetaTileEntityLargeTrickleBedReactor LARGE_TRICKLE_BED_REACTOR;
    public static MetaTileEntityLargeBubbleColumnReactor LARGE_BUBBLE_COLUMN_REACTOR;

    // public static BlockStockDetector STOCK_DETECTOR;
    public static MetaTileEntityStockFluidExchanger STOCK_FLUID_EXCHANGER;
    public static MetaTileEntityStockItemExchanger STOCK_ITEM_EXCHANGER;
    // public static MetaTileEntityStockReader STOCK_CONTENT_READER;
    public static MetaTileEntityLocomotiveController STOCK_CONTROLLER;

    // locked crates for loot
    public static MetaTileEntityLockedCrate LOCKED_HERMETICALLY_SEALED_CRATE;
    public static MetaTileEntityLockedCrate LOCKED_WOODEN_CRATE;
    public static MetaTileEntityLockedCrate LOCKED_BRONZE_CRATE;
    public static MetaTileEntityLockedCrate LOCKED_STEEL_CRATE;
    public static MetaTileEntityLockedCrate LOCKED_ALUMINIUM_CRATE;
    public static MetaTileEntityLockedCrate LOCKED_STAINLESS_STEEL_CRATE;
    public static MetaTileEntityLockedCrate LOCKED_TITANIUM_CRATE;
    public static MetaTileEntityLockedCrate LOCKED_TUNGSTENSTEEL_CRATE;

    public static MetaTileEntityDroneDepositBasket DRONE_DEPOSIT_BASKET;
    public static MetaTileEntityDroneDepositBasket ADVANCED_DRONE_DEPOSIT_BASKET;

    // SUSY's large boilers
    public static MetaTileEntitySuSyLargeBoiler LARGE_BRONZE_BOILER;
    public static MetaTileEntitySuSyLargeBoiler LARGE_STEEL_BOILER;

    // SUSY's large hammer
    public static MetaTileEntitySuSyLargeHammer LARGE_STEAM_HAMMER;

    // SUSY's large ore washer
    public static MetaTileEntitySuSyLogWasher LOG_WASHER;

    // SUSY's small boilers
    public static SuSyCoalBoiler STEAM_BOILER_COAL_BRONZE;
    public static SuSyCoalBoiler STEAM_BOILER_COAL_STEEL;
    public static SuSyLiquidBoiler STEAM_BOILER_LIQUID_BRONZE;
    public static SuSyLiquidBoiler STEAM_BOILER_LIQUID_STEEL;

    // SUSY's tanks
    public static MetaTileEntitySuSyMultiblockTank WOOD_TANK_CONTROLLER;
    public static MetaTileEntitySuSyMultiblockTank STEEL_TANK_CONTROLLER;
    public static MetaTileEntitySuSyMultiblockTank MONEL_TANK_CONTROLLER;
    public static MetaTileEntitySuSyMultiblockTank STAINLESS_STEEL_TANK_CONTROLLER;
    public static MetaTileEntitySuSyMultiblockTank TITANIUM_TANK_CONTROLLER;
    public static MetaTileEntitySuSyMultiblockTank TUNGSTEN_STEEL_TANK_CONTROLLER;

    public static MetaTileEntityMultiblockPart WOOD_TANK_VALVES;
    public static MetaTileEntityMultiblockPart STEEL_TANK_VALVES;
    public static MetaTileEntityMultiblockPart MONEL_TANK_VALVES;
    public static MetaTileEntitySuSyTankValve STAINLESS_STEEL_TANK_VALVES;
    public static MetaTileEntitySuSyTankValve TITANIUM_TANK_VALVES;
    public static MetaTileEntitySuSyTankValve TUNGSTEN_STEEL_TANK_VALVES;

    // Generators
    public static MetaTileEntityFuelCell[] FUEL_CELL = new MetaTileEntityFuelCell[2];
    public static SuSyMetaTileEntitySingleCombustion[] COMBUSTION_GENERATOR = new SuSyMetaTileEntitySingleCombustion[3];

    // Particle physics stuff
    public static MetaTileEntityBeamLineHatch BEAM_IMPORT;
    public static MetaTileEntityBeamLineHatch BEAM_EXPORT;

    public static MetaTileEntityInductionFurnace INDUCTION_FURNACE;
    public static MetaTileEntityAerospaceFlightSimulator AEROSPACE_FLIGHT_SIMULATOR;
    public static MetaTileEntityBlueprintAssembler BLUEPRINT_ASSEMBLER;
    public static MetaTileEntityMissionControl MISSION_CONTROL;

    // Parallel Ore Processing
    public static MetaTileEntityEccentricRollCrusher ECCENTRIC_ROLL_CRUSHER;
    public static MetaTileEntityBallMill BALL_MILL;
    public static MetaTileEntityAttritionScrubber ATTRITION_SCRUBBER;
    public static MetaTileEntityIndustrialSifter INDUSTRIAL_SIFTER;

    public static MetaTileEntityCargoDronePad CARGO_DRONE_PAD;

    public static MetaTileEntityLargeRES LARGE_RES;
    public static MetaTileEntityLayupMachine LAYUP_MACHINE;

    public static MetaTileEntityLunarBucketWheelExcavator LUNAR_BUCKET_WHEEL_EXCAVATOR;
    public static MetaTileEntitySolarFurnace SOLAR_FURNACE;
    public static MetaTileEntityLunarLaunchComplex LUNAR_LAUNCH_COMPLEX;
    public static SimpleMachineMetaTileEntity[] SIMPLE_CONDENSER;

    public static SimpleMachineMetaTileEntity[] REACTIVE_ION_ETCHER;
    public static SimpleMachineMetaTileEntity[] PLASMA_ASHER;
    public static SimpleMachineMetaTileEntity[] WIRE_BONDER;
    public static SimpleMachineMetaTileEntity[] RESIST_PROCESSOR;

    public static MetaTileEntityDefoliator[] DEFOLIATOR = new MetaTileEntityDefoliator[8];
    public static MetaTileEntityInterferenceDynamo[] INTERFERENCE_DYNAMO = new MetaTileEntityInterferenceDynamo[8];
    public static MetaTileEntityToxicSpewer[] TOXIC_SPEWER = new MetaTileEntityToxicSpewer[8];
    public static MetaTileEntityHydrocarbonSaturator[] HYDROCARBON_SATURATOR = new MetaTileEntityHydrocarbonSaturator[8];
    public static MetaTileEntityDustAgitator[] DUST_AGITATOR = new MetaTileEntityDustAgitator[8];
    public static MetaTileEntityFederationDropBeacon[] FED_BEACON = new MetaTileEntityFederationDropBeacon[8];
    public static MetaTileEntityFederationReinforcementBeacon[] FED_REINFORCER = new MetaTileEntityFederationReinforcementBeacon[8];

    // CREATIVE STUFF
    public static MetaTileEntityCreativeParticleSource CREATIVE_PARTICLE_SOURCE;

    // WARFARE STUFF
    public static MetaTileEntityIronCurtain IRON_CURTAIN;
    public static MetaTileEntityArtillery ARTILLERY;
    public static MetaTileEntityWarheadWorkshop WARHEAD_WORKSHOP;
    public static MetaTileEntityRadar RADAR;

    public static void init() {
        MAGNETIC_REFRIGERATOR = registerMetaTileEntity(14500,
                new MetaTileEntityMagneticRefrigerator(susyId("magnetic_refrigerator")));
        COAGULATION_TANK = registerMetaTileEntity(14501, new MetaTileEntityCoagulationTank(susyId("coagulation_tank")));

        LATEX_COLLECTOR[0] = registerMetaTileEntity(14502,
                new MetaTileEntityLatexCollector(susyId("latex_collector.lv"), 1));
        LATEX_COLLECTOR[1] = registerMetaTileEntity(14503,
                new MetaTileEntityLatexCollector(susyId("latex_collector.mv"), 2));
        LATEX_COLLECTOR[2] = registerMetaTileEntity(14504,
                new MetaTileEntityLatexCollector(susyId("latex_collector.hv"), 3));
        LATEX_COLLECTOR[3] = registerMetaTileEntity(14505,
                new MetaTileEntityLatexCollector(susyId("latex_collector.ev"), 4));
        SIEVE_DISTILLATION_TOWER = registerMetaTileEntity(14506,
                new MetaTileEntitySieveDistillationTower(susyId("sieve_distillation_tower")));

        PE_CAN = registerMetaTileEntity(14507,
                new MetaTileEntityPlasticCan(susyId("drum.pe"), Materials.Polyethylene, 64_000));

        var pp = new PropertyFluidFilter(444, true, true, false, false);
        pp.setCanContain(SuSyFluidAttributes.BASE, true);
        PP_CAN = registerMetaTileEntity(14508, new MetaTileEntityPlasticCan(susyId("drum.pp"), pp, 0xdfe39a, 128_000));

        PTFE_CAN = registerMetaTileEntity(14509,
                new MetaTileEntityPlasticCan(susyId("drum.ptfe"), Materials.Polytetrafluoroethylene, 512_000));

        STEAM_LATEX_COLLECTOR[0] = registerMetaTileEntity(14510,
                new MetaTileEntitySteamLatexCollector(susyId("latex_collector.bronze"), false));
        STEAM_LATEX_COLLECTOR[1] = registerMetaTileEntity(14511,
                new MetaTileEntitySteamLatexCollector(susyId("latex_collector.steel"), true));

        var uhmwpe = new PropertyFluidFilter(425, true, true, true, false);
        uhmwpe.setCanContain(SuSyFluidAttributes.BASE, true);
        UHMWPE_CAN = registerMetaTileEntity(14512,
                new MetaTileEntityPlasticCan(susyId("drum.uhmwpe"), uhmwpe, 0xc5e3de, 512_000)); // sadly I have to put
                                                                                                 // it
        // here

        SINTERING_OVEN = registerMetaTileEntity(14521, new MetaTileEntitySinteringOven(susyId("sintering_oven")));

        HERMETICALLY_SEALED_CRATE = registerMetaTileEntity(14522,
                new MetaTileEntityCrate(susyId("crate.pe"), Materials.Polyethylene, 54));

        registerSimpleSteamMTE(STEAM_VULCANIZING_PRESS, 14515, "vulcanizing_press",
                SuSyRecipeMaps.VULCANIZATION_RECIPES, SuSySteamProgressIndicators.COMPRESS,
                SusyTextures.VULCANIZING_PRESS_OVERLAY, true);
        registerCatalystMTE(VULCANIZING_PRESS, 3, 14517, "vulcanizing_press", SuSyRecipeMaps.VULCANIZATION_RECIPES,
                SusyTextures.VULCANIZING_PRESS_OVERLAY, true);

        registerSimpleSteamMTE(STEAM_ROASTER, 14679, "roaster", SuSyRecipeMaps.ROASTER_RECIPES,
                SuSySteamProgressIndicators.ARROW, SusyTextures.ROASTER_OVERLAY, true);
        registerCatalystMTE(ROASTER, 12, 14523, "roaster", SuSyRecipeMaps.ROASTER_RECIPES, SusyTextures.ROASTER_OVERLAY,
                true, SuSyUtility.bulkTankSizeFunction);

        registerSimpleSteamMTE(STEAM_MIXER, 14536, "mixer", RecipeMaps.MIXER_RECIPES, SuSySteamProgressIndicators.MIXER,
                SusyTextures.MIXER_OVERLAY_STEAM, false);

        registerSimpleSteamMTE(STEAM_VACUUM_CHAMBER, 14538, "vacuum_chamber", SuSyRecipeMaps.VACUUM_CHAMBER,
                SuSySteamProgressIndicators.COMPRESS, Textures.GAS_COLLECTOR_OVERLAY, false);
        registerSimpleMTE(VACUUM_CHAMBER, 12, 14540, "vacuum_chamber", SuSyRecipeMaps.VACUUM_CHAMBER,
                Textures.GAS_COLLECTOR_OVERLAY, true);

        registerSimpleSteamMTE(STEAM_DISTILLER, 20002, "distiller", RecipeMaps.DISTILLERY_RECIPES,
                SuSySteamProgressIndicators.ARROW, Textures.DISTILLERY_OVERLAY, false, true);

        // chem overhaul
        registerContinuousMachineMTE(CONTINUOUS_STIRRED_TANK_REACTOR, 12, 14554, "continuous_stirred_tank_reactor",
                SuSyRecipeMaps.CSTR_RECIPES, SusyTextures.CONTINUOUS_STIRRED_TANK_REACTOR_OVERLAY, true,
                SuSyUtility.reactorTankSizeFunction);
        registerContinuousMachineMTE(FIXED_BED_REACTOR, 12, 14567, "fixed_bed_reactor",
                SuSyRecipeMaps.FIXED_BED_REACTOR_RECIPES, SusyTextures.FIXED_BED_REACTOR_OVERLAY, true,
                SuSyUtility.reactorTankSizeFunction);
        registerContinuousMachineMTE(TRICKLE_BED_REACTOR, 12, 14580, "trickle_bed_reactor",
                SuSyRecipeMaps.TRICKLE_BED_REACTOR_RECIPES, SusyTextures.TRICKLE_BED_REACTOR_OVERLAY, true,
                SuSyUtility.reactorTankSizeFunction);
        registerContinuousMachineMTE(BUBBLE_COLUMN_REACTOR, 12, 14606, "bubble_column_reactor",
                SuSyRecipeMaps.BUBBLE_COLUMN_REACTOR_RECIPES, SusyTextures.BUBBLE_COLUMN_REACTOR_OVERLAY, true,
                SuSyUtility.reactorTankSizeFunction);

        registerSimpleSteamMTE(STEAM_BATCH_REACTOR, 20000, "batch_reactor", SuSyRecipeMaps.BATCH_REACTOR_RECIPES,
                SuSySteamProgressIndicators.ARROW, SusyTextures.BATCH_REACTOR_OVERLAY, false, true);
        registerSimpleMTE(BATCH_REACTOR, 12, 14681, "batch_reactor", SuSyRecipeMaps.BATCH_REACTOR_RECIPES,
                SusyTextures.BATCH_REACTOR_OVERLAY, true, SuSyUtility.reactorTankSizeFunction);

        // max tier = 12 -> OpV [excludes ULv] -> 13 ids taken (add maxTier +1 to start
        // ID to get next valid id)
        registerSimpleMTE(CRYSTALLIZER, 12, 14593, "crystallizer", SuSyRecipeMaps.CRYSTALLIZER_RECIPES,
                SusyTextures.CRYSTALLIZER_OVERLAY, true, SuSyUtility.reactorTankSizeFunction);
        registerSimpleMTE(DRYER, 12, 14621, "dryer", SuSyRecipeMaps.DRYER_RECIPES, SusyTextures.DRYER_OVERLAY, true,
                GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(ION_EXCHANGE_COLUMN, 12, 14694, "ion_exchange_column",
                SuSyRecipeMaps.ION_EXCHANGE_COLUMN_RECIPES, SusyTextures.ION_EXCHANGE_COLUMN_OVERLAY, true,
                GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(ZONE_REFINER, 12, 14707, "zone_refiner", SuSyRecipeMaps.ZONE_REFINER_RECIPES,
                SusyTextures.ZONE_REFINER_OVERLAY, true, GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(TUBE_FURNACE, 12, 14720, "tube_furnace", SuSyRecipeMaps.TUBE_FURNACE_RECIPES,
                SusyTextures.TUBE_FURNACE_OVERLAY, true, GTUtility.defaultTankSizeFunction);

        FLUIDIZED_BED_REACTOR = registerMetaTileEntity(14619,
                new MetaTileEntityFluidizedBedReactor(susyId("fluidized_bed_reactor")));
        POLYMERIZATION_TANK = registerMetaTileEntity(14620,
                new MetaTileEntityPolymerizationTank(susyId("polymerization_tank")));
        ELECTROLYTIC_CELL = registerMetaTileEntity(14634,
                new MetaTileEntityElectrolyticCell(susyId("electrolytic_cell")));
        GRAVITY_SEPARATOR = registerMetaTileEntity(15052,
                new MetaTileEntityGravitySeparator(susyId("gravity_separator")));

        INV_BRIDGE = registerMetaTileEntity(14733, new MetaTileEntityBridge(susyId("bridge.inv"),
                cap -> cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, SusyTextures.INV_BRIDGE, Materials.Steel));
        TANK_BRIDGE = registerMetaTileEntity(14734,
                new MetaTileEntityBridge(susyId("bridge.tank"),
                        cap -> cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, SusyTextures.TANK_BRIDGE,
                        Materials.Steel));
        INV_TANK_BRIDGE = registerMetaTileEntity(14735,
                new MetaTileEntityBridge(susyId("bridge.inv_tank"),
                        cap -> cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY ||
                                cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY,
                        SusyTextures.INV_TANK_BRIDGE, Materials.Steel));
        UNIVERSAL_BRIDGE = registerMetaTileEntity(14736, new MetaTileEntityBridge(susyId("bridge.universal"),
                cap -> true, SusyTextures.UNIVERSAL_BRIDGE, Materials.Aluminium));

        INV_EXTENDER = registerMetaTileEntity(14737,
                new MetaTileEntityExtender(susyId("extender.inv"),
                        cap -> cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, SusyTextures.INV_EXTENDER,
                        Materials.Steel));
        TANK_EXTENDER = registerMetaTileEntity(14738,
                new MetaTileEntityExtender(susyId("extender.tank"),
                        cap -> cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, SusyTextures.TANK_EXTENDER,
                        Materials.Steel));
        INV_TANK_EXTENDER = registerMetaTileEntity(14739,
                new MetaTileEntityExtender(susyId("extender.inv_tank"),
                        cap -> cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY ||
                                cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY,
                        SusyTextures.INV_TANK_EXTENDER, Materials.Steel));
        UNIVERSAL_EXTENDER = registerMetaTileEntity(14740, new MetaTileEntityExtender(susyId("extender.universal"),
                cap -> true, SusyTextures.UNIVERSAL_EXTENDER, Materials.Aluminium));

        // Parallel Ore Processing
        ECCENTRIC_ROLL_CRUSHER = registerMetaTileEntity(14741, new MetaTileEntityEccentricRollCrusher(
                susyId("eccentric_roll_crusher"), SuSyRecipeMaps.ECCENTRIC_ROLL_CRUSHER));
        BALL_MILL = registerMetaTileEntity(14742,
                new MetaTileEntityBallMill(susyId("ball_mill"), SuSyRecipeMaps.BALL_MILL));
        ATTRITION_SCRUBBER = registerMetaTileEntity(14744,
                new MetaTileEntityAttritionScrubber(susyId("attrition_scrubber")));
        INDUSTRIAL_SIFTER = registerMetaTileEntity(14745,
                new MetaTileEntityIndustrialSifter(susyId("industrial_sifter")));

        GREENHOUSE = registerMetaTileEntity(14743, new MetaTileEntityGreenhouse(susyId("greenhouse")));

        // 14800 Pyrotech Integration: Primitive Smelter
        PRIMITIVE_ITEM_IMPORT = registerMetaTileEntity(14801,
                new MetaTileEntityPrimitiveItemBus(susyId("primitive_item_import"), false));
        PRIMITIVE_ITEM_EXPORT = registerMetaTileEntity(14802,
                new MetaTileEntityPrimitiveItemBus(susyId("primitive_item_export"), true));

        CUPOLA_FURNACE = registerMetaTileEntity(14850, new MetaTileEntityCupolaFurnace(susyId("cupola_furnace")));

        // oil stuff
        COKING_TOWER = registerMetaTileEntity(14635, new MetaTileEntityCokingTower(susyId("coking_tower")));
        VACUUM_DISTILLATION_TOWER = registerMetaTileEntity(14636,
                new MetaTileEntityVacuumDistillationTower(susyId("vacuum_distillation_tower")));
        SMOKE_STACK = registerMetaTileEntity(14637, new MetaTileEntitySmokeStack(susyId("smoke_stack")));
        CATALYTIC_REFORMER = registerMetaTileEntity(14638,
                new MetaTileEntityCatalyticReformer(susyId("catalytic_reformer")));
        FERMENTATION_VAT = registerMetaTileEntity(14639, new MetaTileEntityFermentationVat(susyId("fermentation_vat")));

        // circuit stuff
        registerSimpleMTE(UV_LIGHT_BOX, 12, 14640, "uv_light_box", SuSyRecipeMaps.UV_RECIPES,
                SusyTextures.UV_LIGHT_BOX_OVERLAY, true, GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(CVD, 12, 14653, "cvd", SuSyRecipeMaps.CVD_RECIPES, SusyTextures.CVD_OVERLAY, true,
                GTUtility.largeTankSizeFunction);
        registerSimpleMTE(ION_IMPLANTER, 12, 14666, "ion_implanter", SuSyRecipeMaps.ION_IMPLANTATION_RECIPES,
                SusyTextures.ION_IMPLANTER_OVERLAY, true, GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(ALD, 12, 19013, "ald", SuSyRecipeMaps.ALD_RECIPES, SusyTextures.ALD_OVERLAY, true,
                GTUtility.largeTankSizeFunction);
        registerSimpleMTE(SPUTTER_DEPOSITION, 12, 14755, "sputter_deposition",
                SuSyRecipeMaps.SPUTTER_DEPOSITION_RECIPES, SusyTextures.SPUTTER_DEPOSITION_OVERLAY, true,
                GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(SCREEN_PRINTER, 12, 19000, "screen_printer", SuSyRecipeMaps.SCREEN_PRINTER,
                SusyTextures.SCREEN_PRINTER_OVERLAY, true, GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(EVAPORATION_DEPOSITION, 12, 19026, "evaporation_deposition",
                SuSyRecipeMaps.EVAPORATION_DEPOSITION_RECIPES, SusyTextures.SPUTTER_DEPOSITION_OVERLAY, true,
                GTUtility.defaultTankSizeFunction);

        CURTAIN_COATER = registerMetaTileEntity(14513, new MetaTileEntityCurtainCoater(susyId("curtain_coater")));
        MILLING = registerMetaTileEntity(14514, new MetaTileEntityPreciseMillingMachine(susyId("milling")));

        // thermodynamic stuff
        registerSimpleMTE(FLUID_COMPRESSOR, 12, 15000, "fluid_compressor", SuSyRecipeMaps.FLUID_COMPRESSOR_RECIPES,
                SusyTextures.FLUID_COMPRESSOR_OVERLAY, true, GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(FLUID_DECOMPRESSOR, 12, 15013, "fluid_decompressor",
                SuSyRecipeMaps.FLUID_DECOMPRESSOR_RECIPES, SusyTextures.FLUID_DECOMPRESSOR_OVERLAY, true,
                GTUtility.defaultTankSizeFunction);

        // war crimes
        registerSimpleMTE(WEAPONS_FACTORY, 12, 15026, "weapons_factory", SuSyRecipeMaps.WEAPONS_FACTORY_RECIPES,
                Textures.ASSEMBLER_OVERLAY, true, GTUtility.defaultTankSizeFunction);

        // mbd stuff
        ORE_SORTER = registerMetaTileEntity(15040, new MetaTileEntityOreSorter(susyId("ore_sorter")));
        CONDENSER = registerMetaTileEntity(15041, new MetaTileEntityCondenser(susyId("condenser")));
        NATURAL_DRAFT_COOLING_TOWER = registerMetaTileEntity(15042,
                new MetaTileEntityNaturalDraftCoolingTower(susyId("natural_draft_cooling_tower")));
        HEAT_EXCHANGER = registerMetaTileEntity(15044, new MetaTileEntityHeatExchanger(susyId("heat_exchanger")));
        HEAT_RADIATOR = registerMetaTileEntity(15045, new MetaTileEntityHeatRadiator(susyId("heat_radiator")));
        LARGE_WEAPONS_FACTORY = registerMetaTileEntity(15046,
                new MetaTileEntityLargeWeaponsFactory(susyId("large_weapons_factory")));
        MAGNETOHYDRODYNAMIC_GENERATOR = registerMetaTileEntity(15047,
                new MetaTileEntityMagnetohydrodynamicGenerator(susyId("magnetohydrodynamic_generator")));
        MINING_DRILL = registerMetaTileEntity(15048, new MetaTileEntityMiningDrill(susyId("mining_drill")));
        QUENCHER = registerMetaTileEntity(15049, new MetaTileEntityQuencher(susyId("quencher")));
        RAILROAD_ENGINEERING_STATION = registerMetaTileEntity(15050,
                new MetaTileEntityRailroadEngineeringStation(susyId("railroad_engineering_station")));

        PRIMITIVE_MUD_PUMP = registerMetaTileEntity(15051,
                new MetaTileEntityPrimitiveMudPump(susyId("primitive_mud_pump")));

        PRESSURE_SWING_ADSORBER = registerMetaTileEntity(15060,
                new MetaTileEntityPressureSwingAdsorber(susyId("pressure_swing_adsorber")));
        REACTION_FURNACE = registerMetaTileEntity(15061, new MetaTileEntityReactionFurnace(susyId("reaction_furnace")));

        DRONE_PAD = registerMetaTileEntity(15062, new MetaTileEntityDronePad(susyId("drone_pad")));

        QUARRY = registerMetaTileEntity(15063, new MetaTileEntityQuarry(susyId("quarry")));

        LEAD_DRUM = registerMetaTileEntity(14553, new MetaTileEntityDrum(susyId("drum.lead"), Materials.Lead, 32000));

        BRASS_DRUM = registerMetaTileEntity(17010,
                new MetaTileEntityDrum(susyId("drum.brass"), new PropertyFluidFilter(1280, true, false, true, false),
                        false, Materials.Brass.getMaterialRGB(), 16000));

        NEW_ENERGY_OUTPUT_HATCH_4A[0] = registerMetaTileEntity(16000,
                new SusyMetaTileEntityEnergyHatch(susyId("energy_hatch.output_4a.lv"), 1, 4, true));
        NEW_ENERGY_OUTPUT_HATCH_16A[0] = registerMetaTileEntity(16001,
                new SusyMetaTileEntityEnergyHatch(susyId("energy_hatch.output_16a.lv"), 1, 16, true));
        NEW_ENERGY_OUTPUT_HATCH_4A[1] = registerMetaTileEntity(16002,
                new SusyMetaTileEntityEnergyHatch(susyId("energy_hatch.output_4a.mv"), 2, 4, true));
        NEW_ENERGY_OUTPUT_HATCH_16A[1] = registerMetaTileEntity(16003,
                new SusyMetaTileEntityEnergyHatch(susyId("energy_hatch.output_16a.mv"), 2, 16, true));
        NEW_ENERGY_OUTPUT_HATCH_4A[2] = registerMetaTileEntity(16004,
                new SusyMetaTileEntityEnergyHatch(susyId("energy_hatch.output_4a.hv"), 3, 4, true));
        NEW_ENERGY_OUTPUT_HATCH_16A[2] = registerMetaTileEntity(16005,
                new SusyMetaTileEntityEnergyHatch(susyId("energy_hatch.output_16a.hv"), 3, 16, true));
        NEW_ENERGY_OUTPUT_HATCH_16A[3] = registerMetaTileEntity(16006,
                new SusyMetaTileEntityEnergyHatch(susyId("energy_hatch.output_16a.ev"), 4, 16, true));

        NEW_SUBSTATION_ENERGY_OUTPUT_HATCH_64A[0] = registerMetaTileEntity(16100,
                new SusyMetaTileEntitySubstationEnergyHatch(susyId("substation_energy_hatch.output_64a.lv"), 1, 64,
                        true));
        NEW_SUBSTATION_ENERGY_OUTPUT_HATCH_64A[1] = registerMetaTileEntity(16101,
                new SusyMetaTileEntitySubstationEnergyHatch(susyId("substation_energy_hatch.output_64a.mv"), 2, 64,
                        true));
        NEW_SUBSTATION_ENERGY_OUTPUT_HATCH_64A[2] = registerMetaTileEntity(16102,
                new SusyMetaTileEntitySubstationEnergyHatch(susyId("substation_energy_hatch.output_64a.hv"), 3, 64,
                        true));
        NEW_SUBSTATION_ENERGY_OUTPUT_HATCH_64A[3] = registerMetaTileEntity(16103,
                new SusyMetaTileEntitySubstationEnergyHatch(susyId("substation_energy_hatch.output_64a.ev"), 4, 64,
                        true));

        NEW_SUBSTATION_ENERGY_INPUT_HATCH_64A[3] = registerMetaTileEntity(16109,
                new SusyMetaTileEntitySubstationEnergyHatch(susyId("substation_energy_hatch.input_64a.ev"), 4, 64,
                        false));

        INCINERATOR[0] = registerMetaTileEntity(16500,
                new MetaTileEntityIncinerator(susyId("incinerator.lv"), 1, 20, 10));
        INCINERATOR[1] = registerMetaTileEntity(16501,
                new MetaTileEntityIncinerator(susyId("incinerator.mv"), 2, 20, 20));
        INCINERATOR[2] = registerMetaTileEntity(16502,
                new MetaTileEntityIncinerator(susyId("incinerator.hv"), 3, 20, 40));
        INCINERATOR[3] = registerMetaTileEntity(16503,
                new MetaTileEntityIncinerator(susyId("incinerator.ev"), 4, 10, 40));

        // RTGs: 16504-16511
        RTG[0] = registerMetaTileEntity(16504, new MetaTileEntityRTG(susyId("rtg.lv"), 1));
        RTG[1] = registerMetaTileEntity(16505, new MetaTileEntityRTG(susyId("rtg.mv"), 2));

        // Solar panels: 16512-16520
        SOLAR_PANEL[0] = registerMetaTileEntity(16512, new MetaTileEntitySolarPanel(susyId("solar_panel.lv"), 1));
        SOLAR_PANEL[1] = registerMetaTileEntity(16513, new MetaTileEntitySolarPanel(susyId("solar_panel.mv"), 2));
        SOLAR_PANEL[2] = registerMetaTileEntity(16514, new MetaTileEntitySolarPanel(susyId("solar_panel.moon"), 2));

        // Strand casting: 16600-16610
        IMPORT_STRAND = registerMetaTileEntity(16600, new MetaTileEntityStrandBus(susyId("strand_bus.import"), false));
        EXPORT_STRAND = registerMetaTileEntity(16601, new MetaTileEntityStrandBus(susyId("strand_bus.export"), true));
        TURNING_ZONE = registerMetaTileEntity(16602, new MetaTileEntityTurningZone(susyId("turning_zone")));
        STRAND_COOLER = registerMetaTileEntity(16603, new MetaTileEntityStrandCooler(susyId("strand_cooler")));
        ROLLING_MILL = registerMetaTileEntity(16604, new MetaTileEntityRollingMill(susyId("rolling_mill")));
        CLUSTER_MILL = registerMetaTileEntity(16605, new MetaTileEntityClusterMill(susyId("cluster_mill")));
        HOT_ISOSTATIC_PRESS = registerMetaTileEntity(16606,
                new MetaTileEntityHotIsostaticPress(susyId("hot_isostatic_press")));
        FLYING_SHEAR = registerMetaTileEntity(16607, new MetaTileEntityFlyingShear(susyId("flying_shear")));
        SLAB_MOLD = registerMetaTileEntity(16608, new MetaTileEntitySlabMold(susyId("slab_mold")));
        BILLET_MOLD = registerMetaTileEntity(16609, new MetaTileEntityBilletMold(susyId("billet_mold")));
        GAS_ATOMIZER = registerMetaTileEntity(16610, new MetaTileEntityGasAtomizer(susyId("gas_atomizer")));
        ARC_FURNACE_COMPLEX = registerMetaTileEntity(16611,
                new MetaTileEntityArcFurnaceComplex(susyId("arc_furnace_complex")));
        METALLURGICAL_CONVERTER = registerMetaTileEntity(16612,
                new MetaTileEntityMetallurgicalConverter(susyId("metallurgical_converter")));

        // Turbines: 17000-17002
        BASIC_STEAM_TURBINE = registerMetaTileEntity(17000,
                new MetaTileEntitySUSYLargeTurbine(susyId("basic_steam_turbine"), SuSyRecipeMaps.LARGE_STEAM_TURBINE, 1,
                        3600, 1, 1,
                        MetaBlocks.TURBINE_CASING.getState(BlockTurbineCasing.TurbineCasingType.STEEL_TURBINE_CASING),
                        SuSyBlocks.TURBINE_ROTOR.getState(BlockTurbineRotor.BlockTurbineRotorType.STEEL),
                        SusyTextures.STEEL_TURBINE_CASING, SusyTextures.LARGE_STEAM_TURBINE_OVERLAY));
        GAS_TURBINE = registerMetaTileEntity(17001,
                new MetaTileEntityGasTurbine(susyId("gas_turbine"), RecipeMaps.GAS_TURBINE_FUELS, 4, 7200, 3, 4,
                        MetaBlocks.TURBINE_CASING
                                .getState(BlockTurbineCasing.TurbineCasingType.TITANIUM_TURBINE_CASING),
                        SuSyBlocks.TURBINE_ROTOR.getState(BlockTurbineRotor.BlockTurbineRotorType.COMBUSTION),
                        SusyTextures.TITANIUM_TURBINE_CASING, SusyTextures.LARGE_GAS_TURBINE_OVERLAY));
        ADVANCED_STEAM_TURBINE = registerMetaTileEntity(17002,
                new MetaTileEntityAdvancedLargeTurbine(susyId("advanced_steam_turbine")));

        ADVANCED_ARC_FURNACE = registerMetaTileEntity(17003,
                new MetaTileEntityAdvancedArcFurnace(susyId("advanced_arc_furnace")));
        CLARIFIER = registerMetaTileEntity(17004, new MetaTileEntityClarifier(susyId("clarifier")));
        DUMPER = registerMetaTileEntity(17005, new MetaTileEntityDumper(susyId("dumper")));
        EVAPORATION_POOL = registerMetaTileEntity(17006, new MetaTileEntityEvaporationPool(susyId("evaporation_pool")));
        FLARE_STACK = registerMetaTileEntity(17007, new MetaTileEntityFlareStack(susyId("flare_stack")));
        FROTH_FLOTATION_TANK = registerMetaTileEntity(17008,
                new MetaTileEntityFrothFlotationTank(susyId("froth_flotation_tank")));
        MULTI_STAGE_FLASH_DISTILLER = registerMetaTileEntity(17009,
                new MetaTileEntityMultiStageFlashDistiller(susyId("multi_stage_flash_distiller")));

        INTERNAL_COMBUSTION_GENERATOR = registerMetaTileEntity(17011,
                new MetaTileEntityInternalCombustionEngine(susyId("internal_combustion_generator"),
                        RecipeMaps.COMBUSTION_GENERATOR_FUELS, 3600, 18, 24, 3, Textures.SOLID_STEEL_CASING,
                        SusyTextures.FLUID_COMPRESSOR_OVERLAY));
        HIGH_TEMPERATURE_DISTILLATION_TOWER = registerMetaTileEntity(17012,
                new MetaTileEntityHighTemperatureDistillationTower(susyId("high_temperature_distillation_tower")));
        ROTARY_KILN = registerMetaTileEntity(17013, new MetaTileEntityRotaryKiln(susyId("rotary_kiln")));
        HIGH_PRESSURE_CRYOGENIC_DISTILLATION_PLANT = registerMetaTileEntity(17014,
                new MetaTileEntityHighPressureCryogenicDistillationPlant(
                        susyId("high_pressure_cryogenic_distillation_plant")));
        LOW_PRESSURE_CRYOGENIC_DISTILLATION_PLANT = registerMetaTileEntity(17015,
                new MetaTileEntityLowPressureCryogenicDistillationPlant(
                        susyId("low_pressure_cryogenic_distillation_plant")));
        REVERBERATORY_FURNACE = registerMetaTileEntity(17016,
                new MetaTileEntityReverberatoryFurnace(susyId("reverberatory_furnace")));
        SINGLE_COLUMN_CRYOGENIC_DISTILLATION_PLANT = registerMetaTileEntity(17017,
                new MetaTileEntitySingleColumnCryogenicDistillationPlant(
                        susyId("single_column_cryogenic_distillation_plant")));
        BLENDER = registerMetaTileEntity(17020, new MetaTileEntityBlender(susyId("blender")));

        PHASE_SEPARATOR[0] = registerMetaTileEntity(17018, new MetaTileEntityPhaseSeparator(susyId("phase_separator")));
        BATH_CONDENSER[0] = registerMetaTileEntity(17019, new MetaTileEntityBathCondenser(susyId("bath_condenser")));

        LARGE_FLUID_PUMP = registerMetaTileEntity(17021, new MetaTileEntityLargeFluidPump(susyId("large_fluid_pump")));

        for (int i = GTValues.LV; i <= GTValues.HV; i++) { // Quadruple/Nonuple hatches: 17022-17033
            int index = i - GTValues.LV;
            String tierName = GTValues.VN[i].toLowerCase();
            SUSY_QUADRUPLE_IMPORT_HATCH[index] = registerMetaTileEntity(17022 + index,
                    new MetaTileEntityMultiFluidHatch(gregtechId("fluid_hatch.import_4x." + tierName), i, 4, false));
            SUSY_NONUPLE_IMPORT_HATCH[index] = registerMetaTileEntity(17025 + index,
                    new MetaTileEntityMultiFluidHatch(gregtechId("fluid_hatch.import_9x." + tierName), i, 9, false));
            SUSY_QUADRUPLE_EXPORT_HATCH[index] = registerMetaTileEntity(17028 + index,
                    new MetaTileEntityMultiFluidHatch(gregtechId("fluid_hatch.export_4x." + tierName), i, 4, true));
            SUSY_NONUPLE_EXPORT_HATCH[index] = registerMetaTileEntity(17031 + index,
                    new MetaTileEntityMultiFluidHatch(gregtechId("fluid_hatch.export_9x." + tierName), i, 9, true));
        }

        registerSimpleMTE(ELECTROSTATIC_SEPARATOR, 12, 17035, "electrostatic_separator",
                SuSyRecipeMaps.ELECTROSTATIC_SEPARATOR, SusyTextures.ELECTROSTATIC_SEPARATOR_OVERLAY, true,
                GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(POLISHING_MACHINE, 12, 17048, "polishing_machine", SuSyRecipeMaps.POLISHING_MACHINE,
                SusyTextures.POLISHING_MACHINE_OVERLAY, true, GTUtility.defaultTankSizeFunction);
        registerSimpleMTE(TEXTILE_SPINNER, 12, 17061, "textile_spinner", SuSyRecipeMaps.SPINNING_RECIPES,
                SusyTextures.TEXTILE_SPINNER_OVERLAY, true);
        ROTARY_KILN_V2 = registerMetaTileEntity(17074, new MetaTileEntityRotaryKilnV2(susyId("rotary_kiln_v2")));

        ArrayList<Integer> ids = new ArrayList<>();
        for (int id = 14500; id < 15000; id++) {
            if (GregTechAPI.MTE_REGISTRY.getObjectById(id) == null)
                ids.add(id);
        }
        SusyLog.logger.debug("Available ID(s) are: {}", ids);

        MIXER_SETTLER = registerMetaTileEntity(17100, new MetaTileEntityMixerSettler(susyId("mixer_settler")));
        MIXER_SETTLER_V2 = registerMetaTileEntity(17101, new MetaTileEntityMixerSettlerV2(susyId("mixer_settler_v2")));

        // STOCK_DETECTOR = registerMetaTileEntity(18000, new
        // MetaTileEntityStockDetector(susyId("stock_detector")));
        STOCK_FLUID_EXCHANGER = registerMetaTileEntity(18001,
                new MetaTileEntityStockFluidExchanger(susyId("stock_fluid_exchanger")));
        STOCK_ITEM_EXCHANGER = registerMetaTileEntity(18002,
                new MetaTileEntityStockItemExchanger(susyId("stock_item_exchanger")));
        // STOCK_CONTENT_READER = registerMetaTileEntity(18003, new
        // MetaTileEntityStockReader(susyId("stock_content_reader")));
        STOCK_CONTROLLER = registerMetaTileEntity(18004,
                new MetaTileEntityLocomotiveController(susyId("stock_controller")));

        // Space machines
        LANDING_PAD = registerMetaTileEntity(18050, new MetaTileEntityLandingPad(susyId("landing_pad")));
        SCRAP_RECYCLER = registerMetaTileEntity(18051, new MetaTileEntityScrapRecycler(susyId("scrap_recycler")));
        BUILDING_CLEANROOM = registerMetaTileEntity(18052,
                new MetaTileEntityBuildingCleanroom(susyId("building_cleanroom")));

        COMPONENT_SCANNER = registerMetaTileEntity(18053,
                new MetaTileEntityComponentScanner((susyId("component_scanner"))));
        ROCKET_ASSEMBLER = registerMetaTileEntity(18054, new MetaTileEntityRocketAssembler(susyId("rocket_assembler")));
        ROCKET_PROGRAMMER = registerMetaTileEntity(18055,
                new MetaTileEntityRocketProgrammer(susyId("rocket_programmer")));

        // Free: 18056-8
        MISSION_CONTROL = registerMetaTileEntity(18057, new MetaTileEntityMissionControl(susyId("mission_control")));
        LAUNCH_PAD = registerMetaTileEntity(18059, new MetaTileEntityLaunchPad(susyId("launch_pad")));
        AEROSPACE_FLIGHT_SIMULATOR = registerMetaTileEntity(18060,
                new MetaTileEntityAerospaceFlightSimulator(susyId("aerospace_flight_simulator")));
        BLUEPRINT_ASSEMBLER = registerMetaTileEntity(18061,
                new MetaTileEntityBlueprintAssembler(susyId("blueprint_assembler")));
        REDSTONE_CONTROLLER = registerMetaTileEntity(18062,
                new MetaTileEntityComponentRedstoneController(susyId("redstone_controller")));

        INJECTION_MOLDER = registerMetaTileEntity(18110, new MetaTileEntityInjectionMolder(susyId("injection_molder")));

        ELECTRIC_DISCHARGE_MACHINE = registerMetaTileEntity(18111,
                new MetaTileEntityElectricDischargeMachine(susyId("electric_discharge_machine")));

        CARGO_DRONE_PAD = registerMetaTileEntity(18112, new MetaTileEntityCargoDronePad(susyId("cargo_drone_pad")));
        SIMPLE_CONDENSER[0] = registerMetaTileEntity(18113,
                new MetaTileEntitySimpleCondenser(susyId("simple_condenser")));

        LARGE_BATCH_REACTOR = registerMetaTileEntity(18114,
                new MetaTileEntityLargeBatchReactor(susyId("large_batch_reactor")));
        LARGE_CONTINUOUS_STIRRED_TANK_REACTOR = registerMetaTileEntity(18115,
                new MetaTileEntityLargeContinuousStirredTankReactor(susyId("large_continuous_stirred_tank_reactor")));
        LARGE_FIXED_BED_REACTOR = registerMetaTileEntity(18116,
                new MetaTileEntityLargeFixedBedReactor(susyId("large_fixed_bed_reactor")));
        LARGE_TRICKLE_BED_REACTOR = registerMetaTileEntity(18117,
                new MetaTileEntityLargeTrickleBedReactor(susyId("large_trickle_bed_reactor")));
        LARGE_BUBBLE_COLUMN_REACTOR = registerMetaTileEntity(18118,
                new MetaTileEntityLargeBubbleColumnReactor(susyId("large_bubble_column_reactor")));

        // Locked Loot Crates
        LOCKED_HERMETICALLY_SEALED_CRATE = registerMetaTileEntity(18200,
                new MetaTileEntityLockedCrate(susyId("locked_crate.pe"), Materials.Polyethylene, 54));
        LOCKED_WOODEN_CRATE = registerMetaTileEntity(18201,
                new MetaTileEntityLockedCrate(susyId("locked_crate.wood"), Materials.Wood, 27));
        LOCKED_BRONZE_CRATE = registerMetaTileEntity(18202,
                new MetaTileEntityLockedCrate(susyId("locked_crate.bronze"), Materials.Bronze, 54));
        LOCKED_STEEL_CRATE = registerMetaTileEntity(18203,
                new MetaTileEntityLockedCrate(susyId("locked_crate.steel"), Materials.Steel, 72));
        LOCKED_ALUMINIUM_CRATE = registerMetaTileEntity(18204,
                new MetaTileEntityLockedCrate(susyId("locked_crate.aluminium"), Materials.Aluminium, 90));
        LOCKED_STAINLESS_STEEL_CRATE = registerMetaTileEntity(18205,
                new MetaTileEntityLockedCrate(susyId("locked_crate.stainless_steel"), Materials.StainlessSteel, 108));
        LOCKED_TITANIUM_CRATE = registerMetaTileEntity(18206,
                new MetaTileEntityLockedCrate(susyId("locked_crate.titanium"), Materials.Titanium, 126));
        LOCKED_TUNGSTENSTEEL_CRATE = registerMetaTileEntity(18207,
                new MetaTileEntityLockedCrate(susyId("locked_crate.tungstensteel"), Materials.TungstenSteel, 144));

        DRONE_DEPOSIT_BASKET = registerMetaTileEntity(18210,
                new MetaTileEntityDroneDepositBasket(susyId("drone_deposit_basket"), Materials.Polyethylene, 4));
        ADVANCED_DRONE_DEPOSIT_BASKET = registerMetaTileEntity(18211,
                new MetaTileEntityDroneDepositBasket(susyId("advanced_drone_deposit_basket"), Materials.Epoxy, 16));

        // Boilers
        LARGE_BRONZE_BOILER = registerMetaTileEntity(18300,
                new MetaTileEntitySuSyLargeBoiler(susyId("large_boiler.bronze"), SuSyBoilerType.BRONZE));
        LARGE_STEEL_BOILER = registerMetaTileEntity(18301,
                new MetaTileEntitySuSyLargeBoiler(susyId("large_boiler.steel"), SuSyBoilerType.STEEL));
        STEAM_BOILER_COAL_BRONZE = registerMetaTileEntity(18302,
                new SuSyCoalBoiler(susyId("steam_boiler_coal.bronze"), false));
        STEAM_BOILER_COAL_STEEL = registerMetaTileEntity(18303,
                new SuSyCoalBoiler(susyId("steam_boiler_coal.steel"), true));
        STEAM_BOILER_LIQUID_BRONZE = registerMetaTileEntity(18304,
                new SuSyLiquidBoiler(susyId("steam_boiler_liquid.bronze"), false));
        STEAM_BOILER_LIQUID_STEEL = registerMetaTileEntity(18305,
                new SuSyLiquidBoiler(susyId("steam_boiler_liquid.steel"), true));

        // Large Steam Machines
        LARGE_STEAM_HAMMER = registerMetaTileEntity(18320,
                new MetaTileEntitySuSyLargeHammer(susyId("large_steam_hammer")));
        LOG_WASHER = registerMetaTileEntity(18321, new MetaTileEntitySuSyLogWasher(susyId("log_washer")));

        // Fuel Cells
        FUEL_CELL[0] = registerMetaTileEntity(18400,
                new MetaTileEntityFuelCell(susyId("fuel_cell.ev"), SuSyRecipeMaps.FUEL_CELL_RECIPES,
                        SusyTextures.FUEL_CELL_OVERLAY, 4, GTUtility.defaultTankSizeFunction, 800, 500));
        FUEL_CELL[1] = registerMetaTileEntity(18401,
                new MetaTileEntityFuelCell(susyId("fuel_cell.iv"), SuSyRecipeMaps.FUEL_CELL_RECIPES,
                        SusyTextures.FUEL_CELL_OVERLAY, 5, GTUtility.defaultTankSizeFunction, 1000, 800));

        // Combustion Generators
        COMBUSTION_GENERATOR[0] = registerMetaTileEntity(18402,
                new SuSyMetaTileEntitySingleCombustion(susyId("combustion_generator.lv"),
                        RecipeMaps.COMBUSTION_GENERATOR_FUELS, Textures.COMBUSTION_GENERATOR_OVERLAY, 1,
                        GTUtility.defaultTankSizeFunction));
        COMBUSTION_GENERATOR[1] = registerMetaTileEntity(18403,
                new SuSyMetaTileEntitySingleCombustion(susyId("combustion_generator.mv"),
                        RecipeMaps.COMBUSTION_GENERATOR_FUELS, Textures.COMBUSTION_GENERATOR_OVERLAY, 2,
                        GTUtility.defaultTankSizeFunction));
        COMBUSTION_GENERATOR[2] = registerMetaTileEntity(18404,
                new SuSyMetaTileEntitySingleCombustion(susyId("combustion_generator.hv"),
                        RecipeMaps.COMBUSTION_GENERATOR_FUELS, Textures.COMBUSTION_GENERATOR_OVERLAY, 3,
                        GTUtility.defaultTankSizeFunction));

        BEAM_IMPORT = registerMetaTileEntity(18500,
                new MetaTileEntityBeamLineHatch(susyId("beam_import_hatch"), false));
        BEAM_EXPORT = registerMetaTileEntity(18501, new MetaTileEntityBeamLineHatch(susyId("beam_export_hatch"), true));

        INDUCTION_FURNACE = registerMetaTileEntity(18502,
                new MetaTileEntityInductionFurnace(susyId("induction_furnace")));

        registerSimpleMTE(RESISTANCE_FURNACE, 12, 18503, "resistance_furnace", SuSyRecipeMaps.RESISTANCE_FURNACE,
                Textures.ELECTRIC_FURNACE_OVERLAY, true, GTUtility.defaultTankSizeFunction);
        LARGE_RES = registerMetaTileEntity(18520,
                new MetaTileEntityLargeRES(susyId("large_railroad_engineering_station")));
        LAYUP_MACHINE = registerMetaTileEntity(18521, new MetaTileEntityLayupMachine(susyId("layup_machine")));

        LUNAR_BUCKET_WHEEL_EXCAVATOR = registerMetaTileEntity(18522,
                new MetaTileEntityLunarBucketWheelExcavator(susyId("lunar_bucket_wheel_excavator")));

        LUNAR_LAUNCH_COMPLEX = registerMetaTileEntity(18523,
                new MetaTileEntityLunarLaunchComplex(susyId("lunar_launch_complex")));

        SOLAR_FURNACE = registerMetaTileEntity(18524, new MetaTileEntitySolarFurnace(susyId("solar_furnace")));

        FLUID_SAMPLES_STORAGE = registerMetaTileEntity(18525,
                new MetaTileEntityFluidSamplesStorage(susyId("fluid_samples_storage")));

        ACTIVE_MUFFLER = registerMetaTileEntity(18526,
                new MetaTileEntityActiveMuffler(susyId("muffler_active")));

        ACTIVE_CLARIFIER_VAT = registerMetaTileEntity(18527, new MetaTileEntityFluidActiveCasing(
                susyId("active_clarifier_vat"), SusyTextures.CLARIFIER_VAT_RENDERER,
                MetaTileEntityFluidActiveCasing.EffectMode.CLARIFIER, 1));

        EXTENDED_CHISEL_MAKER = registerMetaTileEntity(18528,
                new MetaTileEntityExtendedChiselMaker(susyId("extended_chisel_maker")));

        // Tanks

        WOOD_TANK_CONTROLLER = registerMetaTileEntity(18530,
                new MetaTileEntitySuSyMultiblockTank(susyId("tank.wood"), SuSyTankType.WOOD));
        STEEL_TANK_CONTROLLER = registerMetaTileEntity(18531,
                new MetaTileEntitySuSyMultiblockTank(susyId("tank.steel"), SuSyTankType.STEEL));
        MONEL_TANK_CONTROLLER = registerMetaTileEntity(18532,
                new MetaTileEntitySuSyMultiblockTank(susyId("tank.monel_400"), SuSyTankType.MONEL));
        STAINLESS_STEEL_TANK_CONTROLLER = registerMetaTileEntity(18533,
                new MetaTileEntitySuSyMultiblockTank(susyId("tank.stainless_steel"), SuSyTankType.STAINLESS_STEEL));
        TITANIUM_TANK_CONTROLLER = registerMetaTileEntity(18534,
                new MetaTileEntitySuSyMultiblockTank(susyId("tank.titanium"), SuSyTankType.TITANIUM));
        TUNGSTEN_STEEL_TANK_CONTROLLER = registerMetaTileEntity(18535,
                new MetaTileEntitySuSyMultiblockTank(susyId("tank.tungsten_steel"), SuSyTankType.TUNGSTEN_STEEL));

        WOOD_TANK_VALVES = gregtech.common.metatileentities.MetaTileEntities.WOODEN_TANK_VALVE;
        STEEL_TANK_VALVES = gregtech.common.metatileentities.MetaTileEntities.STEEL_TANK_VALVE;

        MONEL_TANK_VALVES = registerMetaTileEntity(18540,
                new MetaTileEntitySuSyTankValve(susyId("tank_valve.monel_400"), SuSyTankType.MONEL));
        STAINLESS_STEEL_TANK_VALVES = registerMetaTileEntity(18541,
                new MetaTileEntitySuSyTankValve(susyId("tank_valve.stainless_steel"), SuSyTankType.STAINLESS_STEEL));
        TITANIUM_TANK_VALVES = registerMetaTileEntity(18542,
                new MetaTileEntitySuSyTankValve(susyId("tank_valve.titanium"), SuSyTankType.TITANIUM));
        TUNGSTEN_STEEL_TANK_VALVES = registerMetaTileEntity(18543,
                new MetaTileEntitySuSyTankValve(susyId("tank_valve.tungsten_steel"), SuSyTankType.TUNGSTEN_STEEL));

        // Tanks up to 18543

        registerSimpleMTE(REACTIVE_ION_ETCHER, 12, 18544, "reactive_ion_etcher", SuSyRecipeMaps.RIE,
                SusyTextures.RIE_OVERLAY, true);
        registerSimpleMTE(RESIST_PROCESSOR, 12, 18557, "resist_processor", SuSyRecipeMaps.RESIST_PROCESSOR,
                SusyTextures.RESIST_PROCESSOR_OVERLAY, true);
        registerSimpleMTE(PLASMA_ASHER, 12, 18570, "plasma_asher", SuSyRecipeMaps.PLASMA_ASHER,
                SusyTextures.PLASMA_ASHER_OVERLAY, true);
        registerSimpleMTE(WIRE_BONDER, 12, 18583, "wire_bonder", SuSyRecipeMaps.WIRE_BONDING,
                SusyTextures.WIRE_BONDER_OVERLAY, true);

        // Siege elements: 18600-18700
        DEFOLIATOR[0] = registerMetaTileEntity(18600,
                new MetaTileEntityDefoliator(susyId("defoliator.lv"), SusyTextures.DEFOLIATOR_OVERLAY, 1));
        INTERFERENCE_DYNAMO[0] = registerMetaTileEntity(18610,
                new MetaTileEntityInterferenceDynamo(susyId("interference_dynamo.lv"),
                        SusyTextures.INTERFERENCE_DYNAMO_OVERLAY, 1));
        TOXIC_SPEWER[0] = registerMetaTileEntity(18620,
                new MetaTileEntityToxicSpewer(susyId("toxic_spewer.lv"), SusyTextures.TOXIC_SPEWER_OVERLAY, 1));
        HYDROCARBON_SATURATOR[0] = registerMetaTileEntity(18630,
                new MetaTileEntityHydrocarbonSaturator(susyId("hydrocarbon_saturator.lv"),
                        SusyTextures.HYDROCARBON_SATURATOR_OVERLAY, 1));
        DUST_AGITATOR[0] = registerMetaTileEntity(18640,
                new MetaTileEntityDustAgitator(susyId("dust_agitator.lv"), SusyTextures.DUST_AGITATOR_OVERLAY, 1));
        FED_BEACON[0] = registerMetaTileEntity(18650,
                new MetaTileEntityFederationDropBeacon(susyId("fed_beacon.lv"), SusyTextures.FEDERATION_DROP_OVERLAY,
                        1));
        FED_REINFORCER[0] = registerMetaTileEntity(18660,
                new MetaTileEntityFederationReinforcementBeacon(susyId("fed_reinforcer.lv"),
                        SusyTextures.FEDERATION_DROP_OVERLAY, 1));

        // IRON_CURTAIN = registerMetaTileEntity(18700, new MetaTileEntityIronCurtain(susyId("iron_curtain")));
        ARTILLERY = registerMetaTileEntity(18701, new MetaTileEntityArtillery(susyId("artillery_380mm_single")));
        WARHEAD_WORKSHOP = registerMetaTileEntity(18702, new MetaTileEntityWarheadWorkshop(susyId("warhead_workshop")));
        RADAR = registerMetaTileEntity(18703, new MetaTileEntityRadar(susyId("radar")));

        // Leave a small gap for creative sources of stuff please, I suggest 18900 - 18950
        CREATIVE_PARTICLE_SOURCE = registerMetaTileEntity(18900, new MetaTileEntityCreativeParticleSource());
    }

    private static void registerSimpleSteamMTE(SuSySimpleSteamMetaTileEntity[] machines, int startId, String name,
                                               RecipeMap<?> recipeMap, SuSySteamProgressIndicator progressIndicator,
                                               ICubeRenderer texture,
                                               boolean isBricked) {
        registerSimpleSteamMTE(machines, startId, name, recipeMap, progressIndicator, texture, isBricked, false);
    }

    private static void registerSimpleSteamMTE(SuSySimpleSteamMetaTileEntity[] machines, int startId, String name,
                                               RecipeMap<?> recipeMap, SuSySteamProgressIndicator progressIndicator,
                                               ICubeRenderer texture,
                                               boolean isBricked, boolean ulvOnly) {
        machines[0] = registerMetaTileEntity(startId,
                new SuSySimpleSteamMetaTileEntity(susyId(String.format("%s.bronze", name)), recipeMap,
                        progressIndicator, texture, isBricked, false, ulvOnly));
        machines[1] = registerMetaTileEntity(startId + 1,
                new SuSySimpleSteamMetaTileEntity(susyId(String.format("%s.steel", name)), recipeMap, progressIndicator,
                        texture, isBricked, true, ulvOnly));
    }

    private static void registerSimpleMTE(SimpleMachineMetaTileEntity[] machines, int maxTier, int startId, String name,
                                          RecipeMap<?> map, ICubeRenderer texture, boolean hasFrontFacing) {
        for (int i = 0; i <= maxTier; i++) {
            machines[i] = registerMetaTileEntity(startId + i,
                    new SimpleMachineMetaTileEntity(
                            susyId(String.format("%s.%s", name, GTValues.VN[i + 1].toLowerCase())), map, texture, i + 1,
                            hasFrontFacing));
        }
    }

    private static void registerSimpleMTE(SimpleMachineMetaTileEntity[] machines, int maxTier, int startId, String name,
                                          RecipeMap<?> map, ICubeRenderer texture, boolean hasFrontFacing,
                                          Function<Integer, Integer> tankScalingFunction) {
        for (int i = 0; i <= maxTier; i++) {
            machines[i] = registerMetaTileEntity(startId + i,
                    new SimpleMachineMetaTileEntity(
                            susyId(String.format("%s.%s", name, GTValues.VN[i + 1].toLowerCase())), map, texture, i + 1,
                            hasFrontFacing, tankScalingFunction));
        }
    }

    private static void registerContinuousMachineMTE(ContinuousMachineMetaTileEntity[] machines, int maxTier,
                                                     int startId, String name, RecipeMap<?> map, ICubeRenderer texture,
                                                     boolean hasFrontFacing,
                                                     Function<Integer, Integer> tankScalingFunction) {
        for (int i = 0; i <= maxTier; i++) {
            machines[i] = registerMetaTileEntity(startId + i,
                    new ContinuousMachineMetaTileEntity(
                            susyId(String.format("%s.%s", name, GTValues.VN[i + 1].toLowerCase())), map, texture, i + 1,
                            hasFrontFacing, tankScalingFunction));
        }
    }

    private static void registerCatalystMTE(CatalystMachineMetaTileEntity[] machines, int maxTier, int startId,
                                            String name, RecipeMap<?> map, ICubeRenderer texture,
                                            boolean hasFrontFacing,
                                            Function<Integer, Integer> tankScalingFunction) {
        for (int i = 0; i <= maxTier; i++) {
            machines[i] = registerMetaTileEntity(startId + i,
                    new CatalystMachineMetaTileEntity(
                            susyId(String.format("%s.%s", name, GTValues.VN[i + 1].toLowerCase())), map, texture, i + 1,
                            hasFrontFacing, tankScalingFunction));
        }
    }

    private static void registerCatalystMTE(CatalystMachineMetaTileEntity[] machines, int maxTier, int startId,
                                            String name, RecipeMap<?> map, ICubeRenderer texture,
                                            boolean hasFrontFacing) {
        registerCatalystMTE(machines, maxTier, startId, name, map, texture, hasFrontFacing,
                GTUtility.defaultTankSizeFunction);
    }

    static {

        STEAM_LATEX_COLLECTOR = new PseudoMultiSteamMachineMetaTileEntity[2];
        STEAM_VULCANIZING_PRESS = new SuSySimpleSteamMetaTileEntity[2];
        STEAM_ROASTER = new SuSySimpleSteamMetaTileEntity[2];

        STEAM_MIXER = new SuSySimpleSteamMetaTileEntity[2];
        STEAM_VACUUM_CHAMBER = new SuSySimpleSteamMetaTileEntity[2];
        STEAM_BATCH_REACTOR = new SuSySimpleSteamMetaTileEntity[2];
        STEAM_DISTILLER = new SuSySimpleSteamMetaTileEntity[2];

        LATEX_COLLECTOR = new PseudoMultiMachineMetaTileEntity[GTValues.EV];
        VULCANIZING_PRESS = new CatalystMachineMetaTileEntity[GTValues.EV];
        ROASTER = new CatalystMachineMetaTileEntity[GTValues.OpV];
        VACUUM_CHAMBER = new SimpleMachineMetaTileEntity[GTValues.OpV];

        CONTINUOUS_STIRRED_TANK_REACTOR = new ContinuousMachineMetaTileEntity[GTValues.OpV];
        FIXED_BED_REACTOR = new ContinuousMachineMetaTileEntity[GTValues.OpV];
        TRICKLE_BED_REACTOR = new ContinuousMachineMetaTileEntity[GTValues.OpV];
        BUBBLE_COLUMN_REACTOR = new ContinuousMachineMetaTileEntity[GTValues.OpV];

        BATCH_REACTOR = new SimpleMachineMetaTileEntity[GTValues.OpV];

        CRYSTALLIZER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        DRYER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        ION_EXCHANGE_COLUMN = new SimpleMachineMetaTileEntity[GTValues.OpV];
        ZONE_REFINER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        TUBE_FURNACE = new SimpleMachineMetaTileEntity[GTValues.OpV];

        UV_LIGHT_BOX = new SimpleMachineMetaTileEntity[GTValues.OpV];
        CVD = new SimpleMachineMetaTileEntity[GTValues.OpV];
        ALD = new SimpleMachineMetaTileEntity[GTValues.OpV];
        ION_IMPLANTER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        SPUTTER_DEPOSITION = new SimpleMachineMetaTileEntity[GTValues.OpV];
        SCREEN_PRINTER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        EVAPORATION_DEPOSITION = new SimpleMachineMetaTileEntity[GTValues.OpV];

        FLUID_COMPRESSOR = new SimpleMachineMetaTileEntity[GTValues.OpV];
        FLUID_DECOMPRESSOR = new SimpleMachineMetaTileEntity[GTValues.OpV];
        WEAPONS_FACTORY = new SimpleMachineMetaTileEntity[GTValues.OpV];

        ELECTROSTATIC_SEPARATOR = new SimpleMachineMetaTileEntity[GTValues.OpV];
        TEXTILE_SPINNER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        POLISHING_MACHINE = new SimpleMachineMetaTileEntity[GTValues.OpV];

        PHASE_SEPARATOR = new SimpleMachineMetaTileEntity[1];
        SIMPLE_CONDENSER = new SimpleMachineMetaTileEntity[1];
        BATH_CONDENSER = new SimpleMachineMetaTileEntity[1];

        RESISTANCE_FURNACE = new SimpleMachineMetaTileEntity[GTValues.OpV];

        REACTIVE_ION_ETCHER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        RESIST_PROCESSOR = new SimpleMachineMetaTileEntity[GTValues.OpV];
        PLASMA_ASHER = new SimpleMachineMetaTileEntity[GTValues.OpV];
        WIRE_BONDER = new SimpleMachineMetaTileEntity[GTValues.OpV];

    }
}
