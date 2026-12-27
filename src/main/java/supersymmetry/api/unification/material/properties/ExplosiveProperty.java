package supersymmetry.api.unification.material.properties;

import gregtech.api.unification.material.properties.IMaterialProperty;
import gregtech.api.unification.material.properties.MaterialProperties;

/**
 * Material property describing explosive materials.
 * Stores energy density, detonation speed and stability.
 */
public final class ExplosiveProperty implements IMaterialProperty {

    /**
     * Energy density, in J/Kg
     */
    private final double energyDensity;

    /**
     * Molar mass, in g/mol
     */
    private final double molarMass;

    /**
     * Detonation speed, in m/s.
     */
    private final double speed;

    /**
     * Wether the explosive should be treated as sensitive or not.
     */
    private final boolean isSensitive;

    private final boolean canMakePropellant;

    /**
     * Creates an explosive property from energy density, detonation speed and sensitivity.
     *
     * @param energyDensity Energy density in J/Kg; must be positive.
     * @param molarMass     Molar mass in g/mol; must be positive.
     * @param speed         Detonation speed in m/s; must be positive.
     * @param isSensitive   Wether the explosive should be handled with care.
     */
    public ExplosiveProperty(double energyDensity, double molarMass, double speed, boolean isSensitive) {
        if (!Double.isFinite(energyDensity) || energyDensity <= 0.0D) {
            throw new IllegalArgumentException("Explosive energy density must be finite and positive, got " +
                    energyDensity);
        }
        if (!Double.isFinite(molarMass) || molarMass <= 0.0D) {
            throw new IllegalArgumentException("Explosive molar mass must be finite and positive, got " +
                    molarMass);
        }
        if (!Double.isFinite(speed) || speed <= 0.0D) {
            throw new IllegalArgumentException("Explosive detonation speed must be finite and positive, got " +
                    speed);
        }
        this.energyDensity = energyDensity;
        this.molarMass = molarMass;
        this.speed = speed;
        this.isSensitive = isSensitive;
        this.canMakePropellant = !isSensitive;
    }

    /**
     * Creates an explosive property from energy density, detonation speed and sensitivity.
     *
     * @param energyDensity     Energy density in J/Kg; must be positive.
     * @param molarMass         Molar mass in g/mol; must be positive.
     * @param speed             Detonation speed in m/s; must be positive.
     * @param isSensitive       Wether the explosive should be handled with care.
     * @param canMakePropellant Wether the explosive can be used as projectile propellant.
     */
    public ExplosiveProperty(double energyDensity, double molarMass, double speed, boolean isSensitive,
                             boolean canMakePropellant) {
        if (!Double.isFinite(energyDensity) || energyDensity <= 0.0D) {
            throw new IllegalArgumentException("Explosive energy density must be finite and positive, got " +
                    energyDensity);
        }
        if (!Double.isFinite(molarMass) || molarMass <= 0.0D) {
            throw new IllegalArgumentException("Explosive molar mass must be finite and positive, got " +
                    molarMass);
        }
        if (!Double.isFinite(speed) || speed <= 0.0D) {
            throw new IllegalArgumentException("Explosive detonation speed must be finite and positive, got " +
                    speed);
        }
        this.energyDensity = energyDensity;
        this.molarMass = molarMass;
        this.speed = speed;
        this.isSensitive = isSensitive;
        this.canMakePropellant = canMakePropellant;
    }

    /**
     * Verifies the property is applicable.
     *
     * @param properties the material properties owning this property
     */
    @Override
    public void verifyProperty(MaterialProperties properties) {
        if (!properties.hasProperty(SuSyPropertyKey.DENSITY)) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must already have a density property to have an explosive property!");
        }
        if (!Double.isFinite(energyDensity) || energyDensity <= 0) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a finite, positive energy density for its explosive property!");
        }
        if (!Double.isFinite(molarMass) || molarMass <= 0) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a finite, positive molar mass for its explosive property!");
        }
        if (!Double.isFinite(speed) || speed <= 0) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a finite, positive speed for its explosive property!");
        }
    }

    public static ExplosiveProperty of(double energyDensity, double molarMass, double speed, boolean isSensitive) {
        return new ExplosiveProperty(energyDensity, molarMass, speed, isSensitive);
    }

    public static ExplosiveProperty of(double energyDensity, double molarMass, double speed, boolean isSensitive,
                                       boolean canMakePropellant) {
        return new ExplosiveProperty(energyDensity, molarMass, speed, isSensitive, canMakePropellant);
    }

    public double getEnergyDensity() {
        return energyDensity;
    }

    public double getMolarMass() {
        return molarMass;
    }

    public double getSpeed() {
        return speed;
    }

    public boolean isSensitive() {
        return isSensitive;
    }

    public boolean canMakePropellant() {
        return canMakePropellant;
    }
}
