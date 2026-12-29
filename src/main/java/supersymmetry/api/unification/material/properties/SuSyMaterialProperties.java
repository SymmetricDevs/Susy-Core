package supersymmetry.api.unification.material.properties;

import java.util.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import gregtech.api.unification.material.Material;
import gregtech.api.unification.material.properties.PropertyKey;

/**
 * Utility methods for reading and adding Susy-specific material properties
 */
public class SuSyMaterialProperties {

    private static final Set<PropertyKey<?>> baseTypes = new HashSet<>(Arrays.asList(SuSyPropertyKey.FIBER));

    public static @Nullable EMProperty getEM(@NotNull Material material) {
        return material.getProperty(SuSyPropertyKey.ELECTROMAGNETIC);
    }

    public static EMProperty addEM(@NotNull Material material, double reflectedFraction) {
        EMProperty property = EMProperty.of(reflectedFraction);
        addEM(material, property);
        return property;
    }

    public static void addEM(@NotNull Material material, @NotNull EMProperty property) {
        material.setProperty(SuSyPropertyKey.ELECTROMAGNETIC, property);
    }

    /**
     * Creates and attaches an explosive property to a material.
     *
     * @param material      the material to add the property to
     * @param energyDensity energy density in joules per kilogram
     * @param molarMass     molar mass in grams per mole
     * @param speed         detonation speed in metres per second
     * @param isSensitive   whether the explosive should be treated as sensitive
     * @return the newly created explosive property
     */
    public static ExplosiveProperty addExplosive(@NotNull Material material, double energyDensity,
                                                 double molarMass, double speed, boolean isSensitive) {
        ExplosiveProperty property = ExplosiveProperty.of(energyDensity, molarMass, speed, isSensitive);
        addExplosive(material, property);
        return property;
    }

    /**
     * Adds an existing explosive property to a material.
     *
     * @param material the material to add the property to
     * @param property the explosive property to attach
     */
    public static void addExplosive(@NotNull Material material, @NotNull ExplosiveProperty property) {
        material.setProperty(SuSyPropertyKey.EXPLOSIVE, property);
    }

    /**
     * Gets the explosive property of a material, if present.
     *
     * @param material the material to query
     * @return the material's explosive property, or {@code null} if it has none
     */
    public static @Nullable ExplosiveProperty getExplosive(@NotNull Material material) {
        return material.getProperty(SuSyPropertyKey.EXPLOSIVE);
    }

    /**
     * Checks whether a material has explosive data.
     *
     * @param material the material to query
     * @return {@code true} if the material has an explosive property
     */
    public static boolean hasExplosive(@NotNull Material material) {
        return material.hasProperty(SuSyPropertyKey.EXPLOSIVE);
    }

    /**
     * Adds density data to a material.
     *
     * @param material the material to add the property to
     * @param density  density in grams per cubic centimeter
     * @return the newly created density property
     */
    public static DensityProperty addDensity(@NotNull Material material, double density) {
        DensityProperty property = new DensityProperty(density);
        addDensity(material, property);
        return property;
    }

    /**
     * Adds an existing density property to a material.
     *
     * @param material the material to add the property to
     * @param property the density property to attach
     */
    public static void addDensity(@NotNull Material material, @NotNull DensityProperty property) {
        material.setProperty(SuSyPropertyKey.DENSITY, property);
    }

    /**
     * Gets the density property of a material, if present.
     *
     * @param material the material to query
     * @return the material's density property, or {@code null} if it has none
     */
    public static @Nullable DensityProperty getDensity(@NotNull Material material) {
        return material.getProperty(SuSyPropertyKey.DENSITY);
    }

    /**
     * Checks whether a material has density data.
     *
     * @param material the material to query
     * @return {@code true} if the material has a density property
     */
    public static boolean hasDensity(@NotNull Material material) {
        return material.hasProperty(SuSyPropertyKey.DENSITY);
    }

    /**
     * Adds elasticity data to a material.
     *
     * @param material      the material to add the property to
     * @param youngsModulus Young's modulus in GPa
     * @param poissonsRatio Poisson's ratio, strictly between -1 and 0.5
     * @return the newly created elasticity property
     */
    public static ElasticityProperty addElasticity(@NotNull Material material, double youngsModulus,
                                                   double poissonsRatio) {
        ElasticityProperty property = new ElasticityProperty(youngsModulus, poissonsRatio);
        addElasticity(material, property);
        return property;
    }

    /**
     * Adds an existing elasticity property to a material.
     *
     * @param material the material to add the property to
     * @param property the elasticity property to attach
     */
    public static void addElasticity(@NotNull Material material, @NotNull ElasticityProperty property) {
        material.setProperty(SuSyPropertyKey.ELASTICITY, property);
    }

    /**
     * Gets the elasticity property of a material, if present
     *
     * @param material the material to query
     * @return the material's elasticity property, or {@code null} if it has none
     */
    public static @Nullable ElasticityProperty getElasticity(@NotNull Material material) {
        return material.getProperty(SuSyPropertyKey.ELASTICITY);
    }

    /**
     * Checks whether a material has elasticity data.
     *
     * @param material the material to query
     * @return {@code true} if the material has an elasticity property
     */
    public static boolean hasElasticity(@NotNull Material material) {
        return material.hasProperty(SuSyPropertyKey.ELASTICITY);
    }
}
