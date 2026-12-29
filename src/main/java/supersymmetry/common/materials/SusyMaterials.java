package supersymmetry.common.materials;

import static supersymmetry.api.unification.material.properties.ElasticityProperty.ofBulkModulusAndShearModulus;
import static supersymmetry.api.unification.material.properties.SuSyMaterialProperties.*;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import gregtech.api.GregTechAPI;
import gregtech.api.fluids.FluidBuilder;
import gregtech.api.fluids.store.FluidStorageKeys;
import gregtech.api.unification.material.Material;
import gregtech.api.unification.material.Materials;
import gregtech.api.unification.material.info.MaterialFlag;
import gregtech.api.unification.material.info.MaterialFlags;
import gregtech.api.unification.material.properties.*;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import supersymmetry.api.SusyLog;
import supersymmetry.api.unification.material.info.SuSyMaterialFlags;
import supersymmetry.api.unification.material.properties.*;

public class SusyMaterials {

    public static Material ManganeseIronArsenicPhosphide;
    public static Material PraseodymiumNickel;
    public static Material GadoliniumSiliconGermanium;
    public static Material MolybdenumDisilicide;
    public static Material Gabbro;
    public static Material Gneiss;
    public static Material Limestone;
    public static Material Phyllite;
    public static Material Shale;
    public static Material Slate;
    public static Material Kimberlite;
    public static Material Anorthosite;
    public static Material Leucobasalt;
    public static Material KreepAnorthosite;
    public static Material Latex;
    public static Material Mud;
    public static Material Seawater;
    public static Material MidgradeLubricant;
    public static Material PremiumLubricant;
    public static Material SupremeLubricant;
    public static Material Coolant;
    public static Material AdvancedCoolant;
    public static Material LubricatingOil;
    public static Material MetallizedBoPET;
    public static Material AluminiumAlloy6061;
    public static Material AluminiumAlloy7075;
    public static Material AluminiumAlloyMg6;
    public static Material Monel400;

    public static Material RefractoryGunningMixture;
    public static Material HotSoftenedWater;

    // Minerals
    public static Material Anorthite;
    public static Material Albite;
    public static Material Oligoclase;
    public static Material Andesine;
    public static Material Labradorite;
    public static Material Bytownite;
    public static Material Clinochlore;
    public static Material Augite;
    public static Material Dolomite;
    public static Material Muscovite;
    public static Material Forsterite;
    public static Material Lizardite;
    public static Material Fluorite;

    // Thermodynamic materials
    public static Material PreheatedAir;

    public static Material RP_1;

    // Fluorinated Ketones
    public static Material FC75;
    public static Material WarmFC75;

    // Fuels
    public static Material LOX;

    // Explosives
    // public static Material Nitroglycerin;

    public static void init() {
        SuSyElementMaterials.init();
        SuSyFirstDegreeMaterials.init();
        SuSySecondDegreeMaterials.init();
        SuSyOrganicChemistryMaterials.init();
        SuSyHighDegreeMaterials.init();
        SuSyUnknownCompositionMaterials.init();
        changeProperties();
    }

    private static void changeProperties() {
        // removeProperty(PropertyKey.ORE, Materials.Graphite);

        removeProperty(PropertyKey.ORE, Materials.Soapstone);
        removeProperty(PropertyKey.ORE, Materials.Quartzite);
        removeProperty(PropertyKey.ORE, Materials.Mica);
        removeProperty(PropertyKey.FLUID_PIPE, Materials.Lead);
        Materials.Lead.setProperty(PropertyKey.FLUID_PIPE, new FluidPipeProperties(1200, 8, true, true, false, false));

        // Add dusts and fluids for elements that do not have them
        Materials.Iodine.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Scandium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Germanium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Selenium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Bromine.setProperty(PropertyKey.FLUID,
                new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.Rubidium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Strontium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Zirconium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Technetium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Tellurium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Praseodymium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Promethium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Gadolinium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Terbium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Dysprosium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Holmium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Erbium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Thulium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Ytterbium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Hafnium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Rhenium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Thallium.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.CalciumChloride.setProperty(PropertyKey.FLUID,
                new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.MagnesiumChloride.setProperty(PropertyKey.FLUID,
                new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.RockSalt.setProperty(PropertyKey.FLUID,
                new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.Salt.setProperty(PropertyKey.FLUID, new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.SodiumHydroxide.setProperty(PropertyKey.FLUID,
                new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.Sodium.setProperty(PropertyKey.FLUID, new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.Phosphorus.setProperty(PropertyKey.INGOT, new IngotProperty());
        Materials.Phosphorus.setProperty(PropertyKey.FLUID,
                new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder().temperature(317)));
        Materials.Phosphorus.setMaterialRGB(0xfffed6);

        Materials.HydrochloricAcid.setFormula("(H2O)(HCl)", true);

        Materials.HydrofluoricAcid.setFormula("(H2O)(HF)", true);

        removeProperty(PropertyKey.FLUID, Materials.Dimethyldichlorosilane);
        Materials.Dimethyldichlorosilane.setProperty(PropertyKey.FLUID,
                new FluidProperty(FluidStorageKeys.LIQUID, new FluidBuilder()));

        Materials.Iron3Chloride.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Nitrochlorobenzene.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Dichlorobenzene.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Dichlorobenzidine.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.PhthalicAcid.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.DiphenylIsophtalate.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Diaminobenzidine.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.PolyvinylAcetate.setProperty(PropertyKey.DUST, new DustProperty());

        Materials.Platinum.addFlags(SuSyMaterialFlags.GENERATE_CATALYST_BED);

        Materials.Cobalt.addFlags(SuSyMaterialFlags.GENERATE_CATALYST_BED);

        Materials.Palladium.addFlags(SuSyMaterialFlags.GENERATE_CATALYST_BED);

        Materials.Rhodium.addFlags(SuSyMaterialFlags.GENERATE_CATALYST_BED);

        Materials.Copper.addFlags(SuSyMaterialFlags.GENERATE_CATALYST_BED);

        Materials.Electrum.setProperty(PropertyKey.ORE, new OreProperty());

        Materials.Hydrogen.addFlags(MaterialFlags.FLAMMABLE);

        if (GregTechAPI.materialManager.getMaterial("rp_one") == null) {
            Materials.Agar.setProperty(SuSyPropertyKey.SOLID_ROCKET_FUEL, new SolidRocketFuelProperty(1, 1, 200, 0));
        }

        addElectromagneticProperties();
        addDensityProperties();
        addExplosiveProperties();
        addElasticityProperties();
    }

    private static void addElectromagneticProperties() {
        final double conductor = 0.9995D;
        final double semiconductor = 0.5D;
        final double insulator = 0.01D;

        // Conductors
        addEM(Materials.Aluminium, 0.9996D);
        addEM(Materials.Barium, conductor);
        addEM(Materials.Beryllium, conductor);
        addEM(Materials.Bismuth, conductor);
        addEM(Materials.Cadmium, conductor);
        addEM(Materials.Calcium, conductor);
        addEM(Materials.Cerium, conductor);
        addEM(Materials.Chrome, conductor);
        addEM(Materials.Cobalt, conductor);
        addEM(Materials.Copper, conductor);
        addEM(Materials.Dysprosium, conductor);
        addEM(Materials.Gallium, conductor);
        addEM(Materials.Gold, 0.9997D);
        addEM(Materials.Hafnium, conductor);
        addEM(Materials.Holmium, conductor);
        addEM(Materials.Indium, conductor);
        addEM(Materials.Iridium, conductor);
        addEM(Materials.Iron, conductor);
        addEM(Materials.Lanthanum, conductor);
        addEM(Materials.Lead, conductor);
        addEM(Materials.Lithium, conductor);
        addEM(Materials.Lutetium, conductor);
        addEM(Materials.Magnesium, conductor);
        addEM(Materials.Molybdenum, conductor);
        addEM(Materials.Neodymium, conductor);
        addEM(Materials.Nickel, conductor);
        addEM(Materials.Niobium, conductor);
        addEM(Materials.Osmium, conductor);
        addEM(Materials.Palladium, conductor);
        addEM(Materials.Platinum, conductor);
        addEM(Materials.Praseodymium, conductor);
        addEM(Materials.Rhodium, conductor);
        addEM(Materials.Ruthenium, conductor);
        addEM(Materials.Samarium, conductor);
        addEM(Materials.Scandium, conductor);
        addEM(Materials.Silver, conductor);
        addEM(Materials.Sodium, conductor);
        addEM(Materials.Strontium, conductor);
        addEM(Materials.Tantalum, conductor);
        addEM(Materials.Technetium, conductor);
        addEM(Materials.Terbium, conductor);
        addEM(Materials.Thallium, conductor);
        addEM(Materials.Thorium, conductor);
        addEM(Materials.Thulium, conductor);
        addEM(Materials.Tin, conductor);
        addEM(Materials.Titanium, conductor);
        addEM(Materials.Tungsten, 0.9995D);
        addEM(Materials.Uranium235, conductor);
        addEM(Materials.Uranium238, conductor);
        addEM(Materials.Vanadium, conductor);
        addEM(Materials.Yttrium, conductor);
        addEM(Materials.Zinc, conductor);
        addEM(Materials.Zirconium, conductor);

        // Semiconductors
        addEM(Materials.Antimony, semiconductor);
        addEM(Materials.Boron, semiconductor);
        addEM(Materials.Germanium, semiconductor);
        addEM(Materials.Silicon, semiconductor);
        addEM(Materials.Tellurium, semiconductor);

        // Insulators
        addEM(Materials.Argon, insulator);
        addEM(Materials.Bromine, insulator);
        addEM(Materials.Iodine, insulator);
        addEM(Materials.Neon, insulator);
    }

    /**
     * Adds density data to pure element materials.
     */
    private static void addDensityProperties() {
        addDensity(Materials.Aluminium, DensityProperty.of(2.699)); // Al
        addDensity(Materials.Antimony, DensityProperty.of(6.431)); // Sb
        addDensity(Materials.Argon, DensityProperty.of(1.72)); // Ar
        addDensity(Materials.Barium, DensityProperty.of(3.369)); // Ba
        addDensity(Materials.Beryllium, DensityProperty.of(1.883)); // Be
        addDensity(Materials.Bismuth, DensityProperty.of(9.485)); // Bi
        addDensity(Materials.Boron, DensityProperty.of(2.483)); // B
        addDensity(Materials.Bromine, DensityProperty.of(3.995)); // Br
        addDensity(Materials.Cadmium, DensityProperty.of(8.368)); // Cd
        addDensity(Materials.Calcium, DensityProperty.of(1.535)); // Ca
        addDensity(Materials.Cerium, DensityProperty.of(9.124)); // Ce
        addDensity(Materials.Chrome, DensityProperty.of(6.599)); // Cr
        addDensity(Materials.Cobalt, DensityProperty.of(9.026)); // Co
        addDensity(Materials.Copper, DensityProperty.of(9.219)); // Cu
        addDensity(Materials.Dysprosium, DensityProperty.of(8.431)); // Dy
        addDensity(Materials.Gallium, DensityProperty.of(6.038)); // Ga
        addDensity(Materials.Germanium, DensityProperty.of(5.28)); // Ge
        addDensity(Materials.Gold, DensityProperty.of(19.283)); // Au
        addDensity(Materials.Hafnium, DensityProperty.of(13.313)); // Hf
        addDensity(Materials.Holmium, DensityProperty.of(8.732)); // Ho
        addDensity(Materials.Indium, DensityProperty.of(7.224)); // In
        addDensity(Materials.Iodine, DensityProperty.of(4.841)); // I
        addDensity(Materials.Iridium, DensityProperty.of(22.304)); // Ir
        addDensity(Materials.Iron, DensityProperty.of(7.903)); // Fe
        addDensity(Materials.Lanthanum, DensityProperty.of(6.139)); // La
        addDensity(Materials.Lead, DensityProperty.of(11.08)); // Pb
        addDensity(Materials.Lithium, DensityProperty.of(0.565)); // Li
        addDensity(Materials.Lutetium, DensityProperty.of(9.786)); // Lu
        addDensity(Materials.Magnesium, DensityProperty.of(1.802)); // Mg
        addDensity(Materials.Molybdenum, DensityProperty.of(10.025)); // Mo
        addDensity(Materials.Neodymium, DensityProperty.of(6.754)); // Nd
        addDensity(Materials.Neon, DensityProperty.of(1.816)); // Ne
        // addDensity(Materials.Neptunium, DensityProperty.of(21.732)); // Np
        addDensity(Materials.Nickel, DensityProperty.of(9.289)); // Ni
        addDensity(Materials.Niobium, DensityProperty.of(8.45)); // Nb
        addDensity(Materials.Osmium, DensityProperty.of(22.36)); // Os
        addDensity(Materials.Palladium, DensityProperty.of(11.759)); // Pd
        addDensity(Materials.Platinum, DensityProperty.of(21.135)); // Pt
        addDensity(Materials.Praseodymium, DensityProperty.of(6.276)); // Pr
        addDensity(Materials.Rhodium, DensityProperty.of(12.398)); // Rh
        addDensity(Materials.Ruthenium, DensityProperty.of(12.385)); // Ru
        addDensity(Materials.Samarium, DensityProperty.of(7.387)); // Sm
        addDensity(Materials.Scandium, DensityProperty.of(2.985)); // Sc
        addDensity(Materials.Silicon, DensityProperty.of(2.313)); // Si
        addDensity(Materials.Silver, DensityProperty.of(10.315)); // Ag
        addDensity(Materials.Sodium, DensityProperty.of(1.033)); // Na
        addDensity(Materials.Strontium, DensityProperty.of(2.578)); // Sr
        addDensity(Materials.Tantalum, DensityProperty.of(16.678)); // Ta
        addDensity(Materials.Technetium, DensityProperty.of(11.418)); // Tc
        addDensity(Materials.Tellurium, DensityProperty.of(5.875)); // Te
        addDensity(Materials.Terbium, DensityProperty.of(8.067)); // Tb
        addDensity(Materials.Thallium, DensityProperty.of(11.348)); // Tl
        addDensity(Materials.Thorium, DensityProperty.of(11.987)); // Th
        addDensity(Materials.Thulium, DensityProperty.of(9.289)); // Tm
        addDensity(Materials.Tin, DensityProperty.of(5.561)); // Sn
        addDensity(Materials.Titanium, DensityProperty.of(4.67)); // Ti
        addDensity(Materials.Tungsten, DensityProperty.of(19.161)); // W
        addDensity(Materials.Uranium235, DensityProperty.of(20.114)); // U
        addDensity(Materials.Uranium238, DensityProperty.of(20.114)); // U
        addDensity(Materials.Vanadium, DensityProperty.of(6.378)); // V
        addDensity(Materials.Yttrium, DensityProperty.of(4.371)); // Y
        addDensity(Materials.Zinc, DensityProperty.of(7.14)); // Zn
        addDensity(Materials.Zirconium, DensityProperty.of(6.446)); // Zr

        // Compounds
        // addDensity(SusyMaterials.Nitroglycerin, DensityProperty.of(1.5931));
        addDensity(Materials.Gunpowder, DensityProperty.of(1.0));
    }

    private static void addExplosiveProperties() {
        // addExplosive(SusyMaterials.Nitroglycerin, ExplosiveProperty.of(6_200_000.0, 227.085, 7820, true));
        addExplosive(Materials.Gunpowder, ExplosiveProperty.of(3_000_000.0, 81.9, 340, false, true));
    }

    private static void addElasticityProperties() {
        addElasticity(Materials.Aluminium, ofBulkModulusAndShearModulus(76, 26)); // Al
        // addElasticity(Materials.Antimony, ofBulkModulusAndShearModulus(32.445, 20.273)); // Sb
        // addElasticity(Materials.Argon, ofBulkModulusAndShearModulus(0.098, 0.266)); // Ar
        // addElasticity(Materials.Barium, ofBulkModulusAndShearModulus(8.259, 4.782)); // Ba
        addElasticity(Materials.Beryllium, ofBulkModulusAndShearModulus(120.019, 133.872)); // Be
        addElasticity(Materials.Bismuth, ofBulkModulusAndShearModulus(27.767, 8.365)); // Bi
        // addElasticity(Materials.Boron, ofBulkModulusAndShearModulus(210.223, 172.392)); // B
        // addElasticity(Materials.Bromine, ofBulkModulusAndShearModulus(4.11, 2.895)); // Br
        // addElasticity(Materials.Cadmium, ofBulkModulusAndShearModulus(41.91, 13.413)); // Cd
        // addElasticity(Materials.Calcium, ofBulkModulusAndShearModulus(17.224, 7.495)); // Ca
        // addElasticity(Materials.Cerium, ofBulkModulusAndShearModulus(39.338, 33.95)); // Ce
        addElasticity(Materials.Chrome, ofBulkModulusAndShearModulus(233.652, 76.972)); // Cr
        addElasticity(Materials.Cobalt, ofBulkModulusAndShearModulus(200.587, 120.256)); // Co
        addElasticity(Materials.Copper, ofBulkModulusAndShearModulus(151.394, 49.843)); // Cu
        // addElasticity(Materials.Dysprosium, ofBulkModulusAndShearModulus(40.246, 26.543)); // Dy
        addElasticity(Materials.Gallium, ofBulkModulusAndShearModulus(50.024, 30.01)); // Ga
        // addElasticity(Materials.Germanium, ofBulkModulusAndShearModulus(57.916, 45.07)); // Ge
        addElasticity(Materials.Gold, ofBulkModulusAndShearModulus(180, 27)); // Au
        // addElasticity(Materials.Hafnium, ofBulkModulusAndShearModulus(108.287, 56.604)); // Hf
        // addElasticity(Materials.Holmium, ofBulkModulusAndShearModulus(43.126, 28.414)); // Ho
        addElasticity(Materials.Indium, ofBulkModulusAndShearModulus(35.245, 11.555)); // In
        // addElasticity(Materials.Iodine, ofBulkModulusAndShearModulus(4.837, 3.174)); // I
        addElasticity(Materials.Iridium, ofBulkModulusAndShearModulus(345.128, 208.901)); // Ir
        addElasticity(Materials.Iron, ofBulkModulusAndShearModulus(207.093, 67.563)); // Fe
        // addElasticity(Materials.Lanthanum, ofBulkModulusAndShearModulus(25.86, 16.922)); // La
        addElasticity(Materials.Lead, ofBulkModulusAndShearModulus(39.516, 11.204)); // Pb
        // addElasticity(Materials.Lithium, ofBulkModulusAndShearModulus(13.804, 4.151)); // Li
        // addElasticity(Materials.Lutetium, ofBulkModulusAndShearModulus(44.851, 28.755)); // Lu
        // addElasticity(Materials.Magnesium, ofBulkModulusAndShearModulus(36.448, 24.389)); // Mg
        addElasticity(Materials.Molybdenum, ofBulkModulusAndShearModulus(262.529, 117.048)); // Mo
        addElasticity(Materials.Neodymium, ofBulkModulusAndShearModulus(33.844, 21.438)); // Nd
        // addElasticity(Materials.Neon, ofBulkModulusAndShearModulus(3.177, 0.597)); // Ne
        // addElasticity(Materials.Neptunium, ofBulkModulusAndShearModulus(166.958, 112.037)); // Np
        addElasticity(Materials.Nickel, ofBulkModulusAndShearModulus(173.808, 91.592)); // Ni
        addElasticity(Materials.Niobium, ofBulkModulusAndShearModulus(172.05, 25.854)); // Nb
        addElasticity(Materials.Osmium, ofBulkModulusAndShearModulus(400.41, 244.666)); // Os
        addElasticity(Materials.Palladium, ofBulkModulusAndShearModulus(166.982, 48.469)); // Pd
        addElasticity(Materials.Platinum, ofBulkModulusAndShearModulus(248.014, 49.52)); // Pt
        // addElasticity(Materials.Praseodymium, ofBulkModulusAndShearModulus(32.21, 16.891)); // Pr
        addElasticity(Materials.Rhodium, ofBulkModulusAndShearModulus(252.9, 150.16)); // Rh
        addElasticity(Materials.Ruthenium, ofBulkModulusAndShearModulus(310.062, 193.869)); // Ru
        addElasticity(Materials.Samarium, ofBulkModulusAndShearModulus(36.692, 24.026)); // Sm
        // addElasticity(Materials.Scandium, ofBulkModulusAndShearModulus(54.533, 32.26)); // Sc
        // addElasticity(Materials.Silicon, ofBulkModulusAndShearModulus(88.916, 62.445)); // Si
        addElasticity(Materials.Silver, ofBulkModulusAndShearModulus(88.449, 32.087)); // Ag
        // addElasticity(Materials.Sodium, ofBulkModulusAndShearModulus(7.777, 4.588)); // Na
        // addElasticity(Materials.Strontium, ofBulkModulusAndShearModulus(11.529, 7.697)); // Sr
        addElasticity(Materials.Tantalum, ofBulkModulusAndShearModulus(200, 69)); // Ta
        // addElasticity(Materials.Technetium, ofBulkModulusAndShearModulus(296.007, 145.8)); // Tc
        // addElasticity(Materials.Tellurium, ofBulkModulusAndShearModulus(19.355, 14.952)); // Te
        // addElasticity(Materials.Terbium, ofBulkModulusAndShearModulus(38.449, 23.903)); // Tb
        // addElasticity(Materials.Thallium, ofBulkModulusAndShearModulus(26.378, 11.153)); // Tl
        addElasticity(Materials.Thorium, ofBulkModulusAndShearModulus(55.005, 39.908)); // Th
        // addElasticity(Materials.Thulium, ofBulkModulusAndShearModulus(45.516, 31.32)); // Tm
        addElasticity(Materials.Tin, ofBulkModulusAndShearModulus(35.858, 22.399)); // Sn
        addElasticity(Materials.Titanium, ofBulkModulusAndShearModulus(112.881, 62.245)); // Ti
        addElasticity(Materials.Tungsten, ofBulkModulusAndShearModulus(302.264, 148.152)); // W
        addElasticity(Materials.Uranium235, ofBulkModulusAndShearModulus(147.81, 113.597)); // U
        addElasticity(Materials.Uranium238, ofBulkModulusAndShearModulus(147.81, 113.597)); // U
        addElasticity(Materials.Vanadium, ofBulkModulusAndShearModulus(181.232, 40.746)); // V
        addElasticity(Materials.Yttrium, ofBulkModulusAndShearModulus(41.717, 27.122)); // Y
        addElasticity(Materials.Zinc, ofBulkModulusAndShearModulus(70, 43)); // Zn
        // addElasticity(Materials.Zirconium, ofBulkModulusAndShearModulus(93.831, 33.105)); // Zr
    }

    private static void removeProperty(PropertyKey<?> key, Material material) {
        Map<PropertyKey<?>, IMaterialProperty> map = null;
        try {
            Field field = MaterialProperties.class.getDeclaredField("propertyMap");
            field.setAccessible(true);
            // noinspection unchecked
            map = (Map<PropertyKey<?>, IMaterialProperty>) field.get(material.getProperties());
        } catch (NoSuchFieldException | IllegalAccessException e) {
            SusyLog.logger.error("Failed to reflect material property map", e);
        }
        if (map != null) {
            map.remove(key);
        }
    }

    private static void removeAllProperties(Material material) {
        Map<PropertyKey<?>, IMaterialProperty> map = null;
        try {
            Field field = MaterialProperties.class.getDeclaredField("propertyMap");
            field.setAccessible(true);
            // noinspection unchecked
            map = (Map<PropertyKey<?>, IMaterialProperty>) field.get(material.getProperties());
        } catch (NoSuchFieldException | IllegalAccessException e) {
            SusyLog.logger.error("Failed to reflect material property map", e);
        }
        if (map != null) {
            map.remove(PropertyKey.FLUID_PIPE);
            map.remove(PropertyKey.ITEM_PIPE);
            map.remove(PropertyKey.WIRE);
            map.remove(PropertyKey.BLAST);
        }
    }

    private static void removeFlag(MaterialFlag flag, Material material) {
        HashSet<MaterialFlag> set = null;
        try {
            Field field = MaterialFlags.class.getDeclaredField("flags");
            field.setAccessible(true);

            Field field2 = Material.class.getDeclaredField("flags");
            field2.setAccessible(true);
            // noinspection unchecked
            set = (HashSet<MaterialFlag>) field.get(field2.get(material));
        } catch (NoSuchFieldException | IllegalAccessException e) {
            SusyLog.logger.error("Failed to reflect material flag hashset", e);
        }
        if (set != null) {
            set.remove(flag);
        }
    }

    private static void removeAllFlags(Material material) {
        HashSet<MaterialFlag> set = null;
        try {
            Field field = MaterialFlags.class.getDeclaredField("flags");
            field.setAccessible(true);

            Field field2 = Material.class.getDeclaredField("flags");
            field2.setAccessible(true);
            // noinspection unchecked
            set = (HashSet<MaterialFlag>) field.get(field2.get(material));
        } catch (NoSuchFieldException | IllegalAccessException e) {
            SusyLog.logger.error("Failed to reflect material flag hashset", e);
        }
        if (set != null) {
            set.clear();
        }
    }

    private static final Object2IntOpenHashMap<Material> MOLTEN_TEMPERATURES = new Object2IntOpenHashMap<>();

    static {
        MOLTEN_TEMPERATURES.put(Materials.Aluminium, 933);
        MOLTEN_TEMPERATURES.put(Materials.Cobalt, 1768);
        MOLTEN_TEMPERATURES.put(Materials.Copper, 1357);
        MOLTEN_TEMPERATURES.put(Materials.Gold, 1337);
        MOLTEN_TEMPERATURES.put(Materials.Iron, 1420);
        MOLTEN_TEMPERATURES.put(Materials.Lead, 601);
        MOLTEN_TEMPERATURES.put(Materials.Nickel, 1728);
        MOLTEN_TEMPERATURES.put(Materials.Silver, 1235);
        MOLTEN_TEMPERATURES.put(Materials.Tin, 505);
        MOLTEN_TEMPERATURES.put(Materials.Zinc, 693);

        MOLTEN_TEMPERATURES.put(Materials.RedAlloy, 1357);
        MOLTEN_TEMPERATURES.put(Materials.Brass, 1223);
        MOLTEN_TEMPERATURES.put(Materials.Bronze, 1263);
        MOLTEN_TEMPERATURES.put(Materials.Cupronickel, 1423);
        MOLTEN_TEMPERATURES.put(Materials.Magnalium, 890);
        MOLTEN_TEMPERATURES.put(Materials.SolderingAlloy, 456);
        MOLTEN_TEMPERATURES.put(Materials.Invar, 1700);
        MOLTEN_TEMPERATURES.put(Materials.Kanthal, 1773);
        MOLTEN_TEMPERATURES.put(Materials.Nichrome, 1673);
        MOLTEN_TEMPERATURES.put(Materials.Steel, 1790);
        MOLTEN_TEMPERATURES.put(Materials.StainlessSteel, 1723);
    }

    private static final Set<Material> MATERIAL_REMOVAL = Set.of(
    // Materials.TinAlloy,
    // Materials.CobaltBrass,
    // Materials.Potin,
    // Materials.BlackBronze,
    // Materials.SterlingSilver,
    // Materials.RedSteel,
    // Materials.BlueSteel,
    // Materials.RoseGold,
    // Materials.BismuthBronze,
    // Materials.DamascusSteel
    );

    public static void changeFlags() {
        for (Material material : GregTechAPI.materialManager.getRegisteredMaterials()) {

            if (MATERIAL_REMOVAL.contains(material)) {
                for (Material mat : MATERIAL_REMOVAL) {
                    removeAllProperties(mat);
                }
                removeAllFlags(material);
                material.addFlags(MaterialFlags.GENERATE_PLATE);
                material.addFlags(MaterialFlags.NO_UNIFICATION);
            }

            Materials.BlueSteel.addFlags(MaterialFlags.GENERATE_FRAME);

            IngotProperty ingotProperty = material.getProperty(PropertyKey.INGOT);
            if (ingotProperty != null) {

                FluidProperty fluidProperty = material.getProperty(PropertyKey.FLUID);
                PolymerProperty polymerProperty = material.getProperty(PropertyKey.POLYMER);
                if (fluidProperty != null && polymerProperty == null) {

                    FluidBuilder builder = fluidProperty.getQueuedBuilder(FluidStorageKeys.LIQUID);
                    Integer temp = MOLTEN_TEMPERATURES.get(material);

                    if (builder != null && temp != null) {
                        builder.temperature(temp);
                        material.addFlags(SuSyMaterialFlags.INDUCTION_MELT);

                        if (temp >= 1500) {
                            material.addFlags(SuSyMaterialFlags.ALUMINA_CRUCIBLE);
                        }
                        if (temp <= 1673) {
                            material.addFlags(SuSyMaterialFlags.RESISTANCE_MELT);
                        }
                    }
                }
            }

            if (material.hasProperty(PropertyKey.FLUID_PIPE) &&
                    !material.hasProperty(SuSyPropertyKey.TANKLESS_FLUID_PIPE)) {
                material.getProperties().setProperty(SuSyPropertyKey.TANKLESS_FLUID_PIPE,
                        TanklessFluidPipeProperties.from(material.getProperty(PropertyKey.FLUID_PIPE)));
            }
        }
    }
}
