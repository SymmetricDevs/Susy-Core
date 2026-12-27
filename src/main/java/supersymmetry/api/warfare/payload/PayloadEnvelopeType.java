package supersymmetry.api.warfare.payload;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * Base class for registered payload envelope types, such as artillery shells, bombs or missile
 * warheads.
 * <p>
 * Each concrete type defines its reference size class and its own geometry and scaling rules
 * through {@link #cavityVolumeForSizeClass(double)}, {@link #casingPlateCountForSizeClass(double)}
 * and {@link #fractionalComponentItemMultiplierForSizeClass(double)}. The reference values and the
 * casing wall volume fraction are shared by all size classes of the type; casing wall volume is
 * only used to compute casing mass and is never added to the payload envelope volume.
 * Types are immutable value objects identified by a stable registry name and registered in
 * {@link PayloadEnvelopeRegistry}.
 */
public abstract class PayloadEnvelopeType {

    private final ResourceLocation id;
    private final double referenceSizeClassValue;
    private final double referenceCavityVolumeCubicMetres;
    private final int baseCasingPlateCount;
    private final double casingWallVolumeFraction;
    private final String name;

    /**
     * Creates an envelope type definition.
     *
     * @param id                               stable envelope type identifier
     * @param referenceSizeClassValue          size-class value of the smallest reference class
     * @param referenceCavityVolumeCubicMetres cavity volume of the reference class in cubic
     *                                         metres
     * @param baseCasingPlateCount             casing plate cost of the reference class
     * @param casingWallVolumeFraction         casing wall volume as a fraction of cavity
     *                                         volume
     * @throws NullPointerException     if {@code id} is {@code null}
     * @throws IllegalArgumentException if a reference value is invalid
     */
    protected PayloadEnvelopeType(ResourceLocation id, double referenceSizeClassValue,
                                  double referenceCavityVolumeCubicMetres, int baseCasingPlateCount,
                                  double casingWallVolumeFraction, String name) {
        this.id = Objects.requireNonNull(id, "Payload envelope type id must not be null");
        if (!Double.isFinite(referenceSizeClassValue) || referenceSizeClassValue <= 0.0D) {
            throw new IllegalArgumentException("Reference size class value must be finite and positive, got " +
                    referenceSizeClassValue);
        }
        if (!Double.isFinite(referenceCavityVolumeCubicMetres) || referenceCavityVolumeCubicMetres <= 0.0D) {
            throw new IllegalArgumentException("Reference cavity volume must be finite and positive, got " +
                    referenceCavityVolumeCubicMetres);
        }
        if (baseCasingPlateCount < 1) {
            throw new IllegalArgumentException("Base casing plate count must be at least 1, got " +
                    baseCasingPlateCount);
        }
        if (!Double.isFinite(casingWallVolumeFraction) || casingWallVolumeFraction <= 0.0D ||
                casingWallVolumeFraction > 1.0D) {
            throw new IllegalArgumentException("Casing wall volume fraction must be finite and in (0, 1], got " +
                    casingWallVolumeFraction);
        }
        this.referenceSizeClassValue = referenceSizeClassValue;
        this.referenceCavityVolumeCubicMetres = referenceCavityVolumeCubicMetres;
        this.baseCasingPlateCount = baseCasingPlateCount;
        this.casingWallVolumeFraction = casingWallVolumeFraction;
        this.name = name;
    }

    /**
     * @return the stable identifier of this envelope type
     */
    public final ResourceLocation getId() {
        return id;
    }

    /**
     * @return the size-class value of the reference (smallest) class, in the type's own size unit
     */
    public final double getReferenceSizeClassValue() {
        return referenceSizeClassValue;
    }

    /**
     * @return the cavity volume of the reference class in cubic metres
     */
    public final double getReferenceCavityVolumeCubicMetres() {
        return referenceCavityVolumeCubicMetres;
    }

    /**
     * @return the casing plate cost of the reference class
     */
    public final int getBaseCasingPlateCount() {
        return baseCasingPlateCount;
    }

    /**
     * @return the casing wall volume as a fraction of the cavity volume
     */
    public final double getCasingWallVolumeFraction() {
        return casingWallVolumeFraction;
    }

    /**
     * Computes the cavity volume for a size-class value according to this type's scaling rules.
     *
     * @param sizeClassValue size-class value in the type's own size unit
     * @return the derived cavity volume in cubic metres
     * @throws IllegalArgumentException if the size-class value is invalid or the result is out of
     *                                  range
     */
    public abstract double cavityVolumeForSizeClass(double sizeClassValue);

    /**
     * Computes the casing plate cost for a size-class value according to this type's scaling rules.
     *
     * @param sizeClassValue size-class value in the type's own size unit
     * @return the rounded casing plate count, at least 1
     * @throws IllegalArgumentException if the size-class value is invalid or the result is out of
     *                                  range
     */
    public abstract int casingPlateCountForSizeClass(double sizeClassValue);

    /**
     * Computes how many items a fractional-volume component consumes for a size-class value
     * according to this type's scaling rules.
     *
     * @param sizeClassValue size-class value in the type's own size unit
     * @return the rounded-up item multiplier, at least 1
     * @throws IllegalArgumentException if the size-class value is invalid or the result is out of
     *                                  range
     */
    public abstract int fractionalComponentItemMultiplierForSizeClass(double sizeClassValue);

    /**
     * Computes the casing wall volume from the cavity volume. The wall volume is used only to
     * compute casing mass and is never added to the payload envelope volume.
     *
     * @param cavityVolumeCubicMetres cavity volume in cubic metres; must be finite and positive
     * @return the casing wall volume in cubic metres
     * @throws IllegalArgumentException if the cavity volume is invalid or the result is out of
     *                                  range
     */
    public double casingWallVolumeForCavity(double cavityVolumeCubicMetres) {
        if (!Double.isFinite(cavityVolumeCubicMetres) || cavityVolumeCubicMetres <= 0.0D) {
            throw new IllegalArgumentException("Cavity volume must be finite and positive, got " +
                    cavityVolumeCubicMetres);
        }
        double wallVolume = cavityVolumeCubicMetres * casingWallVolumeFraction;
        if (!Double.isFinite(wallVolume) || wallVolume <= 0.0D) {
            throw new IllegalArgumentException("Derived casing wall volume is out of range for envelope type '" +
                    id + "'");
        }
        return wallVolume;
    }

    /**
     * Validates a size-class value and returns its ratio to the reference class value.
     *
     * @param sizeClassValue size-class value in the type's own size unit
     * @return the positive ratio of this value to the reference value
     * @throws IllegalArgumentException if the size-class value is not finite or is not positive
     */
    protected final double sizeRatioToReference(double sizeClassValue) {
        if (!Double.isFinite(sizeClassValue) || sizeClassValue <= 0.0D) {
            throw new IllegalArgumentException("Size class value must be finite and positive, got " +
                    sizeClassValue);
        }
        return sizeClassValue / referenceSizeClassValue;
    }

    /**
     * Rounds a derived count to the nearest integer with a minimum of 1.
     *
     * @param value derived count before rounding
     * @return the rounded count, at least 1
     */
    protected static int roundCount(double value) {
        return Math.max(1, (int) Math.round(value));
    }

    /**
     * Rounds a derived count up to the nearest integer with a minimum of 1.
     *
     * @param value derived count before rounding
     * @return the rounded count, at least 1
     */
    protected static int ceilCount(double value) {
        return Math.max(1, (int) Math.ceil(value));
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PayloadEnvelopeType that = (PayloadEnvelopeType) o;
        return Double.compare(that.referenceSizeClassValue, referenceSizeClassValue) == 0 &&
                Double.compare(that.referenceCavityVolumeCubicMetres, referenceCavityVolumeCubicMetres) == 0 &&
                baseCasingPlateCount == that.baseCasingPlateCount &&
                Double.compare(that.casingWallVolumeFraction, casingWallVolumeFraction) == 0 &&
                id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getClass(), id, referenceSizeClassValue, referenceCavityVolumeCubicMetres,
                baseCasingPlateCount, casingWallVolumeFraction);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id +
                ", referenceSizeClassValue=" + referenceSizeClassValue +
                ", referenceCavityVolume=" + referenceCavityVolumeCubicMetres + " m^3" +
                ", baseCasingPlates=" + baseCasingPlateCount +
                ", casingWallVolumeFraction=" + casingWallVolumeFraction + "}";
    }
}
