package supersymmetry.common.warfare.payload;

import static supersymmetry.api.util.SuSyUtility.susyId;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadComponentType;
import supersymmetry.api.warfare.payload.PayloadComponentTypeRegistry;

/**
 * The normal concrete payload: an ordered list of components and an optional envelope reference.
 * Components are kept in assembly order and are not deduplicated; the same component type may
 * appear in multiple slots. The envelope is stored by stable ID rather than as resolved volume.
 */
public final class AssembledPayload extends Payload {

    /** Discriminator of the standard assembled payload. */
    public static final ResourceLocation TYPE = susyId("assembled");
    /** NBT key holding the selected envelope ID; absent when no envelope is selected. */
    public static final String NBT_ENVELOPE = "envelope";
    /** NBT key holding the ordered list of components. */
    public static final String NBT_COMPONENTS = "components";

    private @Nullable ResourceLocation envelopeId;
    private List<PayloadComponent> components = new ArrayList<>();

    /**
     * Creates an empty assembled payload for NBT deserialization.
     */
    public AssembledPayload() {}

    /**
     * Creates an assembled payload
     *
     * @param envelopeId selected payload envelope ID, or {@code null} for none
     * @param components ordered components, not deduplicated
     * @throws NullPointerException if {@code components} is {@code null} or contains a {@code null}
     *                              element
     */
    public AssembledPayload(@Nullable ResourceLocation envelopeId, List<PayloadComponent> components) {
        this.envelopeId = envelopeId;
        this.components = copyComponents(components);
    }

    private static List<PayloadComponent> copyComponents(List<PayloadComponent> components) {
        Objects.requireNonNull(components, "Payload components must not be null");
        List<PayloadComponent> copy = new ArrayList<>(components.size());
        for (PayloadComponent component : components) {
            copy.add(Objects.requireNonNull(component, "Payload component must not be null"));
        }
        return copy;
    }

    private static PayloadComponent readComponent(NBTTagCompound componentTag) {
        String rawType = componentTag.getString(PayloadComponent.NBT_TYPE);
        if (rawType.isEmpty()) {
            throw new IllegalArgumentException("Component is missing its type discriminator");
        }
        ResourceLocation typeId;
        try {
            typeId = new ResourceLocation(rawType);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid component type discriminator '" + rawType + "'", e);
        }
        PayloadComponentType<?> type = PayloadComponentTypeRegistry.require(typeId);
        return type.readFromNbt(componentTag);
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE;
    }

    @Override
    public @Nullable ResourceLocation getEnvelopeId() {
        return envelopeId;
    }

    @Override
    public List<PayloadComponent> getComponents() {
        return components;
    }

    @Override
    protected void writePayloadData(NBTTagCompound tag) {
        if (envelopeId != null) {
            tag.setString(NBT_ENVELOPE, envelopeId.toString());
        }
        NBTTagList componentList = new NBTTagList();
        for (PayloadComponent component : components) {
            componentList.appendTag(component.serializeNBT());
        }
        tag.setTag(NBT_COMPONENTS, componentList);
    }

    @Override
    protected void readPayloadData(NBTTagCompound tag) {
        ResourceLocation parsedEnvelopeId = null;
        if (tag.hasKey(NBT_ENVELOPE, Constants.NBT.TAG_STRING)) {
            String rawEnvelope = tag.getString(NBT_ENVELOPE);
            try {
                parsedEnvelopeId = new ResourceLocation(rawEnvelope);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Invalid payload envelope ID '" + rawEnvelope + "'", e);
            }
        } else if (tag.hasKey(NBT_ENVELOPE)) {
            throw new IllegalArgumentException("Payload envelope reference must be a string");
        }

        List<PayloadComponent> parsedComponents = new ArrayList<>();
        if (tag.hasKey(NBT_COMPONENTS, Constants.NBT.TAG_LIST)) {
            NBTTagList componentList = (NBTTagList) tag.getTag(NBT_COMPONENTS);
            if (componentList.tagCount() > 0 && componentList.getTagType() != Constants.NBT.TAG_COMPOUND) {
                throw new IllegalArgumentException("Payload components list must contain compound entries");
            }
            for (int i = 0; i < componentList.tagCount(); i++) {
                NBTTagCompound componentTag = componentList.getCompoundTagAt(i);
                try {
                    parsedComponents.add(readComponent(componentTag));
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("Invalid payload component at index " + i + ": " +
                            e.getMessage(), e);
                }
            }
        } else if (tag.hasKey(NBT_COMPONENTS)) {
            throw new IllegalArgumentException("Payload components must be an NBT list");
        }

        this.envelopeId = parsedEnvelopeId;
        this.components = parsedComponents;
    }
}
