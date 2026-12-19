package supersymmetry.api.warfare.payload;

import java.util.List;
import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * Abstract, NBT-serializable payload.
 * <p>
 * The normal concrete form is an assembly of ordered {@link PayloadComponent}s, but specialized
 * subclasses may carry behaviour or state that does not fit composition. Concrete payload classes
 * register a discriminator and NBT factory with {@link PayloadFactory}.
 */
public abstract class Payload {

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
     * @return an unmodifiable list of components in assembly order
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
     * Serializes this payload, including its class discriminator, to a new NBT compound.
     *
     * @return payload NBT
     */
    public final NBTTagCompound writeToNbt() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(PayloadFactory.NBT_TYPE, getTypeId().toString());
        writePayloadData(tag);
        return tag;
    }

    /**
     * Writes concrete payload data. The class discriminator is written by the base class.
     *
     * @param tag destination NBT compound
     */
    protected abstract void writePayloadData(NBTTagCompound tag);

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
