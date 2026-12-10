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
    /** Magnitude of the gravitational acceleration, in metres per second squared. */
    protected double g;
    /** Global simulation time, in ticks, at which {@link #initialPos} and {@link #initialVel} hold. */
    protected long startTime;

    /** Cached gravitational acceleration vector {@code (0, -g, 0)}, in metres per second squared. */
    private Vec3d gravity;
    /** Cached half of {@link #gravity}, used for the quadratic term of the position. */
    private Vec3d halfGravity;

    /**
     * Creates a trajectory whose initial state is assumed to hold at global simulation time zero.
     * <p>
     * This is a convenience overload of
     * {@link #TrajectoryBallistic(Vec3d, Vec3d, double, long)} for trajectories that are queried
     * with a time relative to their launch instead of an absolute global time.
     *
     * @param initialPos
     *            the launch position, in metres
     * @param initialVel
     *            the launch velocity, in metres per second
     * @param g
     *            the magnitude of the gravitational acceleration, in metres per second squared;
     *            only its absolute value is used
     */
    public TrajectoryBallistic(Vec3d initialPos, Vec3d initialVel, double g) {
        this(initialPos, initialVel, g, 0L);
    }

    /**
     * Creates a trajectory from the projectile state at a given global simulation time.
     * <p>
     * The gravitational acceleration vector and the constant factors needed to evaluate the
     * trajectory are computed and cached immediately, so that {@link #getPosAtTime(long)} and
     * {@link #getVelocityAtTime(long)} only need to evaluate a quadratic and a linear expression.
     *
     * @param initialPos
     *            the position of the projectile at {@code startTime}, in metres
     * @param initialVel
     *            the velocity of the projectile at {@code startTime}, in metres per second
     * @param g
     *            the magnitude of the gravitational acceleration, in metres per second squared;
     *            only its absolute value is used
     * @param startTime
     *            the global simulation time at which {@code initialPos} and {@code initialVel}
     *            hold, in ticks (twentieths of a second)
     */
    public TrajectoryBallistic(Vec3d initialPos, Vec3d initialVel, double g, long startTime) {
        this.initialPos = initialPos;
        this.initialVel = initialVel;
        this.g = Math.abs(g);
        this.startTime = startTime;
        cacheParameters();
    }

    /**
     * Computes and caches the parameters derived from the initial state. This is called whenever
     * the initial state changes, i.e. from the constructor and from {@link #deserializeNBT}.
     */
    private void cacheParameters() {
        this.gravity = new Vec3d(0.0, -g, 0.0);
        this.halfGravity = gravity.scale(0.5);
    }

    /**
     * Converts a global simulation time to the number of seconds elapsed since {@link #startTime}.
     *
     * @param time
     *            the global simulation time, in ticks (twentieths of a second)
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
     *            the global simulation time, in ticks (twentieths of a second)
     * @return the position in metres, with the X and Z axes horizontal and positive Y upwards
     */
    @Override
    public Vec3d getPosAtTime(long time) {
        double t = elapsedSeconds(time);
        // p(t) = p0 + v0 * t + 0.5 * a * t^2
        return initialPos.add(initialVel.scale(t)).add(halfGravity.scale(t * t));
    }

    /**
     * Returns the velocity of the projectile at the given moment by evaluating the ballistic
     * trajectory analytically.
     *
     * @param time
     *            the global simulation time, in ticks (twentieths of a second)
     * @return the velocity in metres per second, with the X and Z axes horizontal and positive Y
     *         upwards
     */
    @Override
    public Vec3d getVelocityAtTime(long time) {
        double t = elapsedSeconds(time);
        // v(t) = v0 + a * t
        return initialVel.add(gravity.scale(t));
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
    public NBTTagCompound serializeNBT() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setDouble("initialPosX", initialPos.x);
        nbt.setDouble("initialPosY", initialPos.y);
        nbt.setDouble("initialPosZ", initialPos.z);
        nbt.setDouble("initialVelX", initialVel.x);
        nbt.setDouble("initialVelY", initialVel.y);
        nbt.setDouble("initialVelZ", initialVel.z);
        nbt.setDouble("gravity", g);
        nbt.setLong("startTime", startTime);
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
    public void deserializeNBT(NBTTagCompound nbt) {
        this.initialPos = new Vec3d(
                nbt.getDouble("initialPosX"),
                nbt.getDouble("initialPosY"),
                nbt.getDouble("initialPosZ"));
        this.initialVel = new Vec3d(
                nbt.getDouble("initialVelX"),
                nbt.getDouble("initialVelY"),
                nbt.getDouble("initialVelZ"));
        this.g = Math.abs(nbt.getDouble("gravity"));
        this.startTime = nbt.getLong("startTime");
        cacheParameters();
    }
}
