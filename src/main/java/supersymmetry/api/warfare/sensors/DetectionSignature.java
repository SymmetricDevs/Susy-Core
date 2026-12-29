package supersymmetry.api.warfare.sensors;

import java.util.Arrays;
import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

/**
 * Immutable set of detection signatures (cross-sections) for one simulated object.
 * <p>
 * Values are stored in a dense array indexed by {@link DetectionChannel#getNumericId()} with a
 * bitmask of non-zero channels. This keeps scan inner loops free of maps and lets the scan engine
 * reject incompatible objects with a single mask test. Non-positive, NaN or infinite values are
 * normalized to zero (not detectable on that channel).
 */
public final class DetectionSignature {

    private static final String NBT_CHANNEL = "channel";
    private static final String NBT_SIGNATURE = "signature";
    private static final DetectionSignature EMPTY = new DetectionSignature(new float[0], 0L);

    private final float[] values;
    private final long mask;

    private DetectionSignature(float[] values, long mask) {
        this.values = values;
        this.mask = mask;
    }

    /**
     * Returns a shared empty signature.
     */
    public static DetectionSignature empty() {
        return EMPTY;
    }

    /**
     * Creates a signature containing a single channel value.
     */
    public static DetectionSignature of(DetectionChannel channel, float signature) {
        return builder().set(channel, signature).build();
    }

    /**
     * Creates a builder for a new signature.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the signature value for a channel, or zero if the channel is absent or not present in
     * this signature's array.
     */
    public float get(DetectionChannel channel) {
        Objects.requireNonNull(channel, "channel");
        return getByNumericId(channel.getNumericId());
    }

    /**
     * Returns the signature value for a dense numeric channel id, or zero if out of bounds.
     */
    public float getByNumericId(int channelId) {
        if (channelId < 0 || channelId >= values.length) {
            return 0.0F;
        }
        return values[channelId];
    }

    /**
     * Returns a bitmask with bit {@code n} set when channel {@code n} has a positive signature.
     */
    public long getMask() {
        return mask;
    }

    /**
     * Returns whether this signature has no detectable channels.
     */
    public boolean isEmpty() {
        return mask == 0L;
    }

    /**
     * Writes this signature to a parent compound tag as a list of channel-id/signature entries.
     * Only active (positive) channels are written.
     *
     * @param parent
     *               compound tag to write into
     * @param key
     *               key under which to store the list
     */
    public void writeToNBT(NBTTagCompound parent, String key) {
        Objects.requireNonNull(parent, "parent");
        if (mask == 0L) {
            parent.removeTag(key);
            return;
        }
        NBTTagList list = new NBTTagList();
        for (int numericId = 0; numericId < values.length; numericId++) {
            float value = values[numericId];
            if (!(value > 0.0F)) {
                continue;
            }
            DetectionChannel channel = DetectionChannelRegistry.getByNumericId(numericId);
            if (channel == null) {
                continue;
            }
            NBTTagCompound entry = new NBTTagCompound();
            entry.setString(NBT_CHANNEL, channel.getId().toString());
            entry.setFloat(NBT_SIGNATURE, value);
            list.appendTag(entry);
        }
        parent.setTag(key, list);
    }

    /**
     * Reads a signature previously written by {@link #writeToNBT(NBTTagCompound, String)}.
     * Missing, malformed or unknown channel entries are ignored.
     *
     * @param parent
     *               compound tag to read from
     * @param key
     *               key holding the list
     * @return the decoded signature, never null
     */
    public static DetectionSignature readFromNBT(NBTTagCompound parent, String key) {
        if (parent == null || !parent.hasKey(key, Constants.NBT.TAG_LIST)) {
            return EMPTY;
        }
        NBTTagList list = parent.getTagList(key, Constants.NBT.TAG_COMPOUND);
        if (list.tagCount() == 0) {
            return EMPTY;
        }
        Builder builder = builder();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            if (!entry.hasKey(NBT_CHANNEL, Constants.NBT.TAG_STRING) ||
                    !entry.hasKey(NBT_SIGNATURE, Constants.NBT.TAG_FLOAT)) {
                continue;
            }
            DetectionChannel channel = resolveChannel(entry.getString(NBT_CHANNEL));
            if (channel == null) {
                continue;
            }
            builder.set(channel, entry.getFloat(NBT_SIGNATURE));
        }
        return builder.build();
    }

    private static @Nullable DetectionChannel resolveChannel(String rawId) {
        try {
            return DetectionChannelRegistry.get(new ResourceLocation(rawId));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Builder for {@link DetectionSignature}. Reusing a builder is discouraged; create a fresh
     * one per signature.
     */
    public static final class Builder {

        private float[] values = new float[0];

        private Builder() {}

        private void ensureCapacity(int channelId) {
            int required = channelId + 1;
            if (required > values.length) {
                values = Arrays.copyOf(values, required);
            }
        }

        /**
         * Sets a channel's signature value. Non-positive, non-finite or out-of-range values clear
         * the channel.
         */
        public Builder set(DetectionChannel channel, float signature) {
            Objects.requireNonNull(channel, "channel");
            int numericId = channel.getNumericId();
            float normalized = Float.isFinite(signature) && signature > 0.0F ? signature : 0.0F;
            if (normalized == 0.0F) {
                if (numericId < values.length) {
                    values[numericId] = 0.0F;
                }
                return this;
            }
            ensureCapacity(numericId);
            values[numericId] = normalized;
            return this;
        }

        /**
         * Builds a compact immutable signature snapshot sized to its highest active channel.
         */
        public DetectionSignature build() {
            long mask = 0L;
            int length = 0;
            for (int i = 0; i < values.length; i++) {
                if (values[i] > 0.0F) {
                    mask |= 1L << i;
                    length = i + 1;
                }
            }
            if (mask == 0L) {
                return EMPTY;
            }
            return new DetectionSignature(Arrays.copyOf(values, length), mask);
        }
    }
}
