package supersymmetry.common.warfare.simulations.trajectories;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;

import supersymmetry.api.warfare.simulation.trajectory.ITrajectory;

/**
 * Describes the ideal ballistic trajectory of a projectile moving under a constant gravitational
 * acceleration, ignoring air resistance, planetary curvature and planetary rotation.
 * <p>
 * The trajectory is stored as the initial state of the projectile (position and velocity) plus the
 * time at which that state holds. The position and velocity at any other time are then obtained
 * analytically:
 *
 * <pre>
 * p(t) = p<sub>0</sub> + v<sub>0</sub> * t + 0.5 * a * t<sup>2</sup>
 * v(t) = v<sub>0</sub> + a * t
 * </pre>
 *
 * where {@code a = (0, -g, 0)} is the cached gravitational acceleration vector.
 * <p>
 * Coordinates follow the Minecraft convention, which is also the convention used by
 * {@link supersymmetry.api.util.BallisticsMathHelper}: the X and Z axes span the horizontal plane
 * and the positive Y axis points upwards, so gravity acts along the negative Y axis. Distances are
 * expressed in metres (one Minecraft block equals one metre), velocities in metres per second and
 * accelerations in metres per second squared.
 * <p>
 * All time values accepted by this class (the {@code startTime} constructor argument and the
 * {@code time} arguments of {@link #getPosAtTime(long)} and {@link #getVelocityAtTime(long)}) are
 * expressed in twentieths of a second, i.e. in server ticks. They are converted to seconds
 * internally.
 */
public class TrajectoryBallistic implements ITrajectory {

    private static final double TICKS_PER_SECOND = 20.0;
    private static final double SECONDS_PER_TICK = 1.0 / TICKS_PER_SECOND;
    /** Position of the projectile, in metres, at {@link #startTime}. */
    protected Vec3d initialPos;
    /** Velocity of the projectile, in metres per second, at {@link #startTime}. */
    protected Vec3d initialVel;
    /** Position of the projectile, in metres, at {@link #endTime}. */
    protected Vec3d finalPos;
    /** Velocity of the projectile, in metres per second, at {@link #endTime}. */
    protected Vec3d finalVel;
    /** Magnitude of the gravitational acceleration, in metres per second squared. */
    protected double g;
    /** Global simulation time, in ticks, at which {@link #initialPos} and {@link #initialVel} hold. */
    protected long startTime;
    /** Global simulation time, in ticks, at which {@link #finalPos} and {@link #finalVel} hold. */
    protected long endTime;

    /** Cached gravitational acceleration vector {@code (0, -g, 0)}, in metres per second squared. */
    private Vec3d gravity;

    /**
     * Creates a trajectory from the projectile state at a given global simulation time.
     * <p>
     * The gravitational acceleration vector and the constant factors needed to evaluate the
     * trajectory are computed and cached immediately, so that {@link #getPosAtTime(long)} and
     * {@link #getVelocityAtTime(long)} only need to evaluate a quadratic and a linear expression.
     *
     * @param initialPos
     *                   the position of the projectile at {@code startTime}, in metres
     * @param initialVel
     *                   the velocity of the projectile at {@code startTime}, in metres per second
     * @param finalPos
     *                   the position of the projectile at {@code endTime}, in metres
     * @param finalVel
     *                   the velocity of the projectile at {@code endTime}, in metres per second
     * @param g
     *                   the magnitude of the gravitational acceleration, in metres per second squared;
     *                   only its absolute value is used
     * @param startTime
     *                   the global simulation time at which {@code initialPos} and {@code initialVel}
     *                   hold, in ticks (twentieths of a second)
     * @param endTime
     *                   the global simulation time at which {@code finalPos} and {@code finalVel}
     *                   hold, in ticks (twentieths of a second)
     */
    public TrajectoryBallistic(Vec3d initialPos, Vec3d initialVel, Vec3d finalPos, Vec3d finalVel, double g,
                               long startTime, long endTime) {
        this.initialPos = initialPos;
        this.initialVel = initialVel;
        this.finalPos = finalPos;
        this.finalVel = finalVel;
        this.g = Math.abs(g);
        this.startTime = startTime;
        this.endTime = endTime;
        cacheParameters();
    }

    /**
     * Computes and caches the parameters derived from the initial state. This is called whenever
     * the initial state changes, i.e. from the constructor and from {@link #deserializeNBT}.
     */
    private void cacheParameters() {
        this.gravity = new Vec3d(0.0, -g, 0.0);
    }

    /**
     * Converts a global simulation time to the number of seconds elapsed since {@link #startTime}.
     *
     * @param time
     *             the global simulation time, in ticks (twentieths of a second)
     * @return the elapsed time in seconds, which may be negative if {@code time} precedes the
     *         start of the trajectory
     */
    private double elapsedSeconds(long time) {
        return (time - startTime) * SECONDS_PER_TICK;
    }

    /**
     * Returns the position of the projectile at the given moment by evaluating the ballistic
     * trajectory analytically.
     *
     * @param time
     *             the global simulation time, in ticks (twentieths of a second)
     * @return the position in metres, with the X and Z axes horizontal and positive Y upwards
     */
    @Override
    public Vec3d getPosAtTime(long time) {
        double t = elapsedSeconds(time);
        // p(t) = p0 + v0 * t + 0.5 * a * t^2
        return initialPos.add(initialVel.scale(t)).add(gravity.scale(0.5 * t * t));
    }

    /**
     * Returns the velocity of the projectile at the given moment by evaluating the ballistic
     * trajectory analytically.
     *
     * @param time
     *             the global simulation time, in ticks (twentieths of a second)
     * @return the velocity in metres per second, with the X and Z axes horizontal and positive Y
     *         upwards
     */
    @Override
    public Vec3d getVelocityAtTime(long time) {
        double t = elapsedSeconds(time);
        // v(t) = v0 + a * t
        return initialVel.add(gravity.scale(t));
    }

    @Override
    public Vec3d getInitialPosition() {
        return this.initialPos;
    }

    @Override
    public Vec3d getInitialVelocity() {
        return this.initialVel;
    }

    @Override
    public Vec3d getFinalPosition() {
        return this.finalPos;
    }

    @Override
    public Vec3d getFinalVelocity() {
        return this.finalVel;
    }

    @Override
    public long getInitialTime() {
        return this.startTime;
    }

    @Override
    public long getFinalTime() {
        return this.endTime;
    }

    /**
     * A ballistic trajectory never repeats itself, so this always returns {@code false}.
     *
     * @return {@code false}
     */
    @Override
    public boolean loops() {
        return false;
    }

    /**
     * Serialises the cached parameters of the trajectory so that it can be reconstructed with
     * {@link #deserializeNBT(NBTTagCompound)}.
     *
     * @return a tag containing the initial position, initial velocity, gravity and start time
     */
    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setDouble("initialPosX", initialPos.x);
        nbt.setDouble("initialPosY", initialPos.y);
        nbt.setDouble("initialPosZ", initialPos.z);
        nbt.setDouble("initialVelX", initialVel.x);
        nbt.setDouble("initialVelY", initialVel.y);
        nbt.setDouble("initialVelZ", initialVel.z);
        nbt.setDouble("finalPosX", finalPos.x);
        nbt.setDouble("finalPosY", finalPos.y);
        nbt.setDouble("finalPosZ", finalPos.z);
        nbt.setDouble("finalVelX", finalVel.x);
        nbt.setDouble("finalVelY", finalVel.y);
        nbt.setDouble("finalVelZ", finalVel.z);
        nbt.setDouble("gravity", g);
        nbt.setLong("startTime", startTime);
        nbt.setLong("endTime", endTime);
        return nbt;
    }

    /**
     * Restores the trajectory from a tag produced by {@link #serializeNBT()} and recomputes the
     * cached parameters.
     *
     * @param nbt
     *            the tag containing the initial state of the trajectory
     */
    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        this.initialPos = new Vec3d(
                nbt.getDouble("initialPosX"),
                nbt.getDouble("initialPosY"),
                nbt.getDouble("initialPosZ"));
        this.initialVel = new Vec3d(
                nbt.getDouble("initialVelX"),
                nbt.getDouble("initialVelY"),
                nbt.getDouble("initialVelZ"));
        this.finalPos = new Vec3d(
                nbt.getDouble("finalPosX"),
                nbt.getDouble("finalPosY"),
                nbt.getDouble("finalPosZ"));
        this.finalVel = new Vec3d(
                nbt.getDouble("finalVelX"),
                nbt.getDouble("finalVelY"),
                nbt.getDouble("finalVelZ"));
        this.g = Math.abs(nbt.getDouble("gravity"));
        this.startTime = nbt.getLong("startTime");
        this.endTime = nbt.getLong("endTime");
        cacheParameters();
    }
}
