package supersymmetry.common.sound;

import supersymmetry.api.sound.SoundProfile;

/**
 * A single buffered or coalesced sound emission on the server.
 *
 * @param dimension
 *                  dimension id the emission belongs to
 * @param profile
 *                  sound profile describing playback and attenuation
 * @param x
 *                  source x position
 * @param y
 *                  source y position
 * @param z
 *                  source z position
 * @param loudness
 *                  emission-specific loudness scale, summed when emissions coalesce
 */
record SoundEmission(int dimension, SoundProfile profile, double x, double y, double z, double loudness) {

    /**
     * Combines this emission with another coincident emission of the same profile. The resulting
     * position is the loudness-weighted average of the two positions, and the loudness values are
     * summed.
     *
     * @param other
     *              the emission to merge into this one
     * @return the merged emission, or this emission if the combined loudness is invalid
     */
    SoundEmission merge(SoundEmission other) {
        double combinedLoudness = loudness + other.loudness;
        if (!isPositiveFinite(combinedLoudness)) {
            return this;
        }

        return new SoundEmission(
                dimension,
                profile,
                weightedAverage(x, loudness, other.x, other.loudness, combinedLoudness),
                weightedAverage(y, loudness, other.y, other.loudness, combinedLoudness),
                weightedAverage(z, loudness, other.z, other.loudness, combinedLoudness),
                combinedLoudness);
    }

    double squaredDistanceTo(SoundEmission other) {
        double dx = x - other.x;
        double dy = y - other.y;
        double dz = z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static double weightedAverage(double first, double firstWeight, double second, double secondWeight,
                                          double totalWeight) {
        return (first * firstWeight + second * secondWeight) / totalWeight;
    }

    private static boolean isPositiveFinite(double value) {
        return Double.isFinite(value) && value > 0.0D;
    }
}
