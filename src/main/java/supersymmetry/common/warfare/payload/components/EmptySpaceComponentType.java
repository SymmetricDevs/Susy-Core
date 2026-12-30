package supersymmetry.common.warfare.payload.components;

import static supersymmetry.api.util.SuSyUtility.susyId;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.warfare.payload.PayloadComponentType;
import supersymmetry.api.warfare.payload.VolumeSpec;

/**
 * Component type for an empty design slot.
 * <p>
 * An empty slot represents a cavity inside the payload envelope rather than a material component.
 * It occupies one fifth of the envelope's cavity volume, has no mass and consumes no items. The
 * component exists so an assembled payload keeps an explicit, ordered record of every design slot,
 * including the empty ones.
 */
public final class EmptySpaceComponentType extends PayloadComponentType<EmptySpaceComponent> {

    /** Stable component type identifier. */
    public static final ResourceLocation ID = susyId("empty_space");
    /** Fraction of the envelope cavity represented by one empty design slot. */
    public static final double DEFAULT_VOLUME_FRACTION = 0.2D;
    /** Fixed default sizing for empty design slots. */
    public static final VolumeSpec DEFAULT_VOLUME_SPEC = VolumeSpec.fractionOfEnvelope(DEFAULT_VOLUME_FRACTION);
    /** Shared registered instance of this component type. */
    public static final EmptySpaceComponentType INSTANCE = new EmptySpaceComponentType();

    private EmptySpaceComponentType() {
        super(ID);
    }

    /**
     * Creates an empty cavity component with this type's fixed envelope-fraction sizing.
     *
     * @return the new empty space component
     */
    public EmptySpaceComponent create() {
        return new EmptySpaceComponent(this, DEFAULT_VOLUME_SPEC);
    }

    /**
     * Empty slots are not represented by an item, so no item stack can be resolved to this type.
     *
     * @param itemStack finished component item stack, or {@code null}
     * @return always {@code null}
     */
    @Override
    public @Nullable EmptySpaceComponent createFromItemStack(@Nullable ItemStack itemStack) {
        return null;
    }

    @Override
    protected EmptySpaceComponent createComponent() {
        return new EmptySpaceComponent(this);
    }
}
