package supersymmetry.api.raycast;

/**
 * Immutable options controlling a {@link BallisticRaycaster} trajectory cast.
 * <p>
 * Units are generic but must be consistent across the cast arguments and options: time in seconds,
 * distance in blocks, velocity in blocks per second, and gravity in blocks per second squared.
 */
public final class BallisticOptions {

    /** Default maximum spatial distance covered by one adaptive sample step. */
    public static final double DEFAULT_MAX_STEP_LENGTH = 1.0D;

    /** Default maximum deviation between the true trajectory and a sampled step chord. */
    public static final double DEFAULT_MAX_CHORD_ERROR = 0.05D;

    /** Default maximum number of trajectory samples per cast. */
    public static final int DEFAULT_MAX_SAMPLES = 4096;

    /** Hard upper bound on samples per cast; larger configured values are clamped. */
    public static final int MAX_SAMPLES_LIMIT = 100_000;

    /** Default options: no time or distance cap, dynamic stepping, and bounded sample count. */
    public static final BallisticOptions DEFAULT = new BallisticOptions();

    /** Maximum flight time from launch, or positive infinity for no time cap. */
    private final double maxTime;
    /** Maximum trajectory arc length from launch, or positive infinity for no distance cap. */
    private final double maxDistance;
    /** Maximum number of samples processed per cast. */
    private final int maxSamples;
    /** Maximum spatial distance covered by one sample step. */
    private final double maxStepLength;
    /** Maximum trajectory-to-chord deviation used to bound the dynamic time step. */
    private final double maxChordError;

    /**
     * Creates options with no time or distance cap, dynamic stepping defaults, and the default
     * sample cap.
     */
    public BallisticOptions() {
        this(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, DEFAULT_MAX_SAMPLES,
                DEFAULT_MAX_STEP_LENGTH, DEFAULT_MAX_CHORD_ERROR);
    }

    /**
     * Creates options with explicit time, distance, and sample caps using the default dynamic
     * stepping parameters.
     *
     * @param maxTime
     *                    maximum flight time from launch; must be non-negative and not NaN, and may
     *                    be positive infinity
     * @param maxDistance
     *                    maximum trajectory arc length from launch; must be non-negative and not
     *                    NaN, and may be positive infinity
     * @param maxSamples
     *                    maximum number of samples per cast; must be positive and is clamped to
     *                    {@link #MAX_SAMPLES_LIMIT}
     */
    public BallisticOptions(double maxTime, double maxDistance, int maxSamples) {
        this(maxTime, maxDistance, maxSamples, DEFAULT_MAX_STEP_LENGTH, DEFAULT_MAX_CHORD_ERROR);
    }

    /**
     * Creates options with explicit limits and dynamic stepping parameters.
     *
     * @param maxTime
     *                      maximum flight time from launch; must be non-negative and not NaN, and
     *                      may be positive infinity
     * @param maxDistance
     *                      maximum trajectory arc length from launch; must be non-negative and not
     *                      NaN, and may be positive infinity
     * @param maxSamples
     *                      maximum number of samples per cast; must be positive and is clamped to
     *                      {@link #MAX_SAMPLES_LIMIT}
     * @param maxStepLength
     *                      maximum spatial distance covered by one sample step; must be finite and
     *                      positive
     * @param maxChordError
     *                      maximum deviation between the curved trajectory and a sampled step
     *                      chord; must be finite and positive
     */
    public BallisticOptions(double maxTime, double maxDistance, int maxSamples,
                            double maxStepLength, double maxChordError) {
        if (Double.isNaN(maxTime) || maxTime < 0.0D) {
            throw new IllegalArgumentException("maxTime must be non-negative and not NaN: " + maxTime);
        }
        if (Double.isNaN(maxDistance) || maxDistance < 0.0D) {
            throw new IllegalArgumentException("maxDistance must be non-negative and not NaN: " + maxDistance);
        }
        if (maxSamples <= 0) {
            throw new IllegalArgumentException("maxSamples must be positive: " + maxSamples);
        }
        if (!Double.isFinite(maxStepLength) || maxStepLength <= 0.0D) {
            throw new IllegalArgumentException("maxStepLength must be finite and positive: " + maxStepLength);
        }
        if (!Double.isFinite(maxChordError) || maxChordError <= 0.0D) {
            throw new IllegalArgumentException("maxChordError must be finite and positive: " + maxChordError);
        }
        this.maxTime = maxTime;
        this.maxDistance = maxDistance;
        this.maxSamples = Math.min(maxSamples, MAX_SAMPLES_LIMIT);
        this.maxStepLength = maxStepLength;
        this.maxChordError = maxChordError;
    }

    /**
     * @return maximum flight time from launch, possibly positive infinity
     */
    public double maxTime() {
        return maxTime;
    }

    /**
     * @return maximum trajectory arc length from launch, possibly positive infinity
     */
    public double maxDistance() {
        return maxDistance;
    }

    /**
     * @return maximum number of samples processed per cast
     */
    public int maxSamples() {
        return maxSamples;
    }

    /**
     * @return maximum spatial distance covered by one sample step
     */
    public double maxStepLength() {
        return maxStepLength;
    }

    /**
     * @return maximum trajectory-to-chord deviation used to bound the dynamic time step
     */
    public double maxChordError() {
        return maxChordError;
    }
}
