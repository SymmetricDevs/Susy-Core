package supersymmetry.api.sound;

/**
 * Pure calculations used by the client-side scheduler and by vanilla sound attenuation.
 * With linear attenuation the source gain at distance {@code d} is:
 * <ul>
 * <li>{@code volume * (1 - d / 16)} when {@code volume <= 1}</li>
 * <li>{@code 1 - d / (16 * volume)} when {@code volume > 1}</li>
 * </ul>
 * The second form is the vanilla trick used to make a sound audible far beyond 16 blocks: raising
 * the volume above one expands the attenuation distance while the initial gain is clamped to one.
 * {@link #attenuationVolume(double, double)} inverts these formulas so a layer can be played at a
 * chosen gain.
 */
public final class SoundPropagationMath {

    private static final double TICKS_PER_SECOND = 20.0D;
    private static final double VANILLA_ATTENUATION_DISTANCE = 16.0D;

    private SoundPropagationMath() {}

    /**
     * Computes how many client ticks a sound takes to travel a distance.
     *
     * @param distance
     *                     distance in blocks
     * @param speedOfSound
     *                     atmosphere speed of sound in blocks per second
     * @return at least one tick
     */
    public static int travelDelayTicks(double distance, double speedOfSound) {
        if (!isPositiveFinite(speedOfSound)) {
            return 1;
        }

        double ticks = Math.ceil(Math.max(0.0D, distance) / speedOfSound * TICKS_PER_SECOND);
        if (!Double.isFinite(ticks)) {
            return 1;
        }
        return Math.max(1, (int) Math.min(ticks, Integer.MAX_VALUE));
    }

    /**
     * Computes the overall gain of a sound at a listener distance, including the profile falloff,
     * the profile base loudness and the emission loudness scale. The result is clamped to
     * {@code [0, 1]}.
     *
     * @param profile
     *                      sound profile
     * @param distance
     *                      listener distance in blocks
     * @param loudnessScale
     *                      emission-specific loudness scale
     * @return overall gain, or zero when the sound is out of range or the inputs are invalid
     */
    public static double overallGain(SoundProfile profile, double distance, double loudnessScale) {
        if (!Double.isFinite(distance) || distance < 0.0D) {
            return 0.0D;
        }
        if (!isPositiveFinite(loudnessScale)) {
            return 0.0D;
        }

        double remaining = 1.0D - distance / profile.maxRange();
        if (remaining <= 0.0D) {
            return 0.0D;
        }

        double gain = profile.baseLoudness() * loudnessScale *
                Math.pow(remaining, profile.falloffExponent());
        if (!Double.isFinite(gain)) {
            return 0.0D;
        }
        return Math.clamp(gain, 0.0D, 1.0D);
    }

    /**
     * Computes the near-layer weight of the near/far crossfade. High frequencies are absorbed
     * exponentially with distance, so the near layer fades out as the far layer fades in.
     *
     * @param highFrequencyAbsorption
     *                                absorption coefficient in inverse blocks
     * @param distance
     *                                listener distance in blocks
     * @return near-layer weight in {@code [0, 1]}; the far-layer weight is {@code 1 - result}
     */
    public static double nearWeight(double highFrequencyAbsorption, double distance) {
        double absorption = Math.max(0.0D, highFrequencyAbsorption);
        double travelled = Math.max(0.0D, distance);
        double weight = Math.exp(-absorption * travelled);
        return Double.isFinite(weight) ? Math.clamp(weight, 0.0D, 1.0D) : 0.0D;
    }

    /**
     * Chooses the vanilla sound volume that produces the desired gain at the listener distance.
     * Volumes above one expand the linear attenuation distance; volumes at or below one use the
     * fixed 16-block attenuation distance and simply scale the initial volume.
     *
     * @param gain
     *                 desired layer gain in {@code [0, 1]}
     * @param distance
     *                 listener distance in blocks
     * @return vanilla sound volume, or zero when the gain is not positive
     */
    public static float attenuationVolume(double gain, double distance) {
        if (!isPositiveFinite(gain)) {
            return 0.0F;
        }
        if (gain >= 1.0D) {
            return 1.0F;
        }

        double travelled = Math.max(0.0D, distance);
        double fixedAttenuation = 1.0D - travelled / VANILLA_ATTENUATION_DISTANCE;
        double volume;
        if (fixedAttenuation > 0.0D && gain <= fixedAttenuation) {
            volume = gain / fixedAttenuation;
        } else {
            volume = travelled / (VANILLA_ATTENUATION_DISTANCE * (1.0D - gain));
        }

        if (!isPositiveFinite(volume)) {
            return 0.0F;
        }
        return (float) Math.min(volume, Float.MAX_VALUE);
    }

    private static boolean isPositiveFinite(double value) {
        return Double.isFinite(value) && value > 0.0D;
    }
}
