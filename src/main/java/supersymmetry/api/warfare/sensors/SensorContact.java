package supersymmetry.api.warfare.sensors;

import java.util.Objects;

import net.minecraft.util.math.Vec3d;

/**
 * Immutable server-side snapshot of one contact tracked by a sensor.
 * <p>
 * This base class carries the generic snapshot fields shared by every sensor type (object id,
 * detected channel, signature, position, timestamp and contact-delta status). Sensor machines
 * subclass it to add sensor-specific derived data without reimplementing contact tracking.
 * Contacts intentionally keep a snapshot rather than a live
 * {@link supersymmetry.api.warfare.simulation.SimulatedObject} reference: targets are resolved by
 * id through the owning simulation when needed.
 *
 * @param <C>
 *            concrete contact type used for covariant status copies
 */
public abstract class SensorContact<C extends SensorContact<C>> {

    /**
     * Contact-delta status relative to the previous scan of the owning tracker.
     */
    public enum Status {
        ACQUIRED,
        MAINTAINED,
        LOST
    }

    private final long objectId;
    private final DetectionChannel channel;
    private final float signature;
    private final Vec3d position;
    private final long timestamp;
    private final Status status;

    /**
     * Creates a contact snapshot from a scan detection.
     */
    protected SensorContact(Detection detection, Status status) {
        Objects.requireNonNull(detection, "detection");
        this.objectId = detection.getObjectId();
        this.channel = detection.getChannel();
        this.signature = detection.getSignature();
        this.position = detection.getPosition();
        this.timestamp = detection.getTimestamp();
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Creates a copy of another contact with a new status.
     */
    protected SensorContact(SensorContact<?> source, Status status) {
        Objects.requireNonNull(source, "source");
        this.objectId = source.objectId;
        this.channel = source.channel;
        this.signature = source.signature;
        this.position = source.position;
        this.timestamp = source.timestamp;
        this.status = Objects.requireNonNull(status, "status");
    }

    public long getObjectId() {
        return objectId;
    }

    public DetectionChannel getChannel() {
        return channel;
    }

    public float getSignature() {
        return signature;
    }

    public Vec3d getPosition() {
        return position;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public Status getStatus() {
        return status;
    }

    /**
     * Returns a copy of this contact with the given status while preserving subclass data.
     */
    protected abstract C withStatus(Status nextStatus);
}
