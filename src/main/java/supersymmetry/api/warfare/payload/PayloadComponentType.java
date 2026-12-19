package supersymmetry.api.warfare.payload;

import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;

/**
 * A registered kind of payload component.
 * <p>
 * Component types own their construction data, validation, volume kind, and NBT fields. The type
 * is identified by a stable {@link ResourceLocation} and is registered in
 * {@link PayloadComponentTypeRegistry}. The common volume spec is read and written by
 * {@link PayloadComponent}; subclasses only handle their own data.
 *
 * @param <T> component class constructed by this type
 */
public abstract class PayloadComponentType<T extends PayloadComponent> {

    private final ResourceLocation id;

    /**
     * Creates a component type definition. Registration is handled separately by
     * {@link PayloadComponentTypeRegistry}.
     *
     * @param id stable component type identifier
     * @throws NullPointerException if {@code id} is {@code null}
     */
    protected PayloadComponentType(ResourceLocation id) {
        this.id = Objects.requireNonNull(id, "Payload component type id must not be null");
    }

    /**
     * @return the stable identifier of this component type
     */
    public final ResourceLocation getId() {
        return id;
    }

    /**
     * Reads a component of this type from NBT written by {@link PayloadComponent#writeToNbt()}.
     * The common type and volume fields are validated before the type-specific data is read.
     *
     * @param tag component NBT
     * @return the reconstructed component
     * @throws NullPointerException     if {@code tag} is {@code null}
     * @throws IllegalArgumentException if the type discriminator or volume spec is missing or
     *                                  malformed, or if the component data is invalid
     */
    public final T readFromNbt(NBTTagCompound tag) {
        Objects.requireNonNull(tag, "Component NBT must not be null");
        String storedType = tag.getString(PayloadComponent.NBT_TYPE);
        if (!id.toString().equals(storedType)) {
            throw new IllegalArgumentException("Expected component type '" + id + "', got '" + storedType + "'");
        }
        if (!tag.hasKey(PayloadComponent.NBT_VOLUME, Constants.NBT.TAG_COMPOUND)) {
            throw new IllegalArgumentException("Component of type '" + id + "' is missing its volume spec");
        }
        VolumeSpec volumeSpec = VolumeSpec.readFromNbt(tag.getCompoundTag(PayloadComponent.NBT_VOLUME));
        return readComponent(tag, volumeSpec);
    }

    /**
     * Reconstructs a component from its NBT with the common fields already validated
     *
     * @param tag        component NBT
     * @param volumeSpec volume spec read from {@code tag}
     * @return the reconstructed component
     */
    protected abstract T readComponent(NBTTagCompound tag, VolumeSpec volumeSpec);

    @Override
    public String toString() {
        return id.toString();
    }
}
