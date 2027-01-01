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
 * Component type for explosive charges.
 * <p>
 * The type owns the fixed component sizing: a newly created charge takes one fifth of the selected
 * envelope's cavity volume. Persisted components keep the volume spec stored in NBT so saved
 * designs remain stable.
 */
public final class ExplosiveChargeComponentType extends PayloadComponentType<ExplosiveChargeComponent> {

    /** Stable component type identifier. */
    public static final ResourceLocation ID = susyId("explosive_charge");
    /** Default fraction of the envelope cavity occupied by an explosive charge. */
    public static final double DEFAULT_VOLUME_FRACTION = 0.2D;
    /** Fixed default sizing for newly created explosive charges. */
    public static final VolumeSpec DEFAULT_VOLUME_SPEC = VolumeSpec.fractionOfEnvelope(DEFAULT_VOLUME_FRACTION);
    /** Shared registered instance of this component type. */
    public static final ExplosiveChargeComponentType INSTANCE = new ExplosiveChargeComponentType();

    private ExplosiveChargeComponentType() {
        super(ID);
    }

    /**
     * @return the ore prefix whose finished items represent explosive charges
     */
    public OrePrefix getOrePrefix() {
        return SusyOrePrefix.chargeExplosive;
    }

    /**
     * Creates an explosive charge with this type's fixed shape and default envelope-fraction
     * sizing.
     *
     * @param material charge material
     * @return the new explosive charge component
     * @throws NullPointerException if {@code material} is {@code null}
     */
    public ExplosiveChargeComponent create(Material material) {
        Objects.requireNonNull(material, "Charge material must not be null");
        return new ExplosiveChargeComponent(this, DEFAULT_VOLUME_SPEC, material.getRegistryName(), material);
    }

    /**
     * Resolves the material of a finished explosive charge item.
     *
     * @param itemStack finished explosive charge item stack, or {@code null}
     * @return the charge material, or {@code null} if the stack is not an explosive charge item
     */
    public static @Nullable Material getMaterial(@Nullable ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return null;
        }
        UnificationEntry entry = OreDictUnifier.getUnificationEntry(itemStack);
        if (entry == null || entry.orePrefix != SusyOrePrefix.chargeExplosive) {
            return null;
        }
        return entry.material;
    }

    /**
     * Creates an explosive charge from a finished explosive charge item stack.
     *
     * @param itemStack finished explosive charge item stack
     * @return the new explosive charge component
     * @throws NullPointerException     if {@code itemStack} is {@code null}
     * @throws IllegalArgumentException if the stack is not an explosive charge item
     */
    @Override
    public @Nullable ExplosiveChargeComponent createFromItemStack(@Nullable ItemStack itemStack) {
        Material material = getMaterial(itemStack);
        return material == null ? null : create(material);
    }

    /**
     * Creates an explosive charge from a finished explosive charge item stack.
     *
     * @param itemStack finished explosive charge item stack
     * @return the new explosive charge component
     * @throws NullPointerException     if {@code itemStack} is {@code null}
     * @throws IllegalArgumentException if the stack is not an explosive charge item
     */
    public ExplosiveChargeComponent create(ItemStack itemStack) {
        Objects.requireNonNull(itemStack, "Charge item stack must not be null");
        Material material = getMaterial(itemStack);
        if (material == null) {
            throw new IllegalArgumentException("Item stack is not an explosive charge component");
        }
        return create(material);
    }

    @Override
    protected ExplosiveChargeComponent createComponent() {
        return new ExplosiveChargeComponent(this);
    }
}
