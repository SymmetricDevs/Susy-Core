package supersymmetry.api.unification.material.properties;

import java.util.Objects;

import gregtech.api.unification.material.properties.IMaterialProperty;
import gregtech.api.unification.material.properties.MaterialProperties;
import gregtech.api.unification.material.properties.PropertyKey;

/**
 * Material property describing the isotropic linear-elastic behavior of a material.
 * Stores Young, bulk and shear moduli (all in gigapascals), Poisson's ratio and
 * the empirical ductility index derived from Poisson's ratio (both dimensionless). Any two of
 * Young's, bulk and shear moduli determine the entire property. A modulus combined with Poisson's
 * ratio also determines the remaining values.
 */
public final class ElasticityProperty implements IMaterialProperty {

    private static final double RELATIVE_TOLERANCE = 1e-4;

    /**
     * Young's modulus (tensile/compressive stiffness) of the material, in GPa.
     */
    private final double youngsModulus;

    /**
     * Bulk modulus (resistance to uniform volumetric compression) of the material, in GPa.
     */
    private final double bulkModulus;

    /**
     * Shear modulus (resistance to shear deformation) of the material, in GPa.
     */
    private final double shearModulus;

    /**
     * Poisson's ratio (transverse-to-axial strain ratio) of the material, dimensionless.
     */
    private final double poissonsRatio;

    /**
     * Empirical ductility index derived from Poisson's ratio, ranging from 0 to 1.
     */
    private final double ductility;

    /**
     * Creates an elasticity property from Young's modulus and Poisson's ratio and derives the
     * remaining quantities.
     *
     * @param youngsModulus  Young's modulus in GPa; must be positive
     * @param poissonsRatio  Poisson's ratio; must be strictly between -1 and 0.5
     */
    public ElasticityProperty(double youngsModulus, double poissonsRatio) {
        this(builder().youngsModulus(youngsModulus).poissonsRatio(poissonsRatio));
    }

    /**
     * Creates an elasticity property from a resolved builder.
     *
     * @param builder builder containing the supplied elastic quantities
     */
    private ElasticityProperty(Builder builder) {
        ResolvedValues values = builder.resolve();
        this.youngsModulus = values.youngsModulus;
        this.bulkModulus = values.bulkModulus;
        this.shearModulus = values.shearModulus;
        this.poissonsRatio = values.poissonsRatio;
        this.ductility = calculateDuctility(values.poissonsRatio);
    }

    /**
     * Creates an elasticity property from Young's modulus and Poisson's ratio.
     *
     * @param youngsModulus  Young's modulus in GPa; must be positive
     * @param poissonsRatio  Poisson's ratio; must be strictly between -1 and 0.5
     * @return a new elasticity property with all elastic quantities derived
     */
    public static ElasticityProperty of(double youngsModulus, double poissonsRatio) {
        return new ElasticityProperty(youngsModulus, poissonsRatio);
    }

    /**
     * Creates an elasticity property from Young's modulus and Poisson's ratio.
     *
     * @param youngsModulus  Young's modulus in GPa; must be positive
     * @param poissonsRatio  Poisson's ratio; must be strictly between -1 and 0.5
     * @return a new elasticity property with all elastic quantities derived
     */
    public static ElasticityProperty ofYoungsModulusAndPoissonsRatio(double youngsModulus, double poissonsRatio) {
        return new ElasticityProperty(youngsModulus, poissonsRatio);
    }

    /**
     * Creates an elasticity property from bulk and shear moduli.
     *
     * @param bulkModulus   bulk modulus in GPa; must be positive
     * @param shearModulus  shear modulus in GPa; must be positive
     * @return a new elasticity property with all elastic quantities derived
     */
    public static ElasticityProperty ofBulkModulusAndShearModulus(double bulkModulus, double shearModulus) {
        return builder().bulkModulus(bulkModulus).shearModulus(shearModulus).build();
    }

    /**
     * Creates an elasticity property from Young's and bulk moduli.
     *
     * @param youngsModulus  Young's modulus in GPa; must be positive
     * @param bulkModulus    bulk modulus in GPa; must be positive
     * @return a new elasticity property with all elastic quantities derived
     */
    public static ElasticityProperty ofYoungsModulusAndBulkModulus(double youngsModulus, double bulkModulus) {
        return builder().youngsModulus(youngsModulus).bulkModulus(bulkModulus).build();
    }

    /**
     * Creates an elasticity property from Young's and shear moduli.
     *
     * @param youngsModulus  Young's modulus in GPa; must be positive
     * @param shearModulus   shear modulus in GPa; must be positive
     * @return a new elasticity property with all elastic quantities derived
     */
    public static ElasticityProperty ofYoungsModulusAndShearModulus(double youngsModulus, double shearModulus) {
        return builder().youngsModulus(youngsModulus).shearModulus(shearModulus).build();
    }

    /**
     * Creates an elasticity property from bulk modulus and Poisson's ratio.
     *
     * @param bulkModulus    bulk modulus in GPa; must be positive
     * @param poissonsRatio  Poisson's ratio; must be strictly between -1 and 0.5
     * @return a new elasticity property with all elastic quantities derived
     */
    public static ElasticityProperty ofBulkModulusAndPoissonsRatio(double bulkModulus, double poissonsRatio) {
        return builder().bulkModulus(bulkModulus).poissonsRatio(poissonsRatio).build();
    }

    /**
     * Creates an elasticity property from shear modulus and Poisson's ratio.
     *
     * @param shearModulus   shear modulus in GPa; must be positive
     * @param poissonsRatio  Poisson's ratio; must be strictly between -1 and 0.5
     * @return a new elasticity property with all elastic quantities derived
     */
    public static ElasticityProperty ofShearModulusAndPoissonsRatio(double shearModulus, double poissonsRatio) {
        return builder().shearModulus(shearModulus).poissonsRatio(poissonsRatio).build();
    }

    /**
     * Creates a builder for setting any subset of the independent elastic quantities.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Verifies that the stored elasticity values are physically valid
     *
     * @param properties the material properties owning this property
     */
    @Override
    public void verifyProperty(MaterialProperties properties) {
        if (!properties.hasProperty(PropertyKey.INGOT)) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must already have an ingot property to have an elasticity property!");
        }
        if (!Double.isFinite(youngsModulus) || youngsModulus <= 0) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a finite, positive Young's modulus for its elasticity property!");
        }
        if (!Double.isFinite(bulkModulus) || bulkModulus <= 0) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a finite, positive bulk modulus for its elasticity property!");
        }
        if (!Double.isFinite(shearModulus) || shearModulus <= 0) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a finite, positive shear modulus for its elasticity property!");
        }
        if (!Double.isFinite(poissonsRatio) || poissonsRatio <= -1.0 || poissonsRatio >= 0.5) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a Poisson's ratio strictly between -1 and 0.5 for its elasticity property!");
        }
    }

    /**
     * @return Young's modulus in GPa
     */
    public double getYoungsModulus() {
        return youngsModulus;
    }

    /**
     * @return bulk modulus in GPa
     */
    public double getBulkModulus() {
        return bulkModulus;
    }

    /**
     * @return shear modulus in GPa
     */
    public double getShearModulus() {
        return shearModulus;
    }

    /**
     * @return Poisson's ratio (dimensionless)
     */
    public double getPoissonsRatio() {
        return poissonsRatio;
    }

    /**
     * Returns the empirical ductility index derived from Poisson's ratio.
     *
     * @return ductility index from 0 (brittle) to 1 (ductile)
     */
    public double getDuctility() {
        return ductility;
    }

    /**
     * Derives the first Lame parameter from the bulk and shear moduli.
     *
     * @return first Lame parameter in GPa
     */
    public double getLameLambda() {
        return bulkModulus - (2.0 * shearModulus) / 3.0;
    }

    /**
     * Computes the empirical ductility index from Poisson's ratio
     *
     * @param poissonsRatio Poisson's ratio, strictly between -1 and 0.5
     * @return ductility index
     */
    private static double calculateDuctility(double poissonsRatio) {
        double k = (1.0 - 2.0 * poissonsRatio) / (1.0 + poissonsRatio);
        double x = (1.0 - k) * (1.0 - k);
        return 3.0 * x * x - 2.0 * x * x * x;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ElasticityProperty that)) return false;
        return Double.compare(that.youngsModulus, youngsModulus) == 0 &&
                Double.compare(that.bulkModulus, bulkModulus) == 0 &&
                Double.compare(that.shearModulus, shearModulus) == 0 &&
                Double.compare(that.poissonsRatio, poissonsRatio) == 0 &&
                Double.compare(that.ductility, ductility) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(youngsModulus, bulkModulus, shearModulus, poissonsRatio, ductility);
    }

    @Override
    public String toString() {
        return "ElasticityProperty{" +
                "youngsModulus=" + youngsModulus +
                " GPa, bulkModulus=" + bulkModulus +
                " GPa, shearModulus=" + shearModulus +
                " GPa, poissonsRatio=" + poissonsRatio +
                ", ductility=" + ductility +
                '}';
    }

    /**
     * Builder for {@link ElasticityProperty} that accepts any combination of Young's modulus,
     * bulk modulus, shear modulus and Poisson's ratio.
     * At least two independent quantities are required. The remaining values are calculated
     * automatically, and any additionally supplied values are checked for consistency.
     */
    public static final class Builder {

        private Double youngsModulus;
        private Double bulkModulus;
        private Double shearModulus;
        private Double poissonsRatio;

        private Builder() {}

        /**
         * Sets Young's modulus.
         *
         * @param youngsModulus Young's modulus in GPa
         * @return this builder
         */
        public Builder youngsModulus(double youngsModulus) {
            this.youngsModulus = youngsModulus;
            return this;
        }

        /**
         * Sets the bulk modulus.
         *
         * @param bulkModulus bulk modulus in GPa
         * @return this builder
         */
        public Builder bulkModulus(double bulkModulus) {
            this.bulkModulus = bulkModulus;
            return this;
        }

        /**
         * Sets the shear modulus.
         *
         * @param shearModulus shear modulus in GPa
         * @return this builder
         */
        public Builder shearModulus(double shearModulus) {
            this.shearModulus = shearModulus;
            return this;
        }

        /**
         * Sets Poisson's ratio.
         *
         * @param poissonsRatio Poisson's ratio
         * @return this builder
         */
        public Builder poissonsRatio(double poissonsRatio) {
            this.poissonsRatio = poissonsRatio;
            return this;
        }

        /**
         * Builds the elasticity property, deriving all missing elastic quantities.
         *
         * @return the resolved elasticity property
         * @throws IllegalArgumentException if too few or mutually inconsistent values were supplied
         */
        public ElasticityProperty build() {
            return new ElasticityProperty(this);
        }

        /**
         * Resolves the supplied values into a complete set of elastic quantities.
         *
         * @return the resolved elastic quantities
         */
        private ResolvedValues resolve() {
            validateSuppliedValues();

            boolean hasYoungs = youngsModulus != null;
            boolean hasBulk = bulkModulus != null;
            boolean hasShear = shearModulus != null;
            boolean hasPoisson = poissonsRatio != null;
            int suppliedCount = (hasYoungs ? 1 : 0) + (hasBulk ? 1 : 0) +
                    (hasShear ? 1 : 0) + (hasPoisson ? 1 : 0);

            if (suppliedCount < 2) {
                throw new IllegalArgumentException("At least two independent elastic quantities " +
                        "(Young's, bulk or shear modulus, or Poisson's ratio) are required.");
            }

            double resolvedYoungs;
            double resolvedBulk;
            double resolvedShear;
            double resolvedPoisson;

            if (hasBulk && hasShear) {
                resolvedBulk = bulkModulus;
                resolvedShear = shearModulus;
                resolvedYoungs = youngsModulusFromBulkAndShear(resolvedBulk, resolvedShear);
                resolvedPoisson = poissonsRatioFromBulkAndShear(resolvedBulk, resolvedShear);
            } else if (hasYoungs && hasShear) {
                resolvedYoungs = youngsModulus;
                resolvedShear = shearModulus;
                resolvedBulk = bulkModulusFromYoungsAndShear(resolvedYoungs, resolvedShear);
                resolvedPoisson = poissonsRatioFromYoungsAndShear(resolvedYoungs, resolvedShear);
            } else if (hasYoungs && hasBulk) {
                resolvedYoungs = youngsModulus;
                resolvedBulk = bulkModulus;
                resolvedShear = shearModulusFromYoungsAndBulk(resolvedYoungs, resolvedBulk);
                resolvedPoisson = poissonsRatioFromYoungsAndBulk(resolvedYoungs, resolvedBulk);
            } else if (hasYoungs) {
                resolvedYoungs = youngsModulus;
                resolvedPoisson = poissonsRatio;
                resolvedBulk = bulkModulusFromYoungsAndPoisson(resolvedYoungs, resolvedPoisson);
                resolvedShear = shearModulusFromYoungsAndPoisson(resolvedYoungs, resolvedPoisson);
            } else if (hasBulk) {
                resolvedBulk = bulkModulus;
                resolvedPoisson = poissonsRatio;
                resolvedYoungs = youngsModulusFromBulkAndPoisson(resolvedBulk, resolvedPoisson);
                resolvedShear = shearModulusFromBulkAndPoisson(resolvedBulk, resolvedPoisson);
            } else {
                resolvedShear = shearModulus;
                resolvedPoisson = poissonsRatio;
                resolvedYoungs = youngsModulusFromShearAndPoisson(resolvedShear, resolvedPoisson);
                resolvedBulk = bulkModulusFromShearAndPoisson(resolvedShear, resolvedPoisson);
            }

            validateResolvedValues(resolvedYoungs, resolvedBulk, resolvedShear, resolvedPoisson);

            requireConsistent("Young's modulus", youngsModulus, resolvedYoungs);
            requireConsistent("bulk modulus", bulkModulus, resolvedBulk);
            requireConsistent("shear modulus", shearModulus, resolvedShear);
            requireConsistent("Poisson's ratio", poissonsRatio, resolvedPoisson);

            return new ResolvedValues(
                    resolvedYoungs,
                    resolvedBulk,
                    resolvedShear,
                    resolvedPoisson);
        }

        /**
         * Validates any explicitly supplied values before deriving the remaining quantities.
         */
        private void validateSuppliedValues() {
            if (youngsModulus != null) {
                requirePositiveFinite("Young's modulus", youngsModulus);
            }
            if (bulkModulus != null) {
                requirePositiveFinite("bulk modulus", bulkModulus);
            }
            if (shearModulus != null) {
                requirePositiveFinite("shear modulus", shearModulus);
            }
            if (poissonsRatio != null && (!Double.isFinite(poissonsRatio) ||
                    poissonsRatio <= -1.0 || poissonsRatio >= 0.5)) {
                throw new IllegalArgumentException(
                        "Poisson's ratio must be finite and strictly between -1 and 0.5.");
            }
        }

        /**
         * Validates the complete resolved set of elastic values.
         */
        private static void validateResolvedValues(double youngsModulus, double bulkModulus,
                                                   double shearModulus, double poissonsRatio) {
            requirePositiveFinite("Young's modulus", youngsModulus);
            requirePositiveFinite("bulk modulus", bulkModulus);
            requirePositiveFinite("shear modulus", shearModulus);
            if (!Double.isFinite(poissonsRatio) || poissonsRatio <= -1.0 || poissonsRatio >= 0.5) {
                throw new IllegalArgumentException(
                        "Poisson's ratio must be finite and strictly between -1 and 0.5.");
            }
        }

        /**
         * Ensures an explicitly supplied value agrees with the derived value.
         */
        private static void requireConsistent(String quantity, Double supplied, double derived) {
            if (supplied == null) {
                return;
            }

            double scale = Math.max(1.0, Math.max(Math.abs(supplied), Math.abs(derived)));
            if (Math.abs(supplied - derived) > RELATIVE_TOLERANCE * scale) {
                throw new IllegalArgumentException("Inconsistent " + quantity + ": supplied " +
                        supplied + " but the other elastic quantities imply " + derived + ".");
            }
        }

        /**
         * Validates that a supplied value is finite and positive.
         */
        private static void requirePositiveFinite(String quantity, double value) {
            if (!Double.isFinite(value) || value <= 0) {
                throw new IllegalArgumentException(quantity + " must be finite and positive.");
            }
        }

        /**
         * Computes Young's modulus from bulk and shear moduli.
         */
        private static double youngsModulusFromBulkAndShear(double bulkModulus, double shearModulus) {
            return 9.0 * bulkModulus * shearModulus / (3.0 * bulkModulus + shearModulus);
        }

        /**
         * Computes Poisson's ratio from bulk and shear moduli.
         */
        private static double poissonsRatioFromBulkAndShear(double bulkModulus, double shearModulus) {
            return (3.0 * bulkModulus - 2.0 * shearModulus) /
                    (2.0 * (3.0 * bulkModulus + shearModulus));
        }

        /**
         * Computes the bulk modulus from Young's and shear moduli.
         */
        private static double bulkModulusFromYoungsAndShear(double youngsModulus, double shearModulus) {
            double denominator = 3.0 * (3.0 * shearModulus - youngsModulus);
            if (denominator <= 0) {
                throw new IllegalArgumentException(
                        "Young's modulus must be less than three times the shear modulus.");
            }
            return youngsModulus * shearModulus / denominator;
        }

        /**
         * Computes Poisson's ratio from Young's and shear moduli.
         */
        private static double poissonsRatioFromYoungsAndShear(double youngsModulus, double shearModulus) {
            return youngsModulus / (2.0 * shearModulus) - 1.0;
        }

        /**
         * Computes the shear modulus from Young's and bulk moduli.
         */
        private static double shearModulusFromYoungsAndBulk(double youngsModulus, double bulkModulus) {
            double denominator = 9.0 * bulkModulus - youngsModulus;
            if (denominator <= 0) {
                throw new IllegalArgumentException(
                        "Young's modulus must be less than nine times the bulk modulus.");
            }
            return 3.0 * youngsModulus * bulkModulus / denominator;
        }

        /**
         * Computes Poisson's ratio from Young's and bulk moduli.
         */
        private static double poissonsRatioFromYoungsAndBulk(double youngsModulus, double bulkModulus) {
            return (3.0 * bulkModulus - youngsModulus) / (6.0 * bulkModulus);
        }

        /**
         * Computes the bulk modulus from Young's modulus and Poisson's ratio.
         */
        private static double bulkModulusFromYoungsAndPoisson(double youngsModulus, double poissonsRatio) {
            return youngsModulus / (3.0 * (1.0 - 2.0 * poissonsRatio));
        }

        /**
         * Computes the shear modulus from Young's modulus and Poisson's ratio.
         */
        private static double shearModulusFromYoungsAndPoisson(double youngsModulus, double poissonsRatio) {
            return youngsModulus / (2.0 * (1.0 + poissonsRatio));
        }

        /**
         * Computes Young's modulus from bulk modulus and Poisson's ratio.
         */
        private static double youngsModulusFromBulkAndPoisson(double bulkModulus, double poissonsRatio) {
            return 3.0 * bulkModulus * (1.0 - 2.0 * poissonsRatio);
        }

        /**
         * Computes the shear modulus from bulk modulus and Poisson's ratio.
         */
        private static double shearModulusFromBulkAndPoisson(double bulkModulus, double poissonsRatio) {
            return 3.0 * bulkModulus * (1.0 - 2.0 * poissonsRatio) /
                    (2.0 * (1.0 + poissonsRatio));
        }

        /**
         * Computes Young's modulus from shear modulus and Poisson's ratio.
         */
        private static double youngsModulusFromShearAndPoisson(double shearModulus, double poissonsRatio) {
            return 2.0 * shearModulus * (1.0 + poissonsRatio);
        }

        /**
         * Computes the bulk modulus from shear modulus and Poisson's ratio.
         */
        private static double bulkModulusFromShearAndPoisson(double shearModulus, double poissonsRatio) {
            return 2.0 * shearModulus * (1.0 + poissonsRatio) /
                    (3.0 * (1.0 - 2.0 * poissonsRatio));
        }
    }

    /**
         * Container for a fully resolved set of elastic quantities.
         */
        private record ResolvedValues(double youngsModulus, double bulkModulus, double shearModulus, double poissonsRatio) {

        /**
         * Creates a resolved value container.
         *
         * @param youngsModulus Young's modulus in GPa
         * @param bulkModulus   bulk modulus in GPa
         * @param shearModulus  shear modulus in GPa
         * @param poissonsRatio Poisson's ratio
         */
        private ResolvedValues {}

        }
}
