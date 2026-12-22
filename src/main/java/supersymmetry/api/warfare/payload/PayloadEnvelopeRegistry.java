package supersymmetry.api.warfare.payload;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import gregtech.api.items.metaitem.MetaItem.MetaValueItem;

import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * Registry of payload envelope types and their finite catalogue of size classes.
 * <p>
 * Built-in content and addons register envelope types and envelopes during initialization. Once
 * {@link #freeze()} is called, the registry is closed and no further types or envelopes can be
 * added. Lookup is by stable {@link ResourceLocation}; identifiers are unique and a duplicate
 * registration is rejected rather than silently replacing an envelope a saved payload may refer
 * to. Envelopes registered under a type are exposed in ascending size order.
 */
public final class PayloadEnvelopeRegistry {

    private static final Map<ResourceLocation, PayloadEnvelopeType> TYPES = new LinkedHashMap<>();
    private static final Map<ResourceLocation, PayloadEnvelope> ENVELOPES = new LinkedHashMap<>();
    private static final Map<ResourceLocation, List<PayloadEnvelope>> ENVELOPES_BY_TYPE = new LinkedHashMap<>();
    private static final Comparator<PayloadEnvelope> SIZE_ORDER = Comparator
            .comparingDouble(PayloadEnvelope::getVolumeCubicMetres)
            .thenComparingDouble(PayloadEnvelope::getSizeClassValue)
            .thenComparing(envelope -> envelope.getId().toString());
    private static boolean frozen;

    private PayloadEnvelopeRegistry() {}

    /**
     * Registers a new envelope type. The registry must not be frozen and the ID must be unused.
     *
     * @param type envelope type to register
     * @return the registered envelope type
     * @throws NullPointerException     if {@code type} is {@code null}
     * @throws IllegalStateException    if the registry has been frozen
     * @throws IllegalArgumentException if a type with the same ID is already registered
     */
    public static synchronized PayloadEnvelopeType registerType(PayloadEnvelopeType type) {
        Objects.requireNonNull(type, "Payload envelope type must not be null");
        if (frozen) {
            throw new IllegalStateException("Cannot register payload envelope type '" + type.getId() +
                    "' after the registry has been frozen");
        }
        if (TYPES.containsKey(type.getId())) {
            throw new IllegalArgumentException("Payload envelope type '" + type.getId() +
                    "' is already registered");
        }
        TYPES.put(type.getId(), type);
        ENVELOPES_BY_TYPE.put(type.getId(), new ArrayList<>());
        return type;
    }

    /**
     * Creates and registers an envelope size class for a registered envelope type.
     *
     * @param type           registered envelope type
     * @param id             stable envelope identifier
     * @param sizeClassValue size-class value in the type's own unit
     * @return the registered envelope
     * @throws NullPointerException     if {@code type} or {@code id} is {@code null}
     * @throws IllegalStateException    if the registry has been frozen
     * @throws IllegalArgumentException if the type is not registered, the ID is already used, or the
     *                                  envelope definition is invalid
     */
    public static synchronized PayloadEnvelope registerEnvelope(PayloadEnvelopeType type, ResourceLocation id,
                                                                double sizeClassValue, String name, MetaValueItem metaItem) {
        return registerEnvelope(new PayloadEnvelope(id, type, sizeClassValue, name, metaItem));
    }

    /**
     * Registers a new envelope. The registry must not be frozen, its type must be registered, and
     * the ID must be unused.
     *
     * @param envelope envelope to register
     * @return the registered envelope
     * @throws NullPointerException     if {@code envelope} is {@code null}
     * @throws IllegalStateException    if the registry has been frozen
     * @throws IllegalArgumentException if the envelope's type is not registered or an envelope with
     *                                  the same ID is already registered
     */
    public static synchronized PayloadEnvelope registerEnvelope(PayloadEnvelope envelope) {
        Objects.requireNonNull(envelope, "Payload envelope must not be null");
        if (frozen) {
            throw new IllegalStateException("Cannot register payload envelope '" + envelope.getId() +
                    "' after the registry has been frozen");
        }
        ResourceLocation typeId = envelope.getType().getId();
        PayloadEnvelopeType registeredType = TYPES.get(typeId);
        if (registeredType == null) {
            throw new IllegalArgumentException("Payload envelope type '" + typeId + "' is not registered");
        }
        if (registeredType != envelope.getType()) {
            throw new IllegalArgumentException("Payload envelope '" + envelope.getId() +
                    "' refers to a different instance of envelope type '" + typeId + "'");
        }
        if (ENVELOPES.containsKey(envelope.getId())) {
            throw new IllegalArgumentException("Payload envelope '" + envelope.getId() +
                    "' is already registered");
        }
        ENVELOPES.put(envelope.getId(), envelope);
        List<PayloadEnvelope> envelopes = ENVELOPES_BY_TYPE.get(typeId);
        envelopes.add(envelope);
        envelopes.sort(SIZE_ORDER);
        return envelope;
    }

    /**
     * Looks up an envelope type by ID.
     *
     * @param id envelope type identifier, or {@code null}
     * @return the registered envelope type, or {@code null} if no type has that ID
     */
    public static synchronized @Nullable PayloadEnvelopeType getType(@Nullable ResourceLocation id) {
        return id == null ? null : TYPES.get(id);
    }

    /**
     * Looks up an envelope type by ID and fails if it is absent.
     *
     * @param id envelope type identifier
     * @return the registered envelope type
     * @throws NullPointerException     if {@code id} is {@code null}
     * @throws IllegalArgumentException if no envelope type has that ID
     */
    public static synchronized PayloadEnvelopeType requireType(ResourceLocation id) {
        Objects.requireNonNull(id, "Payload envelope type id must not be null");
        PayloadEnvelopeType type = TYPES.get(id);
        if (type == null) {
            throw new IllegalArgumentException("Unknown payload envelope type '" + id + "'");
        }
        return type;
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
     * Returns a snapshot of all registered envelope types in registration order.
     *
     * @return an unmodifiable list of registered envelope types
     */
    public static synchronized List<PayloadEnvelopeType> getTypes() {
        return Collections.unmodifiableList(new ArrayList<>(TYPES.values()));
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
     * Returns a snapshot of the size classes of an envelope type in ascending size order.
     *
     * @param type envelope type to query
     * @return an unmodifiable list of envelopes for the type, or an empty list if the type is not
     *         registered
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public static synchronized List<PayloadEnvelope> getEnvelopes(PayloadEnvelopeType type) {
        Objects.requireNonNull(type, "Payload envelope type must not be null");
        List<PayloadEnvelope> envelopes = ENVELOPES_BY_TYPE.get(type.getId());
        if (envelopes == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(envelopes));
    }

    /**
     * Closes the registry after all built-in and addon registrations have run. Every registered
     * envelope type must contain its reference size class. Calling this method more than once has
     * no further effect.
     *
     * @throws IllegalStateException if a registered envelope type has no reference size class
     */
    public static synchronized void freeze() {
        if (frozen) {
            return;
        }
        for (Map.Entry<ResourceLocation, PayloadEnvelopeType> entry : TYPES.entrySet()) {
            PayloadEnvelopeType type = entry.getValue();
            List<PayloadEnvelope> envelopes = ENVELOPES_BY_TYPE.get(entry.getKey());
            if (envelopes == null || envelopes.isEmpty() ||
                    Double.compare(envelopes.get(0).getSizeClassValue(),
                            type.getReferenceSizeClassValue()) != 0) {
                throw new IllegalStateException("Payload envelope type '" + entry.getKey() +
                        "' must register a size class at its reference size class value of " +
                        type.getReferenceSizeClassValue());
            }
        }
        frozen = true;
    }

    public static List<String> getEnvelopeNames(PayloadEnvelopeType type) {
        return getEnvelopes(type)
                .stream()
                .map(PayloadEnvelope::getName)
                .toList();
    }

    public static List<String> getEnvelopeTypeNames() {
        return getTypes()
                .stream()
                .map(PayloadEnvelopeType::getName)
                .toList();
    }

    @Nullable
    public static PayloadEnvelope getEnvelopeByName(PayloadEnvelopeType type, String name) {
        for (PayloadEnvelope envelope: getEnvelopes(type)) {
            if (envelope.getName().equals(name)) {
                return envelope;
            }
        }
        return null;
    }

    @Nullable
    public static PayloadEnvelopeType getEnvelopeTypeByName(String name) {
        for (PayloadEnvelopeType type: getTypes()) {
            if (type.getName().equals(name)) {
                return type;
            }
        }
        return null;
    }

    /**
     * @return {@code true} once {@link #freeze()} has been called
     */
    public static synchronized boolean isFrozen() {
        return frozen;
    }
}
