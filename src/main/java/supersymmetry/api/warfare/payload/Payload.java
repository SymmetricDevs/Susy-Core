package supersymmetry.api.warfare.payload;

import java.util.List;
import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.INBTSerializable;

import org.jspecify.annotations.Nullable;

/**
 * Abstract, NBT-serializable payload.
 * <p>
 * The normal concrete form is an assembly of ordered {@link PayloadComponent}s, but specialized
 * subclasses may carry behaviour or state that does not fit composition. Concrete payload classes
 * register a discriminator and supplier with {@link PayloadFactory}. Payloads are transient
 * objects reconstructed from item NBT when needed; they are deserialized in place through
 * {@link #deserializeNBT(NBTTagCompound)}.
 */
public abstract class Payload implements INBTSerializable<NBTTagCompound> {

    /** NBT key holding the payload NBT schema version. */
    public static final String NBT_SCHEMA_VERSION = "schema_version";
    /** Current payload NBT schema version written by {@link #serializeNBT()}. */
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /**
     * @return the stable discriminator for this payload's concrete class
     */
    public abstract ResourceLocation getTypeId();

    /**
     * @return the selected payload envelope ID, or {@code null} if this payload references no
     *         envelope
     */
    public abstract @Nullable ResourceLocation getEnvelopeId();

    /**
     * Returns the ordered components in this payload. The list may be empty and is not deduplicated.
     *
     * @return the components in assembly order
     */
    public abstract List<PayloadComponent> getComponents();

    /**
     * Resolves the selected envelope through {@link PayloadEnvelopeRegistry}
     *
     * @return the registered envelope, or {@code null} if no envelope is selected or the stored ID
     *         is unknown
     */
    public final @Nullable PayloadEnvelope getEnvelope() {
        return PayloadEnvelopeRegistry.get(getEnvelopeId());
    }

    /**
     * Serializes this payload, including its schema version and class discriminator, to a new NBT
     * compound.
     *
     * @return payload NBT
     */
    @Override
    public final NBTTagCompound serializeNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(NBT_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION);
        tag.setString(PayloadFactory.NBT_TYPE, getTypeId().toString());
        writePayloadData(tag);
        return tag;
    }

    /**
     * Deserializes payload data into this instance. The schema version and stored discriminator
     * must be valid and match {@link #getTypeId()}.
     *
     * @param tag payload NBT
     * @throws NullPointerException     if {@code tag} is {@code null}
     * @throws IllegalArgumentException if the schema version or discriminator is missing,
     *                                  malformed, unsupported, or mismatched, or if the payload
     *                                  data is invalid
     */
    @Override
    public final void deserializeNBT(NBTTagCompound tag) {
        ResourceLocation storedTypeId = readTypeId(tag);
        if (!storedTypeId.equals(getTypeId())) {
            throw new IllegalArgumentException("Expected payload type '" + getTypeId() +
                    "', got '" + storedTypeId + "'");
        }
        readPayloadData(tag);
    }

    static ResourceLocation readTypeId(NBTTagCompound tag) {
        Objects.requireNonNull(tag, "Payload NBT must not be null");
        if (!tag.hasKey(NBT_SCHEMA_VERSION, Constants.NBT.TAG_INT)) {
            throw new IllegalArgumentException("Payload NBT is missing an integer schema version");
        }
        int schemaVersion = tag.getInteger(NBT_SCHEMA_VERSION);
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported payload schema version " + schemaVersion +
                    ", expected " + CURRENT_SCHEMA_VERSION);
        }
        if (!tag.hasKey(PayloadFactory.NBT_TYPE, Constants.NBT.TAG_STRING)) {
            throw new IllegalArgumentException("Payload NBT is missing its type discriminator");
        }
        String rawType = tag.getString(PayloadFactory.NBT_TYPE);
        try {
            return new ResourceLocation(rawType);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid payload type discriminator '" + rawType + "'", e);
        }
    }

    /**
     * Writes concrete payload data. The schema version and class discriminator are written by the
     * base class.
     *
     * @param tag destination NBT compound
     */
    protected abstract void writePayloadData(NBTTagCompound tag);

    /**
     * Reads concrete payload data. The schema version and class discriminator have already been
     * validated by the base class.
     *
     * @param tag source NBT compound
     */
    protected abstract void readPayloadData(NBTTagCompound tag);

    /**
     * Validates this payload and its components, reporting problems to the supplied context.
     * <p>
     * The base implementation resolves the envelope reference and validates each component with
     * its list index, flagging fractional components that have no envelope. Subclasses add further
     * checks through {@link #validatePayload(PayloadValidationContext)}.
     *
     * @param context validation context receiving diagnostics
     * @throws NullPointerException if {@code context} is {@code null}
     */
    public final void validate(PayloadValidationContext context) {
        Objects.requireNonNull(context, "Payload validation context must not be null");
        ResourceLocation envelopeId = getEnvelopeId();
        PayloadEnvelope envelope = PayloadEnvelopeRegistry.get(envelopeId);
        if (envelopeId != null && envelope == null) {
            context.error("unknown_envelope", "Unknown payload envelope '" + envelopeId + "'");
        }
        List<PayloadComponent> components = Objects.requireNonNull(getComponents(),
                "Payload components must not be null");
        for (int i = 0; i < components.size(); i++) {
            PayloadComponent component = Objects.requireNonNull(components.get(i),
                    "Payload component at index " + i + " must not be null");
            context.validateComponent(i, component);
            if (envelopeId == null && component.requiresEnvelope()) {
                context.error("envelope_required", i,
                        "Component '" + component.getType().getId() + "' requires a payload envelope");
            }
        }
        validatePayload(context);
    }

    /**
     * Validates concrete payload data beyond the common envelope and component checks. Problems
     * should be reported through {@code context} with stable diagnostic codes rather than thrown.
     *
     * @param context validation context receiving diagnostics
     */
    protected void validatePayload(PayloadValidationContext context) {}
}
