package supersymmetry.api.warfare.payload;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

/**
 * Registry of payload class discriminators and their NBT factories.
 * <p>
 * Payload NBT stores a stable {@link ResourceLocation} discriminator so that specialized
 * {@link Payload} subclasses can be reconstructed without relying on Java class names. The mod and
 * addons register factories during initialization; once {@link #freeze()} is called no further
 * factories can be added.
 */
public final class PayloadFactory {

    /** NBT key holding the payload discriminator. */
    public static final String NBT_TYPE = "type";

    private static final Map<ResourceLocation, Function<NBTTagCompound, Payload>> FACTORIES = new LinkedHashMap<>();
    private static boolean frozen;

    private PayloadFactory() {}

    /**
     * Registers the factory for a payload discriminator.
     *
     * @param typeId  stable payload type identifier
     * @param factory creates a payload from its NBT compound
     * @throws NullPointerException     if {@code typeId} or {@code factory} is {@code null}
     * @throws IllegalStateException    if the registry has been frozen
     * @throws IllegalArgumentException if a factory is already registered for {@code typeId}
     */
    public static synchronized void register(ResourceLocation typeId,
                                             Function<NBTTagCompound, Payload> factory) {
        Objects.requireNonNull(typeId, "Payload type id must not be null");
        Objects.requireNonNull(factory, "Payload factory must not be null");
        if (frozen) {
            throw new IllegalStateException("Cannot register payload type '" + typeId +
                    "' after the registry has been frozen");
        }
        if (FACTORIES.containsKey(typeId)) {
            throw new IllegalArgumentException("Payload type '" + typeId + "' is already registered");
        }
        FACTORIES.put(typeId, factory);
    }

    /**
     * Reads a payload from NBT using the factory registered for its discriminator.
     *
     * @param tag payload NBT
     * @return the reconstructed payload
     * @throws NullPointerException     if {@code tag} is {@code null}
     * @throws IllegalArgumentException if the discriminator is missing, malformed, or unregistered,
     *                                  or if the factory rejects the data
     */
    public static synchronized Payload readFromNbt(NBTTagCompound tag) {
        Objects.requireNonNull(tag, "Payload NBT must not be null");
        if (!tag.hasKey(NBT_TYPE, Constants.NBT.TAG_STRING)) {
            throw new IllegalArgumentException("Payload NBT is missing its type discriminator");
        }
        String rawType = tag.getString(NBT_TYPE);
        ResourceLocation typeId;
        try {
            typeId = new ResourceLocation(rawType);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid payload type discriminator '" + rawType + "'", e);
        }
        Function<NBTTagCompound, Payload> factory = FACTORIES.get(typeId);
        if (factory == null) {
            throw new IllegalArgumentException("Unknown payload type '" + typeId + "'");
        }
        Payload payload = factory.apply(tag);
        if (payload == null) {
            throw new IllegalStateException("Payload factory for '" + typeId + "' returned null");
        }
        return payload;
    }

    /**
     * @param typeId payload discriminator, or {@code null}
     * @return {@code true} if a factory is registered for {@code typeId}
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
