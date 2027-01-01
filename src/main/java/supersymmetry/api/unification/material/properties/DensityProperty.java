package supersymmetry.api.unification.material.properties;

import gregtech.api.unification.material.properties.IMaterialProperty;
import gregtech.api.unification.material.properties.MaterialProperties;
import gregtech.api.unification.material.properties.PropertyKey;

/**
 * Material property describing the mass density of a material.
 * Stores the density in grams per cubic centimeter and can be attached to any material.
 */
public final class DensityProperty implements IMaterialProperty {

    /**
     * Mass density of the material, in grams per cubic centimeter.
     */
    private final double density;

    /**
     * Creates a density property.
     *
     * @param density density in grams per cubic centimeter; must be finite and positive
     * @throws IllegalArgumentException if the density is not finite and positive
     */
    public DensityProperty(double density) {
        if (!Double.isFinite(density) || density <= 0) {
            throw new IllegalArgumentException("Density must be finite and positive.");
        }
        this.density = density;
    }

    /**
     * Creates a density property.
     *
     * @param density density in grams per cubic centimeter; must be finite and positive
     * @return a new density property
     */
    public static DensityProperty of(double density) {
        return new DensityProperty(density);
    }

    /**
     * Verifies that the stored density is finite and positive. The receiving material must have either the
     * INGOT, DUST or FLUID properties.
     *
     * @param properties the material properties owning this property
     */
    @Override
    public void verifyProperty(MaterialProperties properties) {
        if (!properties.hasProperty(PropertyKey.INGOT) && !properties.hasProperty(PropertyKey.DUST) &&
                !properties.hasProperty(PropertyKey.FLUID)) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must already have an ingot, dust or fluid property to have a density property!");
        }
        if (!Double.isFinite(density) || density <= 0) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a finite, positive density for its density property!");
        }
    }

    /**
     * Returns the mass density of the material
     *
     * @return density in grams per cubic centimeter
     */
    public double getDensity() {
        return density;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DensityProperty that)) return false;
        return Double.compare(that.density, density) == 0;
    }

    @Override
    public int hashCode() {
        return Double.hashCode(density);
    }

    @Override
    public String toString() {
        return "DensityProperty{" +
                "density=" + density +
                " g/cm^3" +
                '}';
    }
}
