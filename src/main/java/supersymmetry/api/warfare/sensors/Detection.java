package supersymmetry.api.warfare.sensors;

import java.util.Objects;

import net.minecraft.util.math.Vec3d;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.warfare.simulation.SimulatedObject;
import supersymmetry.api.warfare.simulation.trajectory.ITrajectory;

/**
 * One object detected by a sensor during a scan.
 * <p>
 * Instances are immutable snapshots of the object, the channel that detected it and the object's
 * position at scan time. A lost-contact delta may still reference a detection whose object has
 * since been removed, so consumers should treat the stored position/timestamp as authoritative.
 */
public final class Detection {

    private final SimulatedObject object;
    private final long objectId;
    private final DetectionChannel channel;
    private final float signature;
    private final Vec3d position;
    private final long timestamp;

    /**
     * Creates a detection snapshot. Intended to be called by the simulation scan engine.
     */
    public Detection(SimulatedObject object, DetectionChannel channel, float signature,
                     Vec3d position, long timestamp) {
        this.object = Objects.requireNonNull(object, "object");
        this.objectId = object.getID();
        this.channel = Objects.requireNonNull(channel, "channel");
        this.signature = signature;
        this.position = Objects.requireNonNull(position, "position");
        this.timestamp = timestamp;
    }

    /**
     * Returns the detected simulated object.
     */
    public SimulatedObject getObject() {
        return object;
    }

    /**
     * Returns the ID of the detected object at scan time.
     */
    public long getObjectId() {
        return objectId;
    }

    /**
     * Returns the channel that detected the object.
     */
    public DetectionChannel getChannel() {
        return channel;
    }

    /**
     * Returns the object's signature value on the detecting channel.
     */
    public float getSignature() {
        return signature;
    }

    /**
     * Returns the object's position at scan time.
     */
    public Vec3d getPosition() {
        return position;
    }

    /**
     * Returns the global simulation tick of the scan that produced this detection.
     */
    public long getTimestamp() {
        return timestamp;
    }

    /**
     * Returns the detected object's trajectory, if it exposes one.
     */
    public @Nullable ITrajectory getTrajectory() {
        if (object instanceof ITrajectoryProvider provider) {
            return provider.getTrajectory();
        }
        return null;
    }

    @Override
    public String toString() {
        return "#" + objectId + "[" + channel.getId() + "=" + signature + "]@" + position;
    }
}
