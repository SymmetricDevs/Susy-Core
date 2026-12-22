package supersymmetry.common.warfare.ammunition;

import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

import gregtech.api.GregTechAPI;
import gregtech.api.unification.material.Material;
import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadFactory;

/**
 * Reads and writes the design NBT stored on warhead blueprint items.
 * <p>
 * A blueprint stores the schema version, a display name, the serialized payload design, the
 * selected fuze item and its configuration value, and the casing material key. Derived profiles,
 * costs, and material properties are never stored on the blueprint; they are recomputed from the
 * stored design when needed.
 */
public final class WarheadBlueprintData {

    /** NBT key holding the blueprint compound on the item stack. */
    public static final String NBT_BLUEPRINT = "warhead_blueprint";
    /** NBT key holding the blueprint schema version. */
    public static final String NBT_SCHEMA_VERSION = "schema_version";
    /** Current blueprint schema version written by {@link #write}. */
    public static final int CURRENT_SCHEMA_VERSION = 1;
    /** NBT key holding the blueprint display name. */
    public static final String NBT_NAME = "name";
    /** NBT key holding the serialized payload design. */
    public static final String NBT_PAYLOAD = "payload";
    /** NBT key holding the selected fuze item. */
    public static final String NBT_FUZE = "fuze";
    /** NBT key holding the fuze configuration value. */
    public static final String NBT_FUZE_VALUE = "fuze_value";
    /** NBT key holding the casing material registry key. */
    public static final String NBT_CASING = "casing";

    private WarheadBlueprintData() {}

    /**
     * Writes a complete blueprint design to an item stack, preserving unrelated item NBT.
     *
     * @param stack      blueprint item stack
     * @param name       blueprint display name
     * @param payload    payload design to store
     * @param fuze       selected fuze item, or {@code null} for none
     * @param fuzeValue  fuze configuration value
     * @param casing     casing material, or {@code null} for none
     * @throws NullPointerException if {@code stack}, {@code name}, or {@code payload} is {@code null}
     */
    public static void write(ItemStack stack, String name, Payload payload, @Nullable ItemStack fuze,
                             int fuzeValue, @Nullable Material casing) {
        Objects.requireNonNull(stack, "Blueprint item stack must not be null");
        Objects.requireNonNull(name, "Blueprint name must not be null");
        Objects.requireNonNull(payload, "Blueprint payload must not be null");

        NBTTagCompound root = stack.getTagCompound();
        if (root == null) {
            root = new NBTTagCompound();
            stack.setTagCompound(root);
        }

        NBTTagCompound blueprint = new NBTTagCompound();
        blueprint.setInteger(NBT_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION);
        blueprint.setString(NBT_NAME, name);
        blueprint.setTag(NBT_PAYLOAD, payload.serializeNBT());
        if (fuze != null && !fuze.isEmpty()) {
            blueprint.setTag(NBT_FUZE, fuze.writeToNBT(new NBTTagCompound()));
        }
        blueprint.setInteger(NBT_FUZE_VALUE, Math.max(0, fuzeValue));
        if (casing != null) {
            blueprint.setString(NBT_CASING, casing.getRegistryName());
        }
        root.setTag(NBT_BLUEPRINT, blueprint);
    }

    /**
     * @param stack blueprint item stack
     * @return the blueprint compound, or {@code null} if the stack is not an encoded blueprint
     */
    public static @Nullable NBTTagCompound getBlueprintTag(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTagCompound()) {
            return null;
        }
        NBTTagCompound root = stack.getTagCompound();
        if (root == null || !root.hasKey(NBT_BLUEPRINT, Constants.NBT.TAG_COMPOUND)) {
            return null;
        }
        return root.getCompoundTag(NBT_BLUEPRINT);
    }

    /**
     * @param stack blueprint item stack
     * @return {@code true} if the stack carries a blueprint compound
     */
    public static boolean isEncoded(ItemStack stack) {
        return getBlueprintTag(stack) != null;
    }

    /**
     * Reconstructs the payload design stored on a blueprint item.
     *
     * @param stack blueprint item stack
     * @return the reconstructed payload design
     * @throws IllegalArgumentException if the blueprint is missing, malformed, or uses an
     *                                  unsupported schema version
     */
    public static Payload readPayload(ItemStack stack) {
        NBTTagCompound blueprint = requireBlueprintTag(stack);
        if (!blueprint.hasKey(NBT_SCHEMA_VERSION, Constants.NBT.TAG_INT)) {
            throw new IllegalArgumentException("Blueprint NBT is missing its schema version");
        }
        int schemaVersion = blueprint.getInteger(NBT_SCHEMA_VERSION);
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported blueprint schema version " + schemaVersion +
                    ", expected " + CURRENT_SCHEMA_VERSION);
        }
        if (!blueprint.hasKey(NBT_PAYLOAD, Constants.NBT.TAG_COMPOUND)) {
            throw new IllegalArgumentException("Blueprint NBT is missing its payload design");
        }
        return PayloadFactory.readFromNbt(blueprint.getCompoundTag(NBT_PAYLOAD));
    }

    /**
     * @param stack blueprint item stack
     * @return the stored display name, or an empty string if absent
     */
    public static String getName(ItemStack stack) {
        NBTTagCompound blueprint = getBlueprintTag(stack);
        if (blueprint == null || !blueprint.hasKey(NBT_NAME, Constants.NBT.TAG_STRING)) {
            return "";
        }
        return blueprint.getString(NBT_NAME);
    }

    /**
     * @param stack blueprint item stack
     * @return the stored fuze item, or {@code null} if absent or empty
     */
    public static @Nullable ItemStack getFuze(ItemStack stack) {
        NBTTagCompound blueprint = getBlueprintTag(stack);
        if (blueprint == null || !blueprint.hasKey(NBT_FUZE, Constants.NBT.TAG_COMPOUND)) {
            return null;
        }
        ItemStack fuze = new ItemStack(blueprint.getCompoundTag(NBT_FUZE));
        return fuze.isEmpty() ? null : fuze;
    }

    /**
     * @param stack blueprint item stack
     * @return the stored fuze configuration value, or zero if absent
     */
    public static int getFuzeValue(ItemStack stack) {
        NBTTagCompound blueprint = getBlueprintTag(stack);
        if (blueprint == null || !blueprint.hasKey(NBT_FUZE_VALUE, Constants.NBT.TAG_INT)) {
            return 0;
        }
        return Math.max(0, blueprint.getInteger(NBT_FUZE_VALUE));
    }

    /**
     * @param stack blueprint item stack
     * @return the stored casing material registry key, or {@code null} if absent or empty
     */
    public static @Nullable String getCasingMaterialKey(ItemStack stack) {
        NBTTagCompound blueprint = getBlueprintTag(stack);
        if (blueprint == null || !blueprint.hasKey(NBT_CASING, Constants.NBT.TAG_STRING)) {
            return null;
        }
        String key = blueprint.getString(NBT_CASING);
        return key.isEmpty() ? null : key;
    }

    /**
     * Resolves the casing material stored on a blueprint item.
     *
     * @param stack blueprint item stack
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

    private static NBTTagCompound requireBlueprintTag(ItemStack stack) {
        Objects.requireNonNull(stack, "Blueprint item stack must not be null");
        NBTTagCompound blueprint = getBlueprintTag(stack);
        if (blueprint == null) {
            throw new IllegalArgumentException("Blueprint item stack has no blueprint NBT");
        }
        return blueprint;
    }
}
