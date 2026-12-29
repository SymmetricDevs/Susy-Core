package supersymmetry.api.warfare.sensors;

/**
 * Determines whether an object with a given signature is visible to a sensor on a specific
 * detection channel.
 * <p>
 * Rules are registered per {@link DetectionChannel} so that new detection physics can be added
 * without changing the simulation scan engine. Implementations must be side-effect free and fast
 * because the simulation calls them for every candidate object during a scan.
 */
@FunctionalInterface
public interface DetectionRule {

    /**
     * Default threshold rule: the sensor must be active on the channel, the object must have a
     * positive signature and the squared distance must not exceed the squared channel range.
     * Non-finite or negative inputs are treated as non-detections.
     */
    DetectionRule DEFAULT = (distanceSq, maxRange, sensitivity, signature) -> {
        if (!(signature > 0.0F) || !Float.isFinite(signature)) {
            return false;
        }
        if (!(sensitivity > 0.0F) || !Float.isFinite(sensitivity)) {
            return false;
        }
        if (!(maxRange > 0.0D) || !Double.isFinite(maxRange)) {
            return false;
        }
        if (!(distanceSq >= 0.0D) || !Double.isFinite(distanceSq)) {
            return false;
        }
        return distanceSq <= maxRange * maxRange;
    };

    /**
     * Tests whether a sensor detects an object on this channel.
     *
     * @param distanceSq
     *                    squared distance between sensor and object, in squared blocks
     * @param maxRange
     *                    sensor's configured range for this channel, in blocks
     * @param sensitivity
     *                    sensor's sensitivity for this channel
     * @param signature
     *                    object's cross-section/signature for this channel
     * @return {@code true} if the object is detected
     */
    boolean isDetected(double distanceSq, double maxRange, float sensitivity, float signature);
}
