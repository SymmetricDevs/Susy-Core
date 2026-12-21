package supersymmetry.common.warfare.payload.components;

import static supersymmetry.api.util.SuSyUtility.susyId;

import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.material.Material;
import gregtech.api.unification.ore.OrePrefix;
import gregtech.api.unification.stack.UnificationEntry;
import supersymmetry.api.unification.ore.SusyOrePrefix;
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
     * @return the ore prefix whose finished items represent conical liners
     */
    public OrePrefix getOrePrefix() {
        return SusyOrePrefix.linerConical;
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

    /**
     * Resolves the material of a finished conical liner item.
     *
     * @param itemStack finished conical liner item stack, or {@code null}
     * @return the liner material, or {@code null} if the stack is not a conical liner item
     */
    public static @Nullable Material getMaterial(@Nullable ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return null;
        }
        UnificationEntry entry = OreDictUnifier.getUnificationEntry(itemStack);
        if (entry == null || entry.orePrefix != SusyOrePrefix.linerConical) {
            return null;
        }
        return entry.material;
    }

    /**
     * Creates a conical liner from a finished conical liner item stack.
     *
     * @param itemStack finished conical liner item stack
     * @return the new conical liner component
     * @throws NullPointerException     if {@code itemStack} is {@code null}
     * @throws IllegalArgumentException if the stack is not a conical liner item
     */
    @Override
    public @Nullable ConicalLinerComponent createFromItemStack(@Nullable ItemStack itemStack) {
        Material material = getMaterial(itemStack);
        return material == null ? null : create(material);
    }

    /**
     * Creates a conical liner from a finished conical liner item stack.
     *
     * @param itemStack finished conical liner item stack
     * @return the new conical liner component
     * @throws NullPointerException     if {@code itemStack} is {@code null}
     * @throws IllegalArgumentException if the stack is not a conical liner item
     */
    public ConicalLinerComponent create(ItemStack itemStack) {
        Objects.requireNonNull(itemStack, "Liner item stack must not be null");
        Material material = getMaterial(itemStack);
        if (material == null) {
            throw new IllegalArgumentException("Item stack is not a conical liner component");
        }
        return create(material);
    }

    @Override
    protected ConicalLinerComponent createComponent() {
        return new ConicalLinerComponent(this);
    }
}
