package supersymmetry.api.warfare.payload;

import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;

import org.jspecify.annotations.Nullable;

/**
 * A finished payload component placed in an ordered payload assembly
 * <p>
 * Components are constructed from a registered {@link PayloadComponentType} and carry their
 * {@link VolumeSpec}. The base class owns the common type and volume NBT fields; concrete types
 * add their own construction data, validation, mass, and material-property handling.
 */
public abstract class PayloadComponent {

    /** NBT key holding the component type identifier. */
    public static final String NBT_TYPE = "type";
    /** NBT key holding the component's {@link VolumeSpec}. */
    public static final String NBT_VOLUME = "volume";

    private final PayloadComponentType<?> type;
    private final VolumeSpec volumeSpec;

    /**
     * Creates a component.
     *
     * @param type       this component's registered type
     * @param volumeSpec how much envelope volume this component occupies
     * @throws NullPointerException if {@code type} or {@code volumeSpec} is {@code null}
     */
    protected PayloadComponent(PayloadComponentType<?> type, VolumeSpec volumeSpec) {
        this.type = Objects.requireNonNull(type, "Payload component type must not be null");
        this.volumeSpec = Objects.requireNonNull(volumeSpec, "Payload component volume spec must not be null");
    }

    /**
     * @return this component's registered type
     */
    public final PayloadComponentType<?> getType() {
        return type;
    }

    /**
     * @return how much envelope volume this component occupies
     */
    public final VolumeSpec getVolumeSpec() {
        return volumeSpec;
    }

    /**
     * @return {@code true} if resolving this component's volume requires a payload envelope
     */
    public final boolean requiresEnvelope() {
        return volumeSpec.requiresEnvelope();
    }

    /**
     * Resolves this component's occupied volume against the selected envelope
     *
     * @param envelope selected payload envelope, or {@code null} when the payload has none
     * @return the resolved occupied volume in cubic metres
     * @throws IllegalStateException if this component uses a fractional volume and no envelope was
     *                               supplied
     */
    public final double getResolvedVolumeCubicMetres(@Nullable PayloadEnvelope envelope) {
        return volumeSpec.resolveCubicMetres(envelope);
    }

    /**
     * Computes this component's mass from its material or item-defined properties and its
     * resolved occupied volume.
     *
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return component mass in kilograms
     * @throws IllegalStateException if required material properties are unavailable or if a
     *                               fractional volume has no envelope
     */
    public abstract double getMassKilograms(@Nullable PayloadEnvelope envelope);

    /**
     * Serializes this component, including its type discriminator and volume spec, to a new NBT
     * compound.
     *
     * @return component NBT
     */
    public final NBTTagCompound writeToNbt() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(NBT_TYPE, type.getId().toString());
        tag.setTag(NBT_VOLUME, volumeSpec.writeToNbt());
        writeComponentData(tag);
        return tag;
    }

    /**
     * Writes type-specific construction data. The type and volume fields are written by the base
     * class.
     *
     * @param tag destination NBT compound
     */
    protected abstract void writeComponentData(NBTTagCompound tag);

    /**
     * Validates this component and reports any problems to the supplied context. The base class
     * validates the common fields; this hook adds type-specific checks.
     *
     * @param context validation context receiving diagnostics
     */
    public final void validate(PayloadValidationContext context) {
        Objects.requireNonNull(context, "Payload validation context must not be null");
        validateComponent(context);
    }

    /**
     * Validates type-specific construction data. Problems should be reported through
     * {@code context} with stable diagnostic codes rather than thrown.
     *
     * @param context validation context receiving diagnostics
     */
    protected void validateComponent(PayloadValidationContext context) {}
}
