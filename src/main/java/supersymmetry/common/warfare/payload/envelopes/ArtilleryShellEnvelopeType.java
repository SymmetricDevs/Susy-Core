package supersymmetry.common.warfare.payload.envelopes;

import net.minecraft.util.ResourceLocation;

import supersymmetry.api.warfare.payload.PayloadEnvelopeType;

/**
 * Envelope type for artillery shells.
 * <p>
 * Size classes are identified by caliber in millimetres. Relative to the reference caliber, cavity
 * volume and fractional component item quantity scale with the cube of the caliber ratio, while
 * casing plate cost scales with the square of the caliber ratio. Casing plate counts are rounded
 * to the nearest integer; fractional component item quantities are rounded up. Both have a
 * minimum of 1.
 * The reference values are fixed for this built-in artillery type (50 mm reference caliber,
 * 0.00025 m^3 reference cavity, 1 base casing plate and 2% casing wall fraction). Different
 * artillery families can use another subtype with their own reference values.
 */
public final class ArtilleryShellEnvelopeType extends PayloadEnvelopeType {

    /** Reference caliber of the built-in artillery shell type in millimetres. */
    public static final double REFERENCE_CALIBER_MILLIMETRES = 50.0D;
    /** Reference cavity volume of the built-in artillery shell type in cubic metres. */
    public static final double REFERENCE_CAVITY_VOLUME_CUBIC_METRES = 0.00025D;
    /** Base casing plate cost of the built-in artillery shell type. */
    public static final int BASE_CASING_PLATE_COUNT = 1;
    /** Casing wall volume as a fraction of cavity volume for the built-in artillery shell type. */
    public static final double CASING_WALL_VOLUME_FRACTION = 0.02D;
    public static final String name = "Artillery Shell";

    /**
     * Creates an artillery shell envelope type using the built-in reference values.
     *
     * @param id stable envelope type identifier
     * @throws NullPointerException if {@code id} is {@code null}
     */
    public ArtilleryShellEnvelopeType(ResourceLocation id) {
        super(id, REFERENCE_CALIBER_MILLIMETRES, REFERENCE_CAVITY_VOLUME_CUBIC_METRES,
                BASE_CASING_PLATE_COUNT, CASING_WALL_VOLUME_FRACTION, name);
    }

    @Override
    public double cavityVolumeForSizeClass(double caliberMillimetres) {
        double ratio = sizeRatioToReference(caliberMillimetres);
        double volume = getReferenceCavityVolumeCubicMetres() * ratio * ratio * ratio;
        if (!Double.isFinite(volume) || volume <= 0.0D) {
            throw new IllegalArgumentException("Derived cavity volume is out of range for caliber " +
                    caliberMillimetres + " mm");
        }
        return volume;
    }

    @Override
    public int casingPlateCountForSizeClass(double caliberMillimetres) {
        double ratio = sizeRatioToReference(caliberMillimetres);
        return roundCount(getBaseCasingPlateCount() * ratio * ratio);
    }

    @Override
    public int fractionalComponentItemMultiplierForSizeClass(double caliberMillimetres) {
        double ratio = sizeRatioToReference(caliberMillimetres);
        return ceilCount(ratio * ratio * ratio);
    }
}
