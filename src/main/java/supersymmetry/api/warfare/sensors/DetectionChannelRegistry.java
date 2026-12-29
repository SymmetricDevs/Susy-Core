package supersymmetry.api.warfare.sensors;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.SusyLog;
import supersymmetry.api.util.SuSyUtility;

/**
 * Registry of {@link DetectionChannel}s.
 * <p>
 * Built-in channels are registered when this class initializes and receive the first dense ids.
 * Additional channels can be registered during mod initialization before simulations are loaded;
 * registrations are append-only and duplicate ids are rejected. Dense ids are limited to 64 so
 * they fit in a single {@code long} mask used by {@link DetectionSignature} and
 * {@link SensorProfile}.
 */
public final class DetectionChannelRegistry {

    /** Maximum number of channels supported by the single-{@code long} channel mask. */
    public static final int MAX_CHANNELS = Long.SIZE;

    private static final Map<ResourceLocation, DetectionChannel> BY_ID = new HashMap<>();
    private static final ArrayList<DetectionChannel> BY_NUMERIC_ID = new ArrayList<>();

    /** Built-in radar channel. */
    public static final DetectionChannel RADAR;
    /** Built-in infrared channel. */
    public static final DetectionChannel IR;

    static {
        RADAR = registerInternal(SuSyUtility.susyId("radar"), DetectionRule.DEFAULT);
        IR = registerInternal(SuSyUtility.susyId("ir"), DetectionRule.DEFAULT);
    }

    private DetectionChannelRegistry() {}

    /**
     * Registers a new detection channel.
     *
     * @param id
     *             stable channel id
     * @param rule
     *             detection rule used by scans on this channel
     * @return the registered channel
     * @throws IllegalArgumentException
     *                                  if the id is already registered or the channel limit is
     *                                  exceeded
     */
    public static synchronized DetectionChannel register(ResourceLocation id, DetectionRule rule) {
        return registerInternal(id, rule);
    }

    private static DetectionChannel registerInternal(ResourceLocation id, DetectionRule rule) {
        if (id == null) {
            throw new NullPointerException("Detection channel id must not be null");
        }
        if (rule == null) {
            throw new NullPointerException("Detection channel rule must not be null");
        }
        if (BY_ID.containsKey(id)) {
            throw new IllegalArgumentException("Detection channel '" + id + "' is already registered");
        }
        if (BY_NUMERIC_ID.size() >= MAX_CHANNELS) {
            throw new IllegalStateException("Cannot register more than " + MAX_CHANNELS +
                    " detection channels");
        }
        DetectionChannel channel = new DetectionChannel(id, BY_NUMERIC_ID.size(), rule);
        BY_ID.put(id, channel);
        BY_NUMERIC_ID.add(channel);
        return channel;
    }

    /**
     * Returns the channel registered under the given id, or {@code null} if it does not exist.
     */
    public static @Nullable DetectionChannel get(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        return BY_ID.get(id);
    }

    /**
     * Returns the channel registered at the given dense numeric id, or {@code null} if out of
     * bounds.
     */
    public static @Nullable DetectionChannel getByNumericId(int numericId) {
        if (numericId < 0 || numericId >= BY_NUMERIC_ID.size()) {
            return null;
        }
        return BY_NUMERIC_ID.get(numericId);
    }

    /**
     * Returns an immutable snapshot of all registered channels in numeric id order.
     */
    public static Collection<DetectionChannel> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(BY_NUMERIC_ID));
    }

    /**
     * Returns the current number of registered channels.
     */
    public static int size() {
        return BY_NUMERIC_ID.size();
    }

    /**
     * Resolves a channel by string, accepting both full ids such as {@code susy:radar} and
     * unqualified paths such as {@code radar} (interpreted as a {@code susy} channel).
     *
     * @param raw
     *            channel id text
     * @return the resolved channel, or {@code null} if malformed or unknown
     */
    public static @Nullable DetectionChannel resolve(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        ResourceLocation id;
        try {
            id = raw.indexOf(':') >= 0 ? new ResourceLocation(raw) : SuSyUtility.susyId(raw);
        } catch (RuntimeException e) {
            SusyLog.logger.debug("Invalid detection channel id '{}'", raw, e);
            return null;
        }
        return get(id);
    }
}
