package supersymmetry;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.util.ResourceLocation;

import gregtech.api.unification.material.MarkerMaterials.*;
import gregtech.api.unification.material.Material;

public class SuSyValues {

    public static Material[] TierMaterials = new Material[] { Tier.ULV, Tier.LV, Tier.MV, Tier.HV, Tier.EV, Tier.IV,
            Tier.LuV, Tier.ZPM, Tier.UV, Tier.UHV, Tier.UEV, Tier.UIV, Tier.UXV, Tier.OpV, Tier.MAX };
    public static String MODID_IMMERSIVERAILROADING = "immersiverailroading";
    public static String MODID_LITTLE_TILES = "littletiles";

    public static final ModelResourceLocation modelRocket = new ModelResourceLocation(
            new ResourceLocation(Supersymmetry.MODID, "soyuz"), "inventory");
    public static final ModelResourceLocation modelICBM = new ModelResourceLocation(
            new ResourceLocation(Supersymmetry.MODID, "icbm"), "inventory");
    public static ModelResourceLocation modelLunarRocket = new ModelResourceLocation(
            new ResourceLocation(Supersymmetry.MODID, "lunar_rocket"), "inventory");
    public static ModelResourceLocation modelEarthLandingSystem = new ModelResourceLocation(
            new ResourceLocation(Supersymmetry.MODID, "earth_landing_system"), "inventory");
    public static final ModelResourceLocation modelSoyuzOrbiter = new ModelResourceLocation(
            new ResourceLocation(Supersymmetry.MODID, "soyuz_orbiter"), "inventory");

    public static final double G0 = 9.81;
    public static final double GRAVITATIONAL_CONSTANT = 6.6743e-11;
}
