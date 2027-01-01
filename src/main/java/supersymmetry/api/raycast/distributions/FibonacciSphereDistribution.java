package supersymmetry.api.raycast.distributions;

import supersymmetry.api.raycast.RaySample;

/**
 * Deterministic Fibonacci-sphere ray distribution with even solid-angle coverage.
 * Directions are sampled on the unit sphere using the golden-angle spiral. The seed is ignored
 * because this is a fixed geometric direction set.
 */
public final class FibonacciSphereDistribution implements RayDistribution {

    /** Golden angle in radians. */
    private static final double GOLDEN_ANGLE = Math.PI * (3.0D - Math.sqrt(5.0D));

    /** Number of directions produced. */
    private final int rayCount;

    /**
     * Creates a Fibonacci sphere distribution with the given number of directions.
     *
     * @param rayCount number of rays, must be positive
     */
    public FibonacciSphereDistribution(int rayCount) {
        if (rayCount <= 0) {
            throw new IllegalArgumentException("rayCount must be positive: " + rayCount);
        }
        this.rayCount = rayCount;
    }

    @Override
    public int rayCount() {
        return rayCount;
    }

    @Override
    public void getRay(int index, long seed, RaySample out) {
        if (out == null) {
            throw new NullPointerException("out");
        }
        if (index < 0 || index >= rayCount) {
            throw new IndexOutOfBoundsException("index=" + index + ", rayCount=" + rayCount);
        }
        double z = 1.0D - 2.0D * ((index + 0.5D) / rayCount);
        double radius = Math.sqrt(Math.max(0.0D, 1.0D - z * z));
        double angle = index * GOLDEN_ANGLE;
        double x = Math.cos(angle) * radius;
        double y = z;
        double zDirection = Math.sin(angle) * radius;
        double length = Math.sqrt(x * x + y * y + zDirection * zDirection);
        out.set(x / length, y / length, zDirection / length, 1.0D);
    }
}
