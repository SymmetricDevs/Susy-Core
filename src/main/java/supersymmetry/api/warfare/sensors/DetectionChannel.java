package supersymmetry.api.warfare.sensors;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;

/**
 * A registered way in which an object can be detected and a sensor can observe.
 * <p>
 * Channels are the shared vocabulary between sensor profiles and object signatures. Each channel
 * has a stable {@link ResourceLocation} id and a dense numeric id assigned by
 * {@link DetectionChannelRegistry} for compact signature storage and fast mask checks.
 */
public final class DetectionChannel {

    private final ResourceLocation id;
    private final int numericId;
    private final DetectionRule detectionRule;

    DetectionChannel(ResourceLocation id, int numericId, DetectionRule detectionRule) {
        this.id = Objects.requireNonNull(id, "id");
        this.numericId = numericId;
        this.detectionRule = Objects.requireNonNull(detectionRule, "detectionRule");
    }

    /**
     * Returns the stable resource location identifying this channel.
     */
    public ResourceLocation getId() {
        return id;
    }

    /**
     * Returns the dense numeric id used by signature/profile masks.
     */
    public int getNumericId() {
        return numericId;
    }

    /**
     * Returns the rule deciding whether this channel detects an object.
     */
    public DetectionRule getDetectionRule() {
        return detectionRule;
    }

    /**
     * Convenience delegate to {@link DetectionRule#isDetected(double, double, float, float)}.
     */
    public boolean isDetected(double distanceSq, double maxRange, float sensitivity, float signature) {
        return detectionRule.isDetected(distanceSq, maxRange, sensitivity, signature);
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
