package supersymmetry.api.raycast;

/**
 * Small deterministic SplitMix64 pseudo-random generator for ray sampling.
 * <p>
 * Each instance is a mutable stream and is not thread-safe. For order-independent per-ray
 * streams, use {@link #forRay(long, long)} or {@link #reseed(long, long)} so the stream depends
 * only on the caller seed and ray index, not on how many rays were generated before it.
 */
public final class RayRandom {

    /** SplitMix64 increment. */
    private static final long GAMMA = 0x9E3779B97F4A7C15L;
    /** First SplitMix64 mix multiplier. */
    private static final long MIX_MULTIPLIER_1 = 0xBF58476D1CE4E5B9L;
    /** Second SplitMix64 mix multiplier. */
    private static final long MIX_MULTIPLIER_2 = 0x94D049BB133111EBL;

    /** Mutable generator state. */
    private long state;

    /**
     * Creates a generator seeded with zero.
     */
    public RayRandom() {
        this(0L);
    }

    /**
     * Creates a generator with the given seed.
     *
     * @param seed
     *             initial seed
     */
    public RayRandom(long seed) {
        this.state = seed;
    }

    /**
     * Returns the deterministic seed for one ray stream.
     * <p>
     * The result depends only on {@code seed} and {@code rayIndex}, so rays can be generated in
     * any order or split across ticks without changing their stream.
     *
     * @param seed
     *                 caller seed
     * @param rayIndex
     *                 zero-based ray index
     * @return derived stream seed
     */
    public static long deriveSeed(long seed, long rayIndex) {
        return mix64(seed + GAMMA * (rayIndex + 1L));
    }

    /**
     * Creates a generator dedicated to one ray.
     *
     * @param seed
     *                 caller seed
     * @param rayIndex
     *                 zero-based ray index
     * @return a new generator for that ray
     */
    public static RayRandom forRay(long seed, long rayIndex) {
        return new RayRandom(deriveSeed(seed, rayIndex));
    }

    /**
     * Re-seeds this generator from a caller seed and ray index without allocating.
     *
     * @param seed
     *                 caller seed
     * @param rayIndex
     *                 zero-based ray index
     */
    public void reseed(long seed, long rayIndex) {
        state = deriveSeed(seed, rayIndex);
    }

    /**
     * Sets the raw generator state.
     *
     * @param seed
     *             raw state seed
     */
    public void setSeed(long seed) {
        state = seed;
    }

    /**
     * Returns the next 64-bit random value.
     *
     * @return next random bits
     */
    public long nextLong() {
        state += GAMMA;
        return mix64(state);
    }

    /**
     * Returns a uniformly distributed non-negative int.
     *
     * @return next random int
     */
    public int nextInt() {
        return (int) (nextLong() >>> 32);
    }

    /**
     * Returns a uniformly distributed int in {@code [0, bound)}.
     *
     * @param bound
     *              upper bound, exclusive
     * @return next random int
     */
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive");
        }
        int bits = (int) (nextLong() >>> 33);
        int value = bits % bound;
        while (bits - value + (bound - 1) < 0) {
            bits = (int) (nextLong() >>> 33);
            value = bits % bound;
        }
        return value;
    }

    /**
     * Returns a uniformly distributed boolean.
     *
     * @return next random boolean
     */
    public boolean nextBoolean() {
        return (nextLong() & 1L) != 0L;
    }

    /**
     * Returns a uniformly distributed float in {@code [0, 1)}.
     *
     * @return next random float
     */
    public float nextFloat() {
        return (nextLong() >>> 40) * 0x1.0p-24F;
    }

    /**
     * Returns a uniformly distributed double in {@code [0, 1)}.
     *
     * @return next random double
     */
    public double nextDouble() {
        return (nextLong() >>> 11) * 0x1.0p-53D;
    }

    /**
     * Applies the SplitMix64 finalizer to a value.
     *
     * @param value
     *              input state or seed
     * @return mixed value
     */
    private static long mix64(long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * MIX_MULTIPLIER_1;
        z = (z ^ (z >>> 27)) * MIX_MULTIPLIER_2;
        return z ^ (z >>> 31);
    }
}
