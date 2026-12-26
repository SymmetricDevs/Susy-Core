package supersymmetry.common.warfare.payload.envelopes;

import net.minecraft.util.ResourceLocation;
import supersymmetry.api.warfare.payload.PayloadEnvelopeType;

public class BombShellEnvelopeType extends PayloadEnvelopeType {

    /** Reference diameter for reference bomb shell type in millimetres. */
    public static final double REFERENCE_DIAMETER_MILLIMETRES = 100.0D;
    /** Reference cavity volume of the built-in bomb shell type in cubic metres. */
    public static final double REFERENCE_CAVITY_VOLUME_CUBIC_METRES = 0.0025D;
    /** Base casing plate cost of the built-in bomb shell type. */
    public static final int BASE_CASING_PLATE_COUNT = 1;
    /** Casing wall volume as a fraction of cavity volume for the built-in bomb shell type. */
    public static final double CASING_WALL_VOLUME_FRACTION = 0.02D;
    public static final String name = "Bomb Shell";

    public BombShellEnvelopeType(ResourceLocation id) {
        super(id, REFERENCE_DIAMETER_MILLIMETRES, REFERENCE_CAVITY_VOLUME_CUBIC_METRES,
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
