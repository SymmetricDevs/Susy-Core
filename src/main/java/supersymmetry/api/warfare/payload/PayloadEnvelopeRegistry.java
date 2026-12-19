package supersymmetry.api.warfare.payload;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * Registry of the finite catalogue of payload envelope sizes.
 * <p>
 * Built-in content and addons register envelopes during initialization. Once
 * {@link #freeze()} is called, the registry is closed and no further envelopes can be added.
 * Lookup is by stable {@link ResourceLocation}; identifiers are unique and a duplicate
 * registration is rejected rather than silently replacing an envelope a saved payload may refer
 * to.
 */
public final class PayloadEnvelopeRegistry {

    private static final Map<ResourceLocation, PayloadEnvelope> ENVELOPES = new LinkedHashMap<>();
    private static boolean frozen;

    private PayloadEnvelopeRegistry() {}

    /**
     * Registers a new envelope. The registry must not be frozen and the ID must be unused.
     *
     * @param envelope envelope to register
     * @throws NullPointerException     if {@code envelope} is {@code null}
     * @throws IllegalStateException    if the registry has been frozen
     * @throws IllegalArgumentException if an envelope with the same ID is already registered
     */
    public static synchronized void register(PayloadEnvelope envelope) {
        Objects.requireNonNull(envelope, "Payload envelope must not be null");
        if (frozen) {
            throw new IllegalStateException("Cannot register payload envelope '" + envelope.getId() +
                    "' after the registry has been frozen");
        }
        if (ENVELOPES.containsKey(envelope.getId())) {
            throw new IllegalArgumentException("Payload envelope '" + envelope.getId() +
                    "' is already registered");
        }
        ENVELOPES.put(envelope.getId(), envelope);
    }

    /**
     * Looks up an envelope by ID.
     *
     * @param id envelope identifier, or {@code null}
     * @return the registered envelope, or {@code null} if no envelope has that ID
     */
    public static synchronized @Nullable PayloadEnvelope get(@Nullable ResourceLocation id) {
        return id == null ? null : ENVELOPES.get(id);
    }

    /**
     * Looks up an envelope by ID and fails if it is absent.
     *
     * @param id envelope identifier
     * @return the registered envelope
     * @throws NullPointerException     if {@code id} is {@code null}
     * @throws IllegalArgumentException if no envelope has that ID
     */
    public static synchronized PayloadEnvelope require(ResourceLocation id) {
        Objects.requireNonNull(id, "Payload envelope id must not be null");
        PayloadEnvelope envelope = ENVELOPES.get(id);
        if (envelope == null) {
            throw new IllegalArgumentException("Unknown payload envelope '" + id + "'");
        }
        return envelope;
    }

    /**
     * Returns a snapshot of all registered envelopes in registration order.
     *
     * @return an unmodifiable list of registered envelopes
     */
    public static synchronized List<PayloadEnvelope> getEnvelopes() {
        return Collections.unmodifiableList(new ArrayList<>(ENVELOPES.values()));
    }

    /**
     * Closes the registry after all built-in and addon registrations have run. Calling this method
     * more than once has no further effect.
     */
    public static synchronized void freeze() {
        frozen = true;
    }

    /**
     * @return {@code true} once {@link #freeze()} has been called
     */
    public static synchronized boolean isFrozen() {
        return frozen;
    }
}
