package supersymmetry.api.util;

import static java.lang.Math.sqrt;
import static supersymmetry.api.rocketry.NozzleFlow.GAS_CONSTANT;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public class BallisticsMathHelper {

    /**
     * <a href="https://en.wikipedia.org/wiki/Euclidean_distance">Bro, it's just the
     * Euclidean distance in 3D bro</a>
     *
     * @param x1
     *           the launch X coordinate
     * @param y1
     *           the launch Y coordinate
     * @param z1
     *           the launch Z coordinate
     * @param x2
     *           the target X coordinate
     * @param y2
     *           the target Y coordinate
     * @param z2
     *           the target Z coordinate
     * @return The (squared) Euclidean distance in 3D bro
     */
    public static double distanceSquared(double x1, double y1, double z1, double x2, double y2, double z2) {
        return (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1) + (z2 - z1) * (z2 - z1);
    }

    /**
     * Computes the minimum velocity required to reach the target on an ideal
     * ballistic trajectory under constant gravitational acceleration.
     *
     * @param x1
     *           the launch X coordinate
     * @param y1
     *           the launch Y coordinate
     * @param z1
     *           the launch Z coordinate
     * @param x2
     *           the target X coordinate
     * @param y2
     *           the target Y coordinate
     * @param z2
     *           the target Z coordinate
     * @param a
     *           the magnitude of gravitational acceleration in m*s^-2 (must be
     *           positive)
     * @return the minimum launch velocity necessary for a ballistic solution to
     *         exist
     */
    public static double minimumVelocity(double x1, double y1, double z1, double x2, double y2, double z2, double a) {
        double D = sqrt(distanceSquared(x1, y1, z1, x2, y2, z2));
        return sqrt(a * (D + y2 - y1));
    }

    /**
     * Computes the time of flight for an ideal ballistic trajectory between two
     * points under constant gravitational acceleration. The coordinate system uses
     * the positive Y-axis as the vertical direction. Gravity acts in the negative Y
     * direction with magnitude {@code g}. Air resistance, the Earth's curvature,
     * the Earth's rotation and General Relativity are ignored (for now 😈). If
     * {@code lowPath} is {@code true}, the lower-angle trajectory is used.
     * Otherwise, the higher-angle trajectory is used. If the specified launch speed
     * is insufficient to reach the target, this method returns {@code -1}.
     *
     * @param x1
     *                the launch X coordinate
     * @param y1
     *                the launch Y coordinate
     * @param z1
     *                the launch Z coordinate
     * @param x2
     *                the target X coordinate
     * @param y2
     *                the target Y coordinate
     * @param z2
     *                the target Z coordinate
     * @param v
     *                the launch speed in m/s
     * @param a
     *                the magnitude of gravitational acceleration in m*s^-2 (must be
     *                positive)
     * @param lowPath
     *                {@code true} for the lower-angle trajectory, {@code false} for the
     *                higher-angle trajectory
     * @return the flight time in seconds, or {@code -1} if no ballistic trajectory
     *         exists for the specified launch speed
     */
    public static double flightTime(double x1, double y1, double z1, double x2, double y2, double z2, double v,
                                    double a, boolean lowPath) {
        if (v < minimumVelocity(x1, y1, z1, x2, y2, z2, a))
            return -1;
        double dy = y2 - y1;
        double term = v * v - a * dy;
        double disc = sqrt(term * term - a * a * distanceSquared(x1, y1, z1, x2, y2, z2));
        if (lowPath) {
            return sqrt(2 * (term - disc)) / a;
        } else {
            return sqrt(2 * (term + disc)) / a;
        }
    }

    /**
     * Computes the time of flight for an ideal ballistic trajectory between two
     * points under constant gravitational acceleration. The coordinate system uses
     * the positive Y-axis as the vertical direction. Gravity acts in the negative Y
     * direction with magnitude {@code g}. Air resistance, the Earth's curvature,
     * the Earth's rotation and General Relativity are ignored (for now 😈). If
     * {@code lowPath} is {@code true}, the lower-angle trajectory is used.
     * Otherwise, the higher-angle trajectory is used. If the specified launch speed
     * is insufficient to reach the target, this method returns {@code -1}.
     *
     * @param startPos
     *                  Launch position
     * @param targetPos
     *                  Target position
     * @param a
     *                  the magnitude of gravitational acceleration in m*s^-2 (must be
     *                  positive)
     * @param lowPath
     *                  {@code true} for the lower-angle trajectory, {@code false} for the
     *                  higher-angle trajectory
     * @return the flight time in seconds, or {@code -1} if no ballistic trajectory
     *         exists for the specified launch speed
     */
    public static double flightTime(BlockPos startPos, BlockPos targetPos, double v, double a, boolean lowPath) {
        return flightTime(startPos.getX(), startPos.getY(), startPos.getZ(), targetPos.getX(), targetPos.getY(),
                targetPos.getZ(), v, a, lowPath);
    }

    /**
     * Computes the time of flight for an ideal ballistic trajectory between two
     * points under constant gravitational acceleration. The coordinate system uses
     * the positive Y-axis as the vertical direction. Gravity acts in the negative Y
     * direction with magnitude {@code g}. Air resistance, the Earth's curvature,
     * the Earth's rotation and General Relativity are ignored (for now 😈). If
     * {@code lowPath} is {@code true}, the lower-angle trajectory is used.
     * Otherwise, the higher-angle trajectory is used. If the specified launch speed
     * is insufficient to reach the target, this method returns {@code -1}.
     *
     * @param startPos
     *                  Launch position
     * @param targetPos
     *                  Target position
     * @param a
     *                  the magnitude of gravitational acceleration in m*s^-2 (must be
     *                  positive)
     * @param lowPath
     *                  {@code true} for the lower-angle trajectory, {@code false} for the
     *                  higher-angle trajectory
     * @return the flight time in seconds, or {@code -1} if no ballistic trajectory
     *         exists for the specified launch speed
     */
    public static double flightTime(Vec3d startPos, Vec3d targetPos, double v, double a, boolean lowPath) {
        return flightTime(startPos.x, startPos.y, startPos.z, targetPos.x, targetPos.y, targetPos.z, v, a, lowPath);
    }

    /**
     * Computes the launch pitch of an ideal ballistic trajectory. The result uses the same
     * convention as {@link #hitPositionAtY}: positive pitch looks upwards, in degrees
     *
     * @param x1
     *             the launch X coordinate
     * @param y1
     *             the launch Y coordinate
     * @param z1
     *             the launch Z coordinate
     * @param x2
     *             the target X coordinate
     * @param y2
     *             the target Y coordinate
     * @param z2
     *             the target Z coordinate
     * @param a
     *             the magnitude of gravitational acceleration in m*s^-2
     * @param time
     *             the flight time in seconds
     * @return the launch pitch in degrees, or {@code NaN} if the flight time is not positive
     */
    public static double launchPitch(double x1, double y1, double z1, double x2, double y2, double z2,
                                     double a, double time) {
        if (time <= 0.0D) {
            return Double.NaN;
        }
        double horizontal = sqrt((x2 - x1) * (x2 - x1) + (z2 - z1) * (z2 - z1));
        double verticalScale = (y2 - y1) + 0.5D * a * time * time;
        return Math.toDegrees(Math.atan2(verticalScale, horizontal));
    }

    /**
     * Overload of {@link #launchPitch(double, double, double, double, double, double, double, double)}
     * accepting {@link Vec3d} positions
     */
    public static double launchPitch(Vec3d startPos, Vec3d targetPos, double a, double time) {
        return launchPitch(startPos.x, startPos.y, startPos.z, targetPos.x, targetPos.y, targetPos.z, a, time);
    }

    /**
     * Computes the flight time for an ideal ballistic trajectory whose launch pitch lies within
     * the given inclusive range. Returns {@code -1} if no such trajectory exists
     */
    public static double flightTime(double x1, double y1, double z1, double x2, double y2, double z2, double v,
                                    double a, boolean lowPath, double minPitch, double maxPitch) {
        double time = flightTime(x1, y1, z1, x2, y2, z2, v, a, lowPath);
        if (time <= 0.0D || !Double.isFinite(time)) {
            return -1;
        }
        double pitch = launchPitch(x1, y1, z1, x2, y2, z2, a, time);
        if (!Double.isFinite(pitch) || pitch < minPitch || pitch > maxPitch) {
            return -1;
        }
        return time;
    }

    /**
     * Overload of
     * {@link #flightTime(double, double, double, double, double, double, double, double, boolean, double, double)}
     * accepting {@link Vec3d} positions
     */
    public static double flightTime(Vec3d startPos, Vec3d targetPos, double v, double a, boolean lowPath,
                                    double minPitch, double maxPitch) {
        return flightTime(startPos.x, startPos.y, startPos.z, targetPos.x, targetPos.y, targetPos.z, v, a, lowPath,
                minPitch, maxPitch);
    }

    /**
     * Computes the position at which an ideal projectile launched from the given
     * position crosses the horizontal plane at {@code targetY}. The coordinate
     * system uses the positive Y-axis as the vertical direction. Gravity acts in
     * the negative Y direction with magnitude {@code a}. Air resistance, the
     * Earth's curvature, the Earth's rotation and General Relativity are ignored
     * (for now 😈). The launch direction is
     * {@code (sin(yaw) * cos(pitch), sin(pitch), -cos(yaw) * cos(pitch))}, matching
     * {@code MetaTileEntityArtillery.getMuzzleDirection()}. If the specified height
     * cannot be reached, this method returns {@code null}.
     * <p>
     * A fixed launch direction produces a single trajectory that can cross the
     * plane at most twice: once while ascending and once while descending. If
     * {@code lowPath} is {@code true}, the earlier of the crossings that lie in the
     * future is used. Otherwise, the later crossing is used. When the plane is at
     * or below the launch height only the descending crossing lies in the future,
     * so both options return it.
     *
     * @param x
     *                the launch X coordinate
     * @param y
     *                the launch Y coordinate
     * @param z
     *                the launch Z coordinate
     * @param yaw
     *                the world-space yaw of the launch direction, in degrees
     * @param pitch
     *                the elevation of the launch direction, in degrees, positive
     *                looking up
     * @param v
     *                the launch speed in m/s
     * @param a
     *                the magnitude of gravitational acceleration in m*s^-2 (must be
     *                positive)
     * @param targetY
     *                the Y coordinate of the horizontal plane to intersect
     * @param lowPath
     *                {@code true} for the earlier (lower, ascending) crossing,
     *                {@code false} for the later (higher, descending) crossing
     * @return the hit position, or {@code null} if the plane cannot be reached
     */
    public static @Nullable Vec3d hitPositionAtY(double x, double y, double z, double yaw, double pitch, double v,
                                                 double a,
                                                 double targetY, boolean lowPath) {
        double time = crossingTime(y, pitch, v, a, targetY, lowPath);
        if (time < 0) {
            return null;
        }
        Vec3d direction = directionFromYawPitch(yaw, pitch);
        return new Vec3d(x + direction.x * v * time, targetY, z + direction.z * v * time);
    }

    /**
     * Computes the position at which an ideal projectile launched from
     * {@code gunPos} crosses the horizontal plane at {@code targetY}. See
     * {@link #hitPositionAtY(double, double, double, double, double, double, double, double, boolean)}
     * for the coordinate and trajectory conventions.
     *
     * @param gunPos
     *                the launch position
     * @param yaw
     *                the world-space yaw of the launch direction, in degrees
     * @param pitch
     *                the elevation of the launch direction, in degrees, positive
     *                looking up
     * @param v
     *                the launch speed in m/s
     * @param a
     *                the magnitude of gravitational acceleration in m*s^-2 (must be
     *                positive)
     * @param targetY
     *                the Y coordinate of the horizontal plane to intersect
     * @param lowPath
     *                {@code true} for the earlier (lower, ascending) crossing,
     *                {@code false} for the later (higher, descending) crossing
     * @return the hit position, or {@code null} if the plane cannot be reached
     */
    public static @Nullable Vec3d hitPositionAtY(@NonNull Vec3d gunPos, double yaw, double pitch, double v, double a,
                                                 double targetY,
                                                 boolean lowPath) {
        return hitPositionAtY(gunPos.x, gunPos.y, gunPos.z, yaw, pitch, v, a, targetY, lowPath);
    }

    /**
     * Computes the velocity vector of an ideal projectile when it crosses the
     * horizontal plane at {@code targetY}. The coordinate and trajectory
     * conventions are the same as for
     * {@link #hitPositionAtY(double, double, double, double, double, double, double, double, boolean)}.
     * If the specified height cannot be reached, this method returns {@code null}.
     *
     * @param x
     *                the launch X coordinate
     * @param y
     *                the launch Y coordinate
     * @param z
     *                the launch Z coordinate
     * @param yaw
     *                the world-space yaw of the launch direction, in degrees
     * @param pitch
     *                the elevation of the launch direction, in degrees, positive
     *                looking up
     * @param v
     *                the launch speed in m/s
     * @param a
     *                the magnitude of gravitational acceleration in m*s^-2 (must be
     *                positive)
     * @param targetY
     *                the Y coordinate of the horizontal plane to intersect
     * @param lowPath
     *                {@code true} for the earlier (lower, ascending) crossing,
     *                {@code false} for the later (higher, descending) crossing
     * @return the velocity vector at the crossing, or {@code null} if the plane
     *         cannot be reached
     */
    public static @Nullable Vec3d impactVelocityAtY(double x, double y, double z, double yaw, double pitch, double v,
                                                    double a,
                                                    double targetY, boolean lowPath) {
        double time = crossingTime(y, pitch, v, a, targetY, lowPath);
        if (time < 0) {
            return null;
        }
        Vec3d direction = directionFromYawPitch(yaw, pitch);
        return new Vec3d(direction.x * v, direction.y * v - a * time, direction.z * v);
    }

    /**
     * Computes the velocity vector of an ideal projectile launched from
     * {@code gunPos} when it crosses the horizontal plane at {@code targetY}. See
     * {@link #impactVelocityAtY(double, double, double, double, double, double, double, double, boolean)}
     * for the coordinate and trajectory conventions.
     *
     * @param gunPos
     *                the launch position
     * @param yaw
     *                the world-space yaw of the launch direction, in degrees
     * @param pitch
     *                the elevation of the launch direction, in degrees, positive
     *                looking up
     * @param v
     *                the launch speed in m/s
     * @param a
     *                the magnitude of gravitational acceleration in m*s^-2 (must be
     *                positive)
     * @param targetY
     *                the Y coordinate of the horizontal plane to intersect
     * @param lowPath
     *                {@code true} for the earlier (lower, ascending) crossing,
     *                {@code false} for the later (higher, descending) crossing
     * @return the velocity vector at the crossing, or {@code null} if the plane
     *         cannot be reached
     */
    public static @Nullable Vec3d impactVelocityAtY(@NonNull Vec3d gunPos, double yaw, double pitch, double v, double a,
                                                    double targetY,
                                                    boolean lowPath) {
        return impactVelocityAtY(gunPos.x, gunPos.y, gunPos.z, yaw, pitch, v, a, targetY, lowPath);
    }

    /**
     * Computes the time at which an ideal projectile launched from height {@code y}
     * with the given {@code pitch} crosses the horizontal plane at {@code targetY}.
     * This is the time at which the vertical component of the trajectory satisfies
     * {@code y + v * sin(pitch) * t - a * t^2 / 2 == targetY}.
     * <p>
     * This differs from {@link #flightTime(double, double, double, double, double, double, double, double, boolean)}:
     * {@code flightTime} selects between the two launch angles that reach a known
     * target point, whereas this method solves for the crossing time of a single
     * trajectory whose launch angle is already fixed. Using {@code flightTime} here
     * would be circular, since the horizontal position of the crossing is only
     * known once the crossing time is known.
     *
     * @param y
     *                the launch Y coordinate
     * @param pitch
     *                the elevation of the launch direction, in degrees, positive
     *                looking up
     * @param v
     *                the launch speed in m/s
     * @param a
     *                the magnitude of gravitational acceleration in m*s^-2 (must be
     *                positive)
     * @param targetY
     *                the Y coordinate of the horizontal plane to intersect
     * @param lowPath
     *                {@code true} for the earlier crossing that lies in the future,
     *                {@code false} for the later one
     * @return the flight time in seconds, or {@code -1} if the plane cannot
     *         be reached in the future
     */
    private static double crossingTime(double y, double pitch, double v, double a, double targetY, boolean lowPath) {
        if (v < 0 || a <= 0) {
            return -1;
        }
        double verticalVelocity = Math.sin(Math.toRadians(pitch)) * v;
        double discriminant = verticalVelocity * verticalVelocity - 2 * a * (targetY - y);
        if (discriminant < 0) {
            // The trajectory never reaches the requested height
            return -1;
        }
        double root = sqrt(discriminant);
        double earlierCrossing = (verticalVelocity - root) / a;
        double laterCrossing = (verticalVelocity + root) / a;
        if (laterCrossing < 0) {
            // Both crossings happen before the projectile is launched
            return -1;
        }
        if (earlierCrossing < 0) {
            // The plane is below the launch height so only the descending crossing remains
            return laterCrossing;
        }
        return lowPath ? earlierCrossing : laterCrossing;
    }

    /**
     * Builds the unit direction vector of a launch, using the same convention as
     * {@code MetaTileEntityArtillery.getMuzzleDirection()}.
     *
     * @param yaw
     *              the world-space yaw of the launch direction, in degrees
     * @param pitch
     *              the elevation of the launch direction, in degrees, positive
     *              looking up
     * @return the unit direction vector
     */
    @NotNull private static Vec3d directionFromYawPitch(double yaw, double pitch) {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3d(
                Math.sin(yawRad) * cosPitch,
                Math.sin(pitchRad),
                -Math.cos(yawRad) * cosPitch);
    }

    // Atmospheric drag calculations for near-surface projectiles

    /**
     * Calculates the Mach number of a projectile near the surface of a planet.
     * @param planetoid
     * @param speed
     * @return
     */
    private static double surfaceMachNumber(Planetoid planetoid, double speed) {
        return speed / planetoid.getSurfaceSpeedOfSound()
    }

    /**
     * Calculates the Reynold number of a projectile near the surface of a planet
     * @param planetoid
     * @param speed
     * @param characteristicLength
     * @return
     */
    private static double surfaceReynoldsNumber(Planetoid planetoid, double speed, double characteristicLength, ) {
        return planetoid.getSurfaceAirDensity() * speed * characteristicLength / planetoid.getSurfaceViscosity()
    }

    
}
