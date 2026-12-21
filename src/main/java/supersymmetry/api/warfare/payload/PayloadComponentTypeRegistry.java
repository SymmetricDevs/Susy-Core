package supersymmetry.api.warfare.payload;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * Registry of payload component types.
 * <p>
 * The mod and addons register component types during initialization. Once {@link #freeze()} is
 * called, the registry is closed and no further types can be added. Lookup is by stable
 * {@link ResourceLocation}; duplicate registrations are rejected rather than silently replacing a
 * type a saved payload may refer to.
 */
public final class PayloadComponentTypeRegistry {

    private static final Map<ResourceLocation, PayloadComponentType<?>> TYPES = new LinkedHashMap<>();
    private static boolean frozen;

    private PayloadComponentTypeRegistry() {}

    /**
     * Registers a new component type. The registry must not be frozen and the ID must be unused.
     *
     * @param type component type to register
     * @throws NullPointerException     if {@code type} is {@code null}
     * @throws IllegalStateException    if the registry has been frozen
     * @throws IllegalArgumentException if a type with the same ID is already registered
     */
    public static synchronized void register(PayloadComponentType<?> type) {
        Objects.requireNonNull(type, "Payload component type must not be null");
        if (frozen) {
            throw new IllegalStateException("Cannot register payload component type '" + type.getId() +
                    "' after the registry has been frozen");
        }
        if (TYPES.containsKey(type.getId())) {
            throw new IllegalArgumentException("Payload component type '" + type.getId() +
                    "' is already registered");
        }
        TYPES.put(type.getId(), type);
    }

    /**
     * Looks up a component type by ID.
     *
     * @param id component type identifier, or {@code null}
     * @return the registered type, or {@code null} if no type has that ID
     */
    public static synchronized @Nullable PayloadComponentType<?> get(@Nullable ResourceLocation id) {
        return id == null ? null : TYPES.get(id);
    }

    /**
     * Looks up a component type by ID and fails if it is absent.
     *
     * @param id component type identifier
     * @return the registered type
     * @throws NullPointerException     if {@code id} is {@code null}
     * @throws IllegalArgumentException if no type has that ID
     */
    public static synchronized PayloadComponentType<?> require(ResourceLocation id) {
        Objects.requireNonNull(id, "Payload component type id must not be null");
        PayloadComponentType<?> type = TYPES.get(id);
        if (type == null) {
            throw new IllegalArgumentException("Unknown payload component type '" + id + "'");
        }
        return type;
    }

    /**
     * Attempts to resolve a finished component item stack to a payload component by trying the
     * registered component types in registration order.
     *
     * @param itemStack finished component item stack
     * @return the created component, or {@code null} if no registered type accepts the stack
     * @throws NullPointerException if {@code itemStack} is {@code null}
     */
    public static synchronized @Nullable PayloadComponent createFromItemStack(ItemStack itemStack) {
        Objects.requireNonNull(itemStack, "Component item stack must not be null");
        if (itemStack.isEmpty()) {
            return null;
        }
        for (PayloadComponentType<?> type : TYPES.values()) {
            PayloadComponent component = type.createFromItemStack(itemStack);
            if (component != null) {
                return component;
            }
        }
        return null;
    }

    /**
     * Returns a snapshot of all registered component types in registration order.
     *
     * @return an unmodifiable list of registered component types
     */
    public static synchronized List<PayloadComponentType<?>> getTypes() {
        return Collections.unmodifiableList(new ArrayList<>(TYPES.values()));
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
