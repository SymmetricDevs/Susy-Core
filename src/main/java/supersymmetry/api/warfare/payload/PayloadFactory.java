package supersymmetry.api.warfare.payload;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * Registry of payload class discriminators and their instance suppliers.
 * <p>
 * Payload NBT stores a stable {@link ResourceLocation} discriminator so that specialized
 * {@link Payload} subclasses can be reconstructed without relying on Java class names. The mod and
 * addons register suppliers during initialization; once {@link #freeze()} is called no further
 * suppliers can be added.
 */
public final class PayloadFactory {

    /** NBT key holding the payload discriminator. */
    public static final String NBT_TYPE = "type";

    private static final Map<ResourceLocation, Supplier<? extends Payload>> FACTORIES = new LinkedHashMap<>();
    private static boolean frozen;

    private PayloadFactory() {}

    /**
     * Registers the supplier for a payload discriminator. The supplied payload is subsequently
     * populated through {@link Payload#deserializeNBT(NBTTagCompound)}.
     *
     * @param typeId   stable payload type identifier
     * @param supplier creates an empty payload instance of the registered type
     * @throws NullPointerException     if {@code typeId} or {@code supplier} is {@code null}
     * @throws IllegalStateException    if the registry has been frozen
     * @throws IllegalArgumentException if a supplier is already registered for {@code typeId}
     */
    public static synchronized void register(ResourceLocation typeId,
                                             Supplier<? extends Payload> supplier) {
        Objects.requireNonNull(typeId, "Payload type id must not be null");
        Objects.requireNonNull(supplier, "Payload supplier must not be null");
        if (frozen) {
            throw new IllegalStateException("Cannot register payload type '" + typeId +
                    "' after the registry has been frozen");
        }
        if (FACTORIES.containsKey(typeId)) {
            throw new IllegalArgumentException("Payload type '" + typeId + "' is already registered");
        }
        FACTORIES.put(typeId, supplier);
    }

    /**
     * Reads a payload from NBT using its schema version and registered type discriminator.
     * Malformed or unsupported payload data is rejected with an exception so callers can discard
     * it rather than storing a broken payload.
     *
     * @param tag payload NBT
     * @return the reconstructed payload
     * @throws NullPointerException     if {@code tag} is {@code null}
     * @throws IllegalArgumentException if the schema version or discriminator is missing,
     *                                  malformed, unsupported, or unregistered, or if the payload
     *                                  data is invalid
     */
    public static synchronized Payload readFromNbt(NBTTagCompound tag) {
        ResourceLocation typeId = Payload.readTypeId(tag);
        Supplier<? extends Payload> supplier = FACTORIES.get(typeId);
        if (supplier == null) {
            throw new IllegalArgumentException("Unknown payload type '" + typeId + "'");
        }
        Payload payload = supplier.get();
        if (payload == null) {
            throw new IllegalStateException("Payload supplier for '" + typeId + "' returned null");
        }
        payload.deserializeNBT(tag);
        return payload;
    }

    /**
     * @param typeId payload discriminator, or {@code null}
     * @return {@code true} if a supplier is registered for {@code typeId}
     */
    public static synchronized boolean isRegistered(@Nullable ResourceLocation typeId) {
        return typeId != null && FACTORIES.containsKey(typeId);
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
