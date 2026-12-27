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

public final class BallastComponentType extends PayloadComponentType<BallastComponent> {

    public static final ResourceLocation ID = susyId("ballast");
    public static final double DEFAULT_VOLUME_FRACTION = 0.2D;
    public static final VolumeSpec DEFAULT_VOLUME_SPEC = VolumeSpec.fractionOfEnvelope(DEFAULT_VOLUME_FRACTION);
    public static final BallastComponentType INSTANCE = new BallastComponentType();

    private BallastComponentType() {
        super(ID);
    }

    public OrePrefix getOrePrefix() {
        return SusyOrePrefix.ballast;
    }

    public BallastComponent create(Material material) {
        Objects.requireNonNull(material, "Ballast material must not be null");
        return new BallastComponent(this, DEFAULT_VOLUME_SPEC, material.getRegistryName(), material);
    }

    public static @Nullable Material getMaterial(@Nullable ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return null;
        }
        UnificationEntry entry = OreDictUnifier.getUnificationEntry(itemStack);
        if (entry == null || entry.orePrefix != SusyOrePrefix.ballast) {
            return null;
        }
        return entry.material;
    }

    @Override
    public @Nullable BallastComponent createFromItemStack(@Nullable ItemStack itemStack) {
        Material material = getMaterial(itemStack);
        return material == null ? null : create(material);
    }

    public BallastComponent create(ItemStack itemStack) {
        Objects.requireNonNull(itemStack, "Ballast item stack must not be null");
        Material material = getMaterial(itemStack);
        if (material == null) {
            throw new IllegalArgumentException("Item stack is not a ballast component");
        }
        return create(material);
    }

    @Override
    protected BallastComponent createComponent() {
        return new BallastComponent(this);
    }
}
