package supersymmetry.api.raycast;

import supersymmetry.api.raycast.distributions.RayDistribution;

/**
 * Reusable output object for one deterministic ray sampled from a {@link RayDistribution}.
 * <p>
 * The fields are mutable so callers can reuse a single instance for every ray in a batch without
 * allocating. Instances are not thread-safe.
 */
public final class RaySample {

    /** Normalized direction X component. */
    private double x;
    /** Normalized direction Y component. */
    private double y;
    /** Normalized direction Z component. */
    private double z;
    /** Relative ray weight or power multiplier. */
    private double weight = 1.0D;

    /**
     * Creates an empty sample with default direction and unit weight.
     */
    public RaySample() {}

    /**
     * Replaces all sample components.
     *
     * @param x
     *               normalized direction X component
     * @param y
     *               normalized direction Y component
     * @param z
     *               normalized direction Z component
     * @param weight
     *               relative weight or power multiplier
     */
    public void set(double x, double y, double z, double weight) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.weight = weight;
    }

    /**
     * Replaces the direction while keeping the current weight.
     *
     * @param x
     *          normalized direction X component
     * @param y
     *          normalized direction Y component
     * @param z
     *          normalized direction Z component
     */
    public void setDirection(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Sets the relative weight or power multiplier.
     *
     * @param weight
     *               relative weight or power multiplier
     */
    public void setWeight(double weight) {
        this.weight = weight;
    }

    /**
     * @return normalized direction X component
     */
    public double x() {
        return x;
    }

    /**
     * @return normalized direction Y component
     */
    public double y() {
        return y;
    }

    /**
     * @return normalized direction Z component
     */
    public double z() {
        return z;
    }

    /**
     * @return relative weight or power multiplier
     */
    public double weight() {
        return weight;
    }
}
