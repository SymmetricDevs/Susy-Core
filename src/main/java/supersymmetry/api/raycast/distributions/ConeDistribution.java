package supersymmetry.api.raycast.distributions;

import net.minecraft.util.math.Vec3d;

import supersymmetry.api.raycast.RaySample;

/**
 * Deterministic cone-shaped ray distribution with even solid-angle coverage.
 * <p>
 * Directions lie in a circular cone around a caller-supplied axis. Sampling uses the same
 * golden-angle spiral pattern as {@link FibonacciSphereDistribution}, distributed over the
 * spherical cap between the cone axis and its half-angle. The seed is ignored because this is a
 * fixed geometric direction set.
 */
public final class ConeDistribution implements RayDistribution {

    /** Golden angle in radians. */
    private static final double GOLDEN_ANGLE = Math.PI * (3.0D - Math.sqrt(5.0D));

    /** Normalized cone axis X component. */
    private final double axisX;
    /** Normalized cone axis Y component. */
    private final double axisY;
    /** Normalized cone axis Z component. */
    private final double axisZ;
    /** Orthonormal tangent basis vector X component. */
    private final double tangentX;
    /** Orthonormal tangent basis vector Y component. */
    private final double tangentY;
    /** Orthonormal tangent basis vector Z component. */
    private final double tangentZ;
    /** Orthonormal bitangent basis vector X component. */
    private final double bitangentX;
    /** Orthonormal bitangent basis vector Y component. */
    private final double bitangentY;
    /** Orthonormal bitangent basis vector Z component. */
    private final double bitangentZ;
    /** Cosine of the cone half-angle. */
    private final double cosHalfAngle;
    /** Number of directions produced. */
    private final int rayCount;

    /**
     * Creates a cone distribution around a vector axis.
     *
     * @param axis
     *                         cone axis; may be unnormalized but must be non-zero and finite
     * @param halfAngleRadians
     *                         cone half-angle in radians, in {@code [0, pi]}
     * @param rayCount
     *                         number of rays; must be positive
     */
    public ConeDistribution(Vec3d axis, double halfAngleRadians, int rayCount) {
        this(requireAxis(axis).x, requireAxis(axis).y, requireAxis(axis).z, halfAngleRadians, rayCount);
    }

    /**
     * Creates a cone distribution around primitive axis components.
     *
     * @param axisX
     *                         cone axis X component; will be normalized
     * @param axisY
     *                         cone axis Y component; will be normalized
     * @param axisZ
     *                         cone axis Z component; will be normalized
     * @param halfAngleRadians
     *                         cone half-angle in radians, in {@code [0, pi]}
     * @param rayCount
     *                         number of rays; must be positive
     */
    public ConeDistribution(double axisX, double axisY, double axisZ, double halfAngleRadians, int rayCount) {
        if (!Double.isFinite(axisX) || !Double.isFinite(axisY) || !Double.isFinite(axisZ)) {
            throw new IllegalArgumentException("axis must be finite");
        }
        double axisLengthSquared = axisX * axisX + axisY * axisY + axisZ * axisZ;
        if (!(axisLengthSquared > 0.0D) || !Double.isFinite(axisLengthSquared)) {
            throw new IllegalArgumentException("axis must be non-zero and finite");
        }
        if (!Double.isFinite(halfAngleRadians) || halfAngleRadians < 0.0D || halfAngleRadians > Math.PI) {
            throw new IllegalArgumentException("halfAngleRadians must be in [0, pi]: " + halfAngleRadians);
        }
        if (rayCount <= 0) {
            throw new IllegalArgumentException("rayCount must be positive: " + rayCount);
        }

        double invAxisLength = 1.0D / Math.sqrt(axisLengthSquared);
        this.axisX = axisX * invAxisLength;
        this.axisY = axisY * invAxisLength;
        this.axisZ = axisZ * invAxisLength;

        double referenceX;
        double referenceY;
        double referenceZ;
        if (Math.abs(this.axisY) < 0.999D) {
            referenceX = 0.0D;
            referenceY = 1.0D;
            referenceZ = 0.0D;
        } else {
            referenceX = 1.0D;
            referenceY = 0.0D;
            referenceZ = 0.0D;
        }

        double tangentXValue = this.axisY * referenceZ - this.axisZ * referenceY;
        double tangentYValue = this.axisZ * referenceX - this.axisX * referenceZ;
        double tangentZValue = this.axisX * referenceY - this.axisY * referenceX;
        double invTangentLength = 1.0D / Math.sqrt(tangentXValue * tangentXValue +
                tangentYValue * tangentYValue + tangentZValue * tangentZValue);
        this.tangentX = tangentXValue * invTangentLength;
        this.tangentY = tangentYValue * invTangentLength;
        this.tangentZ = tangentZValue * invTangentLength;

        this.bitangentX = this.axisY * this.tangentZ - this.axisZ * this.tangentY;
        this.bitangentY = this.axisZ * this.tangentX - this.axisX * this.tangentZ;
        this.bitangentZ = this.axisX * this.tangentY - this.axisY * this.tangentX;

        this.cosHalfAngle = Math.cos(halfAngleRadians);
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
        double slice = (index + 0.5D) / rayCount;
        double cosTheta = 1.0D - slice * (1.0D - cosHalfAngle);
        double sinTheta = Math.sqrt(Math.max(0.0D, 1.0D - cosTheta * cosTheta));
        double angle = index * GOLDEN_ANGLE;
        double cosAngle = Math.cos(angle);
        double sinAngle = Math.sin(angle);
        double tangentScale = sinTheta * cosAngle;
        double bitangentScale = sinTheta * sinAngle;
        double x = axisX * cosTheta + tangentX * tangentScale + bitangentX * bitangentScale;
        double y = axisY * cosTheta + tangentY * tangentScale + bitangentY * bitangentScale;
        double z = axisZ * cosTheta + tangentZ * tangentScale + bitangentZ * bitangentScale;
        double length = Math.sqrt(x * x + y * y + z * z);
        out.set(x / length, y / length, z / length, 1.0D);
    }

    /**
     * Validates and returns a vector axis.
     *
     * @param axis
     *             axis vector
     * @return the same axis
     */
    private static Vec3d requireAxis(Vec3d axis) {
        if (axis == null) {
            throw new NullPointerException("axis");
        }
        return axis;
    }
}
