package supersymmetry.api.util;

/**
 * Shared units and conversions.
 * <p>
 * Physical calculations should use SI units: kilograms for mass and cubic metres for volume.
 * GregTech material densities are stored in grams per cubic centimetre, so conversion helpers are
 * provided here to keep callers from duplicating or mistaking those factors. Constants are exact
 * definitions. Please check you are using the right methods, or we'll all cry.
 */
public final class SusyUnits {

    /** Cubic metres in one litre. */
    public static final double CUBIC_METRES_PER_LITRE = 1.0E-3D;

    /** Kilograms in one litre, used when converting litre-denominated material amounts. */
    public static final double KILOGRAMS_PER_LITRE = 1.0D;

    /** Kilograms per cubic metre for a density of one gram per cubic centimetre. */
    public static final double KILOGRAMS_PER_CUBIC_METRE_PER_G_PER_CM3 = 1000.0D;

    private SusyUnits() {}

    /**
     * Converts a volume in litres to cubic metres.
     *
     * @param litres volume in litres
     * @return the same volume in cubic metres
     */
    public static double litresToCubicMetres(double litres) {
        return litres * CUBIC_METRES_PER_LITRE;
    }

    /**
     * Converts a volume in cubic metres to litres.
     *
     * @param cubicMetres volume in cubic metres
     * @return the same volume in litres
     */
    public static double cubicMetresToLitres(double cubicMetres) {
        return cubicMetres / CUBIC_METRES_PER_LITRE;
    }

    /**
     * Converts a material density from grams per cubic centimetre to kilograms per cubic metre.
     *
     * @param densityGramsPerCubicCentimetre density in grams per cubic centimetre
     * @return the same density in kilograms per cubic metre
     */
    public static double densityToKilogramsPerCubicMetre(double densityGramsPerCubicCentimetre) {
        return densityGramsPerCubicCentimetre * KILOGRAMS_PER_CUBIC_METRE_PER_G_PER_CM3;
    }

    /**
     * Computes mass from a GregTech material density and a volume in cubic metres.
     *
     * @param densityGramsPerCubicCentimetre density in grams per cubic centimetre
     * @param volumeCubicMetres              occupied volume in cubic metres
     * @return mass in kilograms
     */
    public static double massKilograms(double densityGramsPerCubicCentimetre, double volumeCubicMetres) {
        return densityToKilogramsPerCubicMetre(densityGramsPerCubicCentimetre) * volumeCubicMetres;
    }
}
