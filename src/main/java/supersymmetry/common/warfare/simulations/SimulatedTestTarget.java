package supersymmetry.common.warfare.simulations;

import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;

import supersymmetry.Supersymmetry;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.api.warfare.sensors.DetectionSignature;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.api.warfare.simulation.SimulatedObject;
import supersymmetry.api.warfare.simulation.trajectory.ITrajectory;

/**
 * Debug/test simulated object with a configurable detection signature, optional linear motion
 * and lifetime. Used by the {@code /susywarfare} inspection commands to verify signatures,
 * scanning and persistence before real sensor/weapon implementations exist.
 */
public class SimulatedTestTarget extends SimulatedObject {

    public static final String TYPE = Supersymmetry.MODID + ":test_target";

    private static final String NBT_VELOCITY_X = "velocityX";
    private static final String NBT_VELOCITY_Y = "velocityY";
    private static final String NBT_VELOCITY_Z = "velocityZ";
    private static final String NBT_SPAWN_TIME = "spawnTime";
    private static final String NBT_LIFETIME = "lifetimeTicks";

    private DetectionSignature creationSignature = DetectionSignature.empty();
    private Vec3d velocity = Vec3d.ZERO;
    private long spawnTime;
    private long lifetimeTicks;

    /**
     * Constructor used by {@link supersymmetry.api.warfare.simulation.SimulatedObjectFactory}
     * when loading from NBT. Concrete fields are restored by {@link #readFromNBT(NBTTagCompound)}.
     */
    public SimulatedTestTarget(NBTTagCompound nbt) {
        super(nbt);
    }

    /**
     * Creates a new test target.
     *
     * @param position
     *                      initial position in blocks
     * @param signature
     *                      detection signature, may be empty
     * @param velocity
     *                      constant velocity in blocks per second, may be zero
     * @param lifetimeTicks
     *                      lifetime in ticks; zero or negative means it persists until removed
     */
    public SimulatedTestTarget(Vec3d position, DetectionSignature signature, Vec3d velocity,
                               long lifetimeTicks) {
        super(Ownership.NONE, Objects.requireNonNull(position, "position"));
        this.creationSignature = signature == null ? DetectionSignature.empty() : signature;
        this.velocity = velocity == null ? Vec3d.ZERO : velocity;
        this.spawnTime = GlobalClock.getTime();
        this.lifetimeTicks = Math.max(0L, lifetimeTicks);
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public void onCreation() {
        setDetectionSignature(creationSignature);
    }

    /**
     * Returns the constant velocity in blocks per second.
     */
    public Vec3d getVelocity() {
        return velocity;
    }

    /**
     * Returns the global simulation tick at which this target was spawned.
     */
    public long getSpawnTime() {
        return spawnTime;
    }

    /**
     * Returns the configured lifetime in ticks, or zero when persistent.
     */
    public long getLifetimeTicks() {
        return lifetimeTicks;
    }

    @Override
    public Vec3d getPos(long time) {
        if (velocity.x == 0.0D && velocity.y == 0.0D && velocity.z == 0.0D) {
            return position;
        }
        double elapsedSeconds = (time - spawnTime) * ITrajectory.SECONDS_PER_TICK;
        return position.add(velocity.scale(elapsedSeconds));
    }

    @Override
    public boolean shouldStayActive() {
        return lifetimeTicks <= 0L || GlobalClock.getTime() - spawnTime < lifetimeTicks;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        velocity = new Vec3d(
                nbt.getDouble(NBT_VELOCITY_X),
                nbt.getDouble(NBT_VELOCITY_Y),
                nbt.getDouble(NBT_VELOCITY_Z));
        spawnTime = nbt.getLong(NBT_SPAWN_TIME);
        lifetimeTicks = Math.max(0L, nbt.getLong(NBT_LIFETIME));
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);
        nbt.setDouble(NBT_VELOCITY_X, velocity.x);
        nbt.setDouble(NBT_VELOCITY_Y, velocity.y);
        nbt.setDouble(NBT_VELOCITY_Z, velocity.z);
        nbt.setLong(NBT_SPAWN_TIME, spawnTime);
        nbt.setLong(NBT_LIFETIME, lifetimeTicks);
        return nbt;
    }
}
