package supersymmetry.api.raycast;

import supersymmetry.api.raycast.distributions.RayDistribution;

/**
 * Reusable distribution facade that binds a {@link RayDistribution} to one caller seed.
 * <p>
 * It performs no caching or allocation; {@link #getRay(int, RaySample)} simply forwards the bound
 * seed to the distribution. This is a convenience for explosion/burst loops that want a stable
 * seed and ray count without threading both through every call.
 */
public final class RaySampler {

    /** Backing ray distribution. */
    private final RayDistribution distribution;
    /** Bound caller seed. */
    private long seed;

    /**
     * Creates a sampler for the given distribution and seed.
     *
     * @param distribution
     *                     ray distribution
     * @param seed
     *                     caller seed
     */
    public RaySampler(RayDistribution distribution, long seed) {
        if (distribution == null) {
            throw new NullPointerException("distribution");
        }
        this.distribution = distribution;
        this.seed = seed;
    }

    /**
     * @return the backing distribution
     */
    public RayDistribution distribution() {
        return distribution;
    }

    /**
     * @return the currently bound seed
     */
    public long seed() {
        return seed;
    }

    /**
     * Changes the bound seed for subsequent {@link #getRay(int, RaySample)} calls.
     *
     * @param seed
     *             new caller seed
     */
    public void setSeed(long seed) {
        this.seed = seed;
    }

    /**
     * @return number of rays produced by the backing distribution
     */
    public int rayCount() {
        return distribution.rayCount();
    }

    /**
     * Writes the ray at {@code index} using the bound seed.
     *
     * @param index
     *              zero-based ray index
     * @param out
     *              caller-owned output sample
     */
    public void getRay(int index, RaySample out) {
        distribution.getRay(index, seed, out);
    }
}
