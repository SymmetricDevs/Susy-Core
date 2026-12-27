package supersymmetry.api.raycast;

/**
 * Immutable options controlling a {@link FixedStepRaycaster} march.
 * <p>
 * The default step length is the float-literal {@code 0.3F} promoted to double, matching vanilla
 * explosion marching distance between samples.
 */
public final class FixedStepOptions {

    /** Default sample spacing matching vanilla's {@code 0.3F} explosion step. */
    public static final double DEFAULT_STEP_LENGTH = 0.3F;

    /** Default maximum number of samples per ray. */
    public static final int DEFAULT_MAX_SAMPLES = 4096;

    /** Hard upper bound on samples per ray; larger configured values are clamped. */
    public static final int MAX_SAMPLES_LIMIT = 100_000;

    /** Default options: vanilla-like step spacing, no distance cap, grouped cell callback mode. */
    public static final FixedStepOptions DEFAULT = new FixedStepOptions();

    /** Distance between consecutive fixed-step samples. */
    private final double stepLength;
    /** Maximum sample distance from the ray origin, or positive infinity for no cap. */
    private final double maxDistance;
    /** Maximum number of samples processed per ray. */
    private final int maxSamples;
    /** Whether callbacks are invoked once per non-air sample instead of once per non-air cell. */
    private final boolean perSampleCallback;

    /**
     * Creates options with default step spacing, no distance cap, and grouped cell callbacks.
     */
    public FixedStepOptions() {
        this(DEFAULT_STEP_LENGTH, Double.POSITIVE_INFINITY, DEFAULT_MAX_SAMPLES, false);
    }

    /**
     * Creates grouped-callback options with an explicit step length, distance cap, and sample cap.
     *
     * @param stepLength
     *                    distance between consecutive samples; must be finite and positive
     * @param maxDistance
     *                    maximum sample distance from the ray origin; must be non-negative and not
     *                    NaN, and may be positive infinity
     * @param maxSamples
     *                    maximum number of samples per ray; must be positive and is clamped to
     *                    {@link #MAX_SAMPLES_LIMIT}
     */
    public FixedStepOptions(double stepLength, double maxDistance, int maxSamples) {
        this(stepLength, maxDistance, maxSamples, false);
    }

    /**
     * Creates options with explicit step length, distance cap, sample cap, and callback mode.
     *
     * @param stepLength
     *                          distance between consecutive samples; must be finite and positive
     * @param maxDistance
     *                          maximum sample distance from the ray origin; must be non-negative and not
     *                          NaN, and may be positive infinity
     * @param maxSamples
     *                          maximum number of samples per ray; must be positive and is clamped to
     *                          {@link #MAX_SAMPLES_LIMIT}
     * @param perSampleCallback
     *                          {@code true} to invoke the callback once per non-air sample;
     *                          {@code false} to invoke it once per non-air cell with the sample count
     */
    public FixedStepOptions(double stepLength, double maxDistance, int maxSamples, boolean perSampleCallback) {
        if (!Double.isFinite(stepLength) || stepLength <= 0.0D) {
            throw new IllegalArgumentException("stepLength must be finite and positive: " + stepLength);
        }
        if (Double.isNaN(maxDistance) || maxDistance < 0.0D) {
            throw new IllegalArgumentException("maxDistance must be non-negative and not NaN: " + maxDistance);
        }
        if (maxSamples <= 0) {
            throw new IllegalArgumentException("maxSamples must be positive: " + maxSamples);
        }
        this.stepLength = stepLength;
        this.maxDistance = maxDistance;
        this.maxSamples = Math.min(maxSamples, MAX_SAMPLES_LIMIT);
        this.perSampleCallback = perSampleCallback;
    }

    /**
     * @return distance between consecutive fixed-step samples
     */
    public double stepLength() {
        return stepLength;
    }

    /**
     * @return maximum sample distance from the ray origin, possibly positive infinity
     */
    public double maxDistance() {
        return maxDistance;
    }

    /**
     * @return maximum number of samples processed per ray
     */
    public int maxSamples() {
        return maxSamples;
    }

    /**
     * @return whether callbacks are invoked per non-air sample instead of per non-air cell
     */
    public boolean perSampleCallback() {
        return perSampleCallback;
    }
}
