package supersymmetry.common.warfare.ammunition;

import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

import gregtech.api.GregTechAPI;
import gregtech.api.unification.material.Material;
import supersymmetry.api.unification.material.properties.DensityProperty;
import supersymmetry.api.unification.material.properties.SuSyMaterialProperties;
import supersymmetry.api.util.SusyUnits;
import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadFactory;

/**
 * Reads and writes the design NBT stored on assembled shell items.
 * <p>
 * A shell item stores the serialized payload under {@value #NBT_PAYLOAD} and the casing material
 * registry key under {@value #NBT_CASING_MATERIAL}. Derived stats, costs, and material properties
 * are never stored on the item; they are recomputed from the stored design when needed.
 */
public final class ShellItemData {

    /** NBT key holding the serialized payload compound. */
    public static final String NBT_PAYLOAD = "payload";
    /** NBT key holding the casing material registry key. */
    public static final String NBT_CASING_MATERIAL = "casing";

    private ShellItemData() {}

    /**
     * Writes a payload and casing material to a shell item stack, preserving any unrelated item
     * NBT.
     *
     * @param stack          shell item stack
     * @param payload        payload to store
     * @param casingMaterial casing material to store
     * @throws NullPointerException if any argument is {@code null}
     */
    public static void write(ItemStack stack, Payload payload, Material casingMaterial) {
        Objects.requireNonNull(stack, "Shell item stack must not be null");
        Objects.requireNonNull(payload, "Shell payload must not be null");
        Objects.requireNonNull(casingMaterial, "Shell casing material must not be null");
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setTag(NBT_PAYLOAD, payload.serializeNBT());
        tag.setString(NBT_CASING_MATERIAL, casingMaterial.getRegistryName());
    }

    /**
     * @param stack shell item stack
     * @return the stored payload compound, or {@code null} if the stack has no payload NBT
     */
    public static @Nullable NBTTagCompound getPayloadTag(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTagCompound()) {
            return null;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(NBT_PAYLOAD, Constants.NBT.TAG_COMPOUND)) {
            return null;
        }
        return tag.getCompoundTag(NBT_PAYLOAD);
    }

    /**
     * Reconstructs the payload stored on a shell item stack.
     *
     * @param stack shell item stack
     * @return the reconstructed payload
     * @throws NullPointerException     if {@code stack} is {@code null}
     * @throws IllegalArgumentException if the stack has no payload NBT or the stored payload is
     *                                  malformed or unsupported
     */
    public static Payload readPayload(ItemStack stack) {
        Objects.requireNonNull(stack, "Shell item stack must not be null");
        NBTTagCompound payloadTag = getPayloadTag(stack);
        if (payloadTag == null) {
            throw new IllegalArgumentException("Shell item stack has no payload NBT");
        }
        return PayloadFactory.readFromNbt(payloadTag);
    }

    /**
     * @param stack shell item stack
     * @return the stored casing material registry key, or {@code null} if absent or empty
     */
    public static @Nullable String getCasingMaterialKey(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTagCompound()) {
            return null;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(NBT_CASING_MATERIAL, Constants.NBT.TAG_STRING)) {
            return null;
        }
        String key = tag.getString(NBT_CASING_MATERIAL);
        return key.isEmpty() ? null : key;
    }

    /**
     * Resolves the casing material stored on a shell item stack.
     *
     * @param stack shell item stack
     * @return the resolved casing material, or {@code null} if the key is missing, malformed, or
     *         unregistered
     */
    public static @Nullable Material getCasingMaterial(ItemStack stack) {
        String key = getCasingMaterialKey(stack);
        if (key == null) {
            return null;
        }
        try {
            new ResourceLocation(key);
        } catch (RuntimeException e) {
            return null;
        }
        return GregTechAPI.materialManager.getMaterial(key);
    }

    /**
     * Computes the casing mass from the envelope's wall volume and the casing material's density.
     *
     * @param envelope       payload envelope supplying the casing wall volume
     * @param casingMaterial casing material
     * @return casing mass in kilograms
     * @throws NullPointerException  if any argument is {@code null}
     * @throws IllegalStateException if the casing material has no usable density property
     */
    public static double getCasingMassKilograms(PayloadEnvelope envelope, Material casingMaterial) {
        Objects.requireNonNull(envelope, "Payload envelope must not be null");
        Objects.requireNonNull(casingMaterial, "Casing material must not be null");
        DensityProperty density = SuSyMaterialProperties.getDensity(casingMaterial);
        if (density == null) {
            throw new IllegalStateException("Casing material '" + casingMaterial.getRegistryName() +
                    "' has no density property");
        }
        double densityValue = density.getDensity();
        if (!Double.isFinite(densityValue) || densityValue <= 0.0D) {
            throw new IllegalStateException("Casing material '" + casingMaterial.getRegistryName() +
                    "' has an invalid density");
        }
        return SusyUnits.massKilograms(densityValue, envelope.getCasingWallVolumeCubicMetres());
    }
}
