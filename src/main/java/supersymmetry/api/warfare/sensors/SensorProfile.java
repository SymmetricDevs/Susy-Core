package supersymmetry.api.warfare.sensors;

import java.util.Arrays;
import java.util.Objects;

/**
 * Immutable per-sensor detection profile describing which channels a sensor observes, the range
 * for each channel and an optional sensitivity multiplier.
 * <p>
 * Ranges are stored in dense arrays indexed by {@link DetectionChannel#getNumericId()} with a
 * bitmask of enabled channels so the simulation can quickly intersect a sensor profile with an
 * object's {@link DetectionSignature}. A channel is enabled only when its range is positive and
 * finite and its sensitivity is positive and finite (sensitivity defaults to {@code 1}).
 */
public final class SensorProfile {

    private static final SensorProfile EMPTY = new SensorProfile(new double[0], new float[0], 0L);

    private final double[] ranges;
    private final float[] sensitivities;
    private final long mask;

    private SensorProfile(double[] ranges, float[] sensitivities, long mask) {
        this.ranges = ranges;
        this.sensitivities = sensitivities;
        this.mask = mask;
    }

    /**
     * Returns a shared empty profile.
     */
    public static SensorProfile empty() {
        return EMPTY;
    }

    /**
     * Creates a builder for a new sensor profile.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the configured range for a channel, or zero when the channel is disabled.
     */
    public double getRange(DetectionChannel channel) {
        Objects.requireNonNull(channel, "channel");
        return getRangeByNumericId(channel.getNumericId());
    }

    /**
     * Returns the configured range for a dense numeric channel id, or zero when disabled/out of
     * bounds.
     */
    public double getRangeByNumericId(int channelId) {
        if (channelId < 0 || channelId >= ranges.length) {
            return 0.0D;
        }
        return (mask & (1L << channelId)) == 0L ? 0.0D : ranges[channelId];
    }

    /**
     * Returns the configured sensitivity for a channel, or zero when the channel is disabled.
     */
    public float getSensitivity(DetectionChannel channel) {
        Objects.requireNonNull(channel, "channel");
        return getSensitivityByNumericId(channel.getNumericId());
    }

    /**
     * Returns the configured sensitivity for a dense numeric channel id, or zero when
     * disabled/out of bounds.
     */
    public float getSensitivityByNumericId(int channelId) {
        if (channelId < 0 || channelId >= sensitivities.length) {
            return 0.0F;
        }
        return (mask & (1L << channelId)) == 0L ? 0.0F : sensitivities[channelId];
    }

    /**
     * Returns a bitmask with bit {@code n} set when channel {@code n} is enabled.
     */
    public long getMask() {
        return mask;
    }

    /**
     * Returns whether this profile has no enabled channels.
     */
    public boolean isEmpty() {
        return mask == 0L;
    }

    /**
     * Builder for {@link SensorProfile}. Create a fresh builder per profile.
     */
    public static final class Builder {

        private double[] ranges = new double[0];
        private float[] sensitivities = new float[0];

        private Builder() {}

        private void ensureCapacity(int channelId) {
            int required = channelId + 1;
            if (required > ranges.length) {
                ranges = Arrays.copyOf(ranges, required);
                sensitivities = Arrays.copyOf(sensitivities, required);
            }
        }

        /**
         * Enables a channel with the given range and default sensitivity {@code 1}.
         */
        public Builder withChannel(DetectionChannel channel, double range) {
            return withChannel(channel, range, 1.0F);
        }

        /**
         * Enables a channel with the given range and sensitivity. Non-positive or non-finite
         * values disable the channel.
         */
        public Builder withChannel(DetectionChannel channel, double range, float sensitivity) {
            Objects.requireNonNull(channel, "channel");
            int numericId = channel.getNumericId();
            boolean enabled = range > 0.0D && Double.isFinite(range) &&
                    sensitivity > 0.0F && Float.isFinite(sensitivity);
            if (!enabled) {
                if (numericId < ranges.length) {
                    ranges[numericId] = 0.0D;
                    sensitivities[numericId] = 0.0F;
                }
                return this;
            }
            ensureCapacity(numericId);
            ranges[numericId] = range;
            sensitivities[numericId] = sensitivity;
            return this;
        }

        /**
         * Builds a compact immutable profile snapshot sized to its highest enabled channel.
         */
        public SensorProfile build() {
            long mask = 0L;
            int length = 0;
            for (int i = 0; i < ranges.length; i++) {
                if (ranges[i] > 0.0D && sensitivities[i] > 0.0F) {
                    mask |= 1L << i;
                    length = i + 1;
                }
            }
            if (mask == 0L) {
                return EMPTY;
            }
            return new SensorProfile(Arrays.copyOf(ranges, length),
                    Arrays.copyOf(sensitivities, length), mask);
        }
    }
}
