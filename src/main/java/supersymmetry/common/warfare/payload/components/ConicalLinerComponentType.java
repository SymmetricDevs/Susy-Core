package supersymmetry.common.warfare.payload.components;

import static supersymmetry.api.util.SuSyUtility.susyId;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import gregtech.api.unification.material.Material;
import supersymmetry.api.warfare.payload.PayloadComponentType;
import supersymmetry.api.warfare.payload.VolumeSpec;

/**
 * Component type for conical shaped-charge liners.
 * The type owns the fixed component sizing: a newly created liner takes one fifth of the selected
 * envelope's cavity volume. Persisted components keep the volume spec stored in NBT so saved
 * designs remain stable.
 */
public final class ConicalLinerComponentType extends PayloadComponentType<ConicalLinerComponent> {

    /** Stable component type identifier. */
    public static final ResourceLocation ID = susyId("conical_liner");
    /** Default fraction of the envelope cavity occupied by a conical liner. */
    public static final double DEFAULT_VOLUME_FRACTION = 0.2D;
    /** Fixed default sizing for newly created conical liners. */
    public static final VolumeSpec DEFAULT_VOLUME_SPEC = VolumeSpec.fractionOfEnvelope(DEFAULT_VOLUME_FRACTION);
    /** Shared registered instance of this component type. */
    public static final ConicalLinerComponentType INSTANCE = new ConicalLinerComponentType();

    private ConicalLinerComponentType() {
        super(ID);
    }

    /**
     * Creates a conical liner with this type's fixed shape and default envelope-fraction sizing.
     *
     * @param material liner material
     * @return the new liner component
     * @throws NullPointerException if {@code material} is {@code null}
     */
    public ConicalLinerComponent create(Material material) {
        Objects.requireNonNull(material, "Liner material must not be null");
        return new ConicalLinerComponent(this, DEFAULT_VOLUME_SPEC, material.getRegistryName(), material);
    }

    @Override
    protected ConicalLinerComponent createComponent() {
        return new ConicalLinerComponent(this);
    }
}
