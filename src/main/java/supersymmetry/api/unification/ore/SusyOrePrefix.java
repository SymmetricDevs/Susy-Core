package supersymmetry.api.unification.ore;

import static gregtech.api.unification.ore.OrePrefix.Flags.ENABLE_UNIFICATION;

import gregtech.api.GTValues;
import gregtech.api.unification.material.info.MaterialFlags;
import gregtech.api.unification.material.info.MaterialIconType;
import gregtech.api.unification.ore.OrePrefix;
import supersymmetry.api.unification.material.info.SuSyMaterialFlags;
import supersymmetry.api.unification.material.info.SuSyMaterialIconType;
import supersymmetry.api.unification.material.properties.SuSyPropertyKey;

public class SusyOrePrefix {

    public static final OrePrefix pipeTinyTanklessFluid = new OrePrefix("pipeTinyTanklessFluid", GTValues.M / 2, null,
            null, OrePrefix.Flags.ENABLE_UNIFICATION, null);
    public static final OrePrefix pipeSmallTanklessFluid = new OrePrefix("pipeSmallTanklessFluid", GTValues.M, null,
            null, OrePrefix.Flags.ENABLE_UNIFICATION, null);
    public static final OrePrefix pipeNormalTanklessFluid = new OrePrefix("pipeNormalTanklessFluid", GTValues.M * 3,
            null, null, OrePrefix.Flags.ENABLE_UNIFICATION, null);
    public static final OrePrefix pipeLargeTanklessFluid = new OrePrefix("pipeLargeTanklessFluid", GTValues.M * 6,
            null, null, OrePrefix.Flags.ENABLE_UNIFICATION, null);
    public static final OrePrefix pipeHugeTanklessFluid = new OrePrefix("pipeHugeTanklessFluid", GTValues.M * 12,
            null, null, OrePrefix.Flags.ENABLE_UNIFICATION, null);

    // Restrictive variants: high resistance, so routing prefers them last
    public static final OrePrefix pipeTinyRestrictiveTanklessFluid = new OrePrefix("pipeTinyRestrictiveTanklessFluid",
            GTValues.M / 2, null, null, OrePrefix.Flags.ENABLE_UNIFICATION, null);
    public static final OrePrefix pipeSmallRestrictiveTanklessFluid = new OrePrefix(
            "pipeSmallRestrictiveTanklessFluid", GTValues.M, null, null, OrePrefix.Flags.ENABLE_UNIFICATION, null);
    public static final OrePrefix pipeNormalRestrictiveTanklessFluid = new OrePrefix(
            "pipeNormalRestrictiveTanklessFluid", GTValues.M * 3, null, null, OrePrefix.Flags.ENABLE_UNIFICATION,
            null);
    public static final OrePrefix pipeLargeRestrictiveTanklessFluid = new OrePrefix(
            "pipeLargeRestrictiveTanklessFluid", GTValues.M * 6, null, null, OrePrefix.Flags.ENABLE_UNIFICATION,
            null);
    public static final OrePrefix pipeHugeRestrictiveTanklessFluid = new OrePrefix(
            "pipeHugeRestrictiveTanklessFluid", GTValues.M * 12, null, null, OrePrefix.Flags.ENABLE_UNIFICATION,
            null);

    public static final OrePrefix oreGabbro = new OrePrefix("oreGabbro", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreGneiss = new OrePrefix("oreGneiss", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreLimestone = new OrePrefix("oreLimestone", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix orePhyllite = new OrePrefix("orePhyllite", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreQuartzite = new OrePrefix("oreQuartzite", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreShale = new OrePrefix("oreShale", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreSlate = new OrePrefix("oreSlate", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreSoapstone = new OrePrefix("oreSoapstone", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreKimberlite = new OrePrefix("oreKimberlite", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);
    public static final OrePrefix oreAnorthosite = new OrePrefix("oreAnorthosite", -1L, null, MaterialIconType.ore,
            OrePrefix.Flags.ENABLE_UNIFICATION, OrePrefix.Conditions.hasOreProperty);

    public static final OrePrefix catalystBed = new OrePrefix("catalystBed", GTValues.M * 4, null,
            SuSyMaterialIconType.catalystBed, OrePrefix.Flags.ENABLE_UNIFICATION,
            mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_CATALYST_BED));
    public static final OrePrefix catalystPellet = new OrePrefix("catalystPellet", GTValues.M / 4, null,
            SuSyMaterialIconType.catalystPellet, OrePrefix.Flags.ENABLE_UNIFICATION,
            mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_CATALYST_PELLET));

    // Sheeted Frames (10 ingots of materials in, 12 sheeted frames out)
    // M *10 / 12 [5/6] = materialAmount (I do not know what M means), 1L =
    // ENABLE_UNIFICATION
    // public static OrePrefix frameGt = new OrePrefix("frameGt", M * 2, null, null,
    // ENABLE_UNIFICATION, material ->
    // material.hasFlag(GENERATE_FRAME)); [for reference]
    public static final OrePrefix sheetedFrame = new OrePrefix("sheetedFrame", (GTValues.M * 5) / 6, null,
            SuSyMaterialIconType.sheetedFrame, ENABLE_UNIFICATION,
            (material) -> material.hasFlag(MaterialFlags.GENERATE_FRAME));

    // Tiered Catalysts Beds

    public static final OrePrefix catalystBedReduction = new OrePrefix("catalystBedReduction", GTValues.M, null,
            SuSyMaterialIconType.catalystBed, OrePrefix.Flags.ENABLE_UNIFICATION, mat -> false);
    public static final OrePrefix catalystBedOxidation = new OrePrefix("catalystBedOxidation", GTValues.M, null,
            SuSyMaterialIconType.catalystBed, OrePrefix.Flags.ENABLE_UNIFICATION, mat -> false);
    public static final OrePrefix catalystBedCracking = new OrePrefix("catalystBedCracking", GTValues.M, null,
            SuSyMaterialIconType.catalystBed, OrePrefix.Flags.ENABLE_UNIFICATION, mat -> false);
    public static final OrePrefix catalystBedZieglerNatta = new OrePrefix("catalystBedZieglerNatta", GTValues.M, null,
            SuSyMaterialIconType.catalystBed, OrePrefix.Flags.ENABLE_UNIFICATION, mat -> false);

    // Tiered Catalyst Pellets

    public static final OrePrefix catalystPelletReduction = new OrePrefix("catalystPelletReduction", GTValues.M * 4,
            null, SuSyMaterialIconType.catalystPellet, OrePrefix.Flags.ENABLE_UNIFICATION, mat -> false);
    public static final OrePrefix catalystPelletOxidation = new OrePrefix("catalystPelletOxidation", GTValues.M * 4,
            null, SuSyMaterialIconType.catalystPellet, OrePrefix.Flags.ENABLE_UNIFICATION, mat -> false);
    public static final OrePrefix catalystPelletCracking = new OrePrefix("catalystPelletCracking", GTValues.M * 4, null,
            SuSyMaterialIconType.catalystPellet, OrePrefix.Flags.ENABLE_UNIFICATION, mat -> false);
    public static final OrePrefix catalystPelletZieglerNatta = new OrePrefix("catalystPelletZieglerNatta",
            GTValues.M * 4, null, SuSyMaterialIconType.catalystPellet, OrePrefix.Flags.ENABLE_UNIFICATION,
            mat -> false);

    // Ore Processing Intermediates

    public static final OrePrefix sifted = new OrePrefix("dustSifted", -1, null, SuSyMaterialIconType.sifted,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_SIFTED));
    public static final OrePrefix flotated = new OrePrefix("dustFlotated", -1, null, SuSyMaterialIconType.flotated,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_FLOTATED));
    public static final OrePrefix concentrate = new OrePrefix("dustConcentrate", -1, null,
            SuSyMaterialIconType.concentrate, OrePrefix.Flags.ENABLE_UNIFICATION,
            mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_CONCENTRATE));

    // Fiber
    public static final OrePrefix fiber = new OrePrefix("fiber", GTValues.M / 8, null, SuSyMaterialIconType.fiber,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_FIBER));
    public static final OrePrefix wetFiber = new OrePrefix("fiberWet", GTValues.M / 8, null,
            SuSyMaterialIconType.wetFiber, OrePrefix.Flags.ENABLE_UNIFICATION,
            mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_WET_FIBER));
    public static final OrePrefix thread = new OrePrefix("thread", GTValues.M / 8, null, SuSyMaterialIconType.thread,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_THREAD));

    // Wet dust
    public static final OrePrefix dustWet = new OrePrefix("dustWet", -1, null, SuSyMaterialIconType.dustWet,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_WET_DUST));

    // Electrode
    public static final OrePrefix electrode = new OrePrefix("electrode", GTValues.M, null,
            SuSyMaterialIconType.electrode, OrePrefix.Flags.ENABLE_UNIFICATION,
            mat -> mat.hasFlag(SuSyMaterialFlags.SUPERALLOY));

    // Mill ball
    public static final OrePrefix millBall = new OrePrefix("millBall", GTValues.M, null, SuSyMaterialIconType.millBall,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasProperty(SuSyPropertyKey.MILL_BALL));

    // pins
    public static final OrePrefix pin = new OrePrefix("pin", GTValues.M, null, SuSyMaterialIconType.pin,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_PINS));

    public static final OrePrefix target = new OrePrefix("target", GTValues.M, null, SuSyMaterialIconType.target,
            OrePrefix.Flags.ENABLE_UNIFICATION, mat -> mat.hasFlag(SuSyMaterialFlags.GENERATE_SPUTTERING_TARGET));

    // Warfare
    public static final OrePrefix linerConical = new OrePrefix("linerConical", GTValues.M * 18, null,
            SuSyMaterialIconType.linerConical, ENABLE_UNIFICATION, mat -> mat.hasProperty(SuSyPropertyKey.ELASTICITY));

    public static final OrePrefix chargeExplosive = new OrePrefix("chargeExplosive", GTValues.M * 18, null,
            SuSyMaterialIconType.chargeExplosive, ENABLE_UNIFICATION,
            mat -> mat.hasProperty(SuSyPropertyKey.EXPLOSIVE));

    public static final OrePrefix ballast = new OrePrefix("ballast", GTValues.M * 18, null,
            SuSyMaterialIconType.ballast, ENABLE_UNIFICATION,
            material -> material.hasProperty(SuSyPropertyKey.DENSITY) &&
                    !material.hasProperty(SuSyPropertyKey.EXPLOSIVE));

    public static final OrePrefix bearingBall = new OrePrefix("bearingBall", GTValues.M * 1, null,
            SuSyMaterialIconType.bearingBall, ENABLE_UNIFICATION,
            material -> material.hasProperty(SuSyPropertyKey.DENSITY) &&
                    !material.hasProperty(SuSyPropertyKey.EXPLOSIVE));

    static {
        millBall.maxStackSize = 1;
    }
}
