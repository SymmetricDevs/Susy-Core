package supersymmetry.api.warfare.payload;

import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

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
     * Reads a component of this type from NBT written by {@link PayloadComponent#serializeNBT()}.
     * The created component is populated through {@link PayloadComponent#deserializeNBT(NBTTagCompound)}.
     *
     * @param tag component NBT
     * @return the reconstructed component
     * @throws NullPointerException     if {@code tag} is {@code null}
     * @throws IllegalArgumentException if the type discriminator or volume spec is missing or
     *                                  malformed, or if the component data is invalid
     */
    public final T readFromNbt(NBTTagCompound tag) {
        Objects.requireNonNull(tag, "Component NBT must not be null");
        T component = Objects.requireNonNull(createComponent(), "Component type '" + id +
                "' returned a null component");
        component.deserializeNBT(tag);
        return component;
    }

    /**
     * Attempts to create a component of this type from a finished component item stack.
     *
     * @param itemStack finished component item stack, or {@code null}
     * @return the new component, or {@code null} if the stack does not represent this type
     */
    public abstract @Nullable T createFromItemStack(@Nullable ItemStack itemStack);

    /**
     * Creates an empty component instance of this type for NBT deserialization.
     *
     * @return a new component instance
     */
    protected abstract T createComponent();

    @Override
    public String toString() {
        return id.toString();
    }
}
