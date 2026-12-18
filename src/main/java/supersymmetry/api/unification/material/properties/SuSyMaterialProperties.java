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

    /**
     * Adds elasticity data to a material.
     *
     * @param material       the material to add the property to
     * @param youngsModulus  Young's modulus in GPa
     * @param poissonsRatio  Poisson's ratio, strictly between -1 and 0.5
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
