package supersymmetry.api.warfare.payload;

import java.util.Locale;
import java.util.Objects;

import gregtech.api.unification.material.Material;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.INBTSerializable;

import org.jspecify.annotations.Nullable;
import supersymmetry.api.util.SusyUnits;

/**
 * A finished payload component placed in an ordered payload assembly
 * <p>
 * Components are constructed from a registered {@link PayloadComponentType} and carry their
 * {@link VolumeSpec}. The base class owns the common type and volume NBT fields; concrete types
 * add their own construction data, validation, mass, and material-property handling. Components
 * are deserialized in place through {@link #deserializeNBT(NBTTagCompound)}.
 */
public abstract class PayloadComponent implements INBTSerializable<NBTTagCompound> {

    protected static String materialName(@Nullable Material material, String materialKey) {
        return material != null ? material.getLocalizedName() : materialKey;
    }

    public static String formatResolvedVolume(PayloadComponent component, @Nullable PayloadEnvelope envelope) {
        try {
            return formatVolume(component.getResolvedVolumeCubicMetres(envelope));
        } catch (IllegalStateException e) {
            return "?";
        }
    }

    public static String formatResolvedMass(PayloadComponent component, @Nullable PayloadEnvelope envelope) {
        try {
            return formatNumber(component.getMassKilograms(envelope));
        } catch (IllegalStateException e) {
            return "?";
        }
    }

    public static String formatVolume(double cubicMetres) {
        return formatNumber(SusyUnits.cubicMetresToLitres(cubicMetres));
    }

    public static String formatNumber(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    /** NBT key holding the component type identifier. */
    public static final String NBT_TYPE = "type";
    /** NBT key holding the component's {@link VolumeSpec}. */
    public static final String NBT_VOLUME = "volume";

    private final PayloadComponentType<?> type;
    private VolumeSpec volumeSpec;

    /**
     * Creates an uninitialized component for NBT deserialization. The volume spec is populated by
     * {@link #deserializeNBT(NBTTagCompound)}.
     *
     * @param type this component's registered type
     * @throws NullPointerException if {@code type} is {@code null}
     */
    protected PayloadComponent(PayloadComponentType<?> type) {
        this.type = Objects.requireNonNull(type, "Payload component type must not be null");
        this.volumeSpec = VolumeSpec.fixedCubicMetres(0.0D);
    }

    /**
     * Creates a component.
     *
     * @param type       this component's registered type
     * @param volumeSpec how much envelope volume this component occupies
     * @throws NullPointerException if {@code type} or {@code volumeSpec} is {@code null}
     */
    protected PayloadComponent(PayloadComponentType<?> type, VolumeSpec volumeSpec) {
        this(type);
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
     * Returns a fresh finished item stack for this component's material or item definition.
     *
     * @return the item stack consumed per component item
     * @throws IllegalStateException if the component cannot resolve its associated item
     */
    public abstract ItemStack getItemStack();

    /**
     * Computes how many items one design slot of this component consumes for the supplied
     * envelope.
     * <p>
     * Fixed-volume components always consume one item. Fractional components consume items in
     * proportion to their volume relative to their volume in the envelope type's reference
     * envelope, rounded up to the nearest whole item with a minimum of one. Thus the reference
     * envelope consumes one item per component slot.
     *
     * @param envelope selected payload envelope, or {@code null} when none was selected
     * @return the item quantity consumed by this component slot, at least one
     * @throws IllegalStateException    if this component is fractional and no envelope was supplied
     */
    public int getItemCost(@Nullable PayloadEnvelope envelope) {
        if (!requiresEnvelope()) {
            return 1;
        }
        if (envelope == null) {
            throw new IllegalStateException("A fractional component item cost requires a payload envelope");
        }
        double baseVolume = volumeSpec.getValue() *
                envelope.getType().getReferenceCavityVolumeCubicMetres();
        double ratio = getResolvedVolumeCubicMetres(envelope) / baseVolume;
        double cost = Math.ceil(ratio);
        return Math.max(1, (int) cost);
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
    @Override
    public final NBTTagCompound serializeNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(NBT_TYPE, type.getId().toString());
        tag.setTag(NBT_VOLUME, volumeSpec.writeToNbt());
        writeComponentData(tag);
        return tag;
    }

    /**
     * Deserializes component data into this instance. The stored type discriminator must match
     * this component's type and the volume spec must be present and valid.
     *
     * @param tag component NBT
     * @throws NullPointerException     if {@code tag} is {@code null}
     * @throws IllegalArgumentException if the type discriminator or volume spec is missing,
     *                                  malformed, or mismatched, or if the component data is
     *                                  invalid
     */
    @Override
    public final void deserializeNBT(NBTTagCompound tag) {
        Objects.requireNonNull(tag, "Component NBT must not be null");
        String storedType = tag.getString(NBT_TYPE);
        if (!type.getId().toString().equals(storedType)) {
            throw new IllegalArgumentException("Expected component type '" + type.getId() +
                    "', got '" + storedType + "'");
        }
        if (!tag.hasKey(NBT_VOLUME, Constants.NBT.TAG_COMPOUND)) {
            throw new IllegalArgumentException("Component of type '" + type.getId() +
                    "' is missing its volume spec");
        }
        VolumeSpec parsedVolumeSpec = VolumeSpec.readFromNbt(tag.getCompoundTag(NBT_VOLUME));
        readComponentData(tag);
        this.volumeSpec = parsedVolumeSpec;
    }

    /**
     * Writes type-specific construction data. The type and volume fields are written by the base
     * class.
     *
     * @param tag destination NBT compound
     */
    protected abstract void writeComponentData(NBTTagCompound tag);

    /**
     * Reads type-specific construction data. The type and volume fields are validated by the base
     * class.
     *
     * @param tag source NBT compound
     */
    protected abstract void readComponentData(NBTTagCompound tag);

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

    public abstract String getTooltipString(@Nullable PayloadEnvelope envelope);
}
