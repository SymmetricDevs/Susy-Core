package supersymmetry.api.raycast.distributions;

import supersymmetry.api.raycast.RaySample;

/**
 * Deterministic generator of ray directions and per-ray weights.
 * <p>
 * Implementations must produce the same sample for a given {@code (index, seed)} regardless of
 * call order or how rays are split across ticks. Implementations should be stateless or immutable
 * after construction, and should write directions/weights into the caller-supplied
 * {@link RaySample} rather than allocating per ray. Built-in distributions are deterministic geometric
 * direction sets and may ignore {@code seed}.
 * The seed is available for implementations that add deterministic jitter or per-ray weight variation.
 */
public interface RayDistribution {

    /**
     * Returns the number of rays produced by this distribution.
     *
     * @return non-negative ray count
     */
    int rayCount();

    /**
     * Writes the ray at {@code index} into {@code out}.
     *
     * @param index
     *              zero-based ray index in {@code [0, rayCount())}
     * @param seed
     *              caller seed
     * @param out
     *              caller-owned output sample
     */
    void getRay(int index, long seed, RaySample out);
}
