package supersymmetry.api.sound;

/**
 * The atmospheric values needed to propagate and attenuate a sound.
 * The speed of sound controls the delay before a sound arrives. The high-frequency absorption
 * coefficient controls how quickly the near layer fades into the far layer with distance
 *
 * @param silent
 *                                whether sound cannot travel through this atmosphere at all
 * @param speedOfSound
 *                                speed of sound in metres per second
 * @param highFrequencyAbsorption
 *                                exponential absorption coefficient per meter
 */
public record SoundAtmosphere(boolean silent, double speedOfSound, double highFrequencyAbsorption) {

    public static final SoundAtmosphere SILENT = new SoundAtmosphere(true, 0.0D, 0.0D);

    public SoundAtmosphere {
        if (silent) {
            speedOfSound = 0.0D;
            highFrequencyAbsorption = 0.0D;
        } else {
            if (!Double.isFinite(speedOfSound) || speedOfSound <= 0.0D) {
                throw new IllegalArgumentException("speedOfSound must be positive and finite");
            }
            if (!Double.isFinite(highFrequencyAbsorption) || highFrequencyAbsorption < 0.0D) {
                throw new IllegalArgumentException("highFrequencyAbsorption must be non-negative and finite");
            }
        }
    }
}
