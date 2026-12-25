package supersymmetry.common.entities.humanoid;

import java.util.Locale;
import java.util.regex.Pattern;

import net.minecraft.entity.EntityLiving;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;

/**
 * Basic humanoid NPC entity.
 * This is meant to be used as a base class for fancy NPCs, or for development testing purposes. Entities share the
 * humanoid rig and geometry, and vary by synced texture variant and per-entity render scale.
 */
public class EntityHumanoid extends EntityLiving implements IAnimatable {

    /** Default texture variant used when none is specified. */
    public static final String DEFAULT_TEXTURE_VARIANT = "humanoid";
    public static final float MIN_ENTITY_SCALE = 0.125F;
    public static final float MAX_ENTITY_SCALE = 8.0F;
    /** Pattern matching allowed texture variant path characters. */
    private static final Pattern TEXTURE_VARIANT_PATTERN = Pattern.compile("[a-z0-9_./-]+");
    /** Synced texture variant name used to resolve this entity's texture. */
    private static final DataParameter<String> TEXTURE_VARIANT = EntityDataManager
            .createKey(EntityHumanoid.class, DataSerializers.STRING);
    /** Synced per-entity global render scale multiplier. */
    private static final DataParameter<Float> ENTITY_SCALE = EntityDataManager.createKey(EntityHumanoid.class,
            DataSerializers.FLOAT);
    private static final String NBT_TEXTURE_VARIANT = "TextureVariant";
    private static final String NBT_ENTITY_SCALE = "EntityScale";
    private static final float WIDTH = 0.6F;
    private static final float HEIGHT = 1.8F;
    private final AnimationFactory factory = new AnimationFactory(this);

    public EntityHumanoid(World worldIn) {
        super(worldIn);
        this.setSize(WIDTH, HEIGHT);
        this.enablePersistence();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(TEXTURE_VARIANT, DEFAULT_TEXTURE_VARIANT);
        this.dataManager.register(ENTITY_SCALE, 1.0F);
    }

    @Override
    public void registerControllers(AnimationData animationData) {}

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }

    /**
     * Returns the synced texture variant used to resolve this entity's texture.
     *
     * @return the normalized texture variant name
     */
    public String getTextureVariant() {
        return this.dataManager.get(TEXTURE_VARIANT);
    }

    /**
     * Sets the synced texture variant used to resolve this entity's texture.
     *
     * @param variant the desired texture variant; invalid values fall back to {@link #DEFAULT_TEXTURE_VARIANT}
     */
    public void setTextureVariant(String variant) {
        this.dataManager.set(TEXTURE_VARIANT, normalizeTextureVariant(variant));
    }

    /**
     * Normalizes a texture variant name for use as a safe resource path under the humanoid texture directory.
     *
     * @param variant the raw variant name
     * @return the normalized variant, or {@link #DEFAULT_TEXTURE_VARIANT} when invalid
     */
    public static String normalizeTextureVariant(String variant) {
        if (variant == null) {
            return DEFAULT_TEXTURE_VARIANT;
        }
        String normalized = variant.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.startsWith("/") || normalized.endsWith("/") ||
                normalized.contains("..") || !TEXTURE_VARIANT_PATTERN.matcher(normalized).matches()) {
            return DEFAULT_TEXTURE_VARIANT;
        }
        return normalized;
    }

    public float getEntityScale() {
        return this.dataManager.get(ENTITY_SCALE);
    }

    public void setEntityScale(float scale) {
        this.dataManager.set(ENTITY_SCALE, sanitizeEntityScale(scale));
    }

    /**
     * Normalizes a per-entity render scale into the supported range.
     *
     * @param scale the raw scale value
     * @return the normalized scale, or {@code 1} for non-finite input
     */
    public static float sanitizeEntityScale(float scale) {
        if (!Float.isFinite(scale)) {
            return 1.0F;
        }
        return MathHelper.clamp(scale, MIN_ENTITY_SCALE, MAX_ENTITY_SCALE);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setString(NBT_TEXTURE_VARIANT, this.getTextureVariant());
        compound.setFloat(NBT_ENTITY_SCALE, this.getEntityScale());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        if (compound.hasKey(NBT_TEXTURE_VARIANT, Constants.NBT.TAG_STRING)) {
            this.setTextureVariant(compound.getString(NBT_TEXTURE_VARIANT));
        }
        if (compound.hasKey(NBT_ENTITY_SCALE, Constants.NBT.TAG_ANY_NUMERIC)) {
            this.setEntityScale(compound.getFloat(NBT_ENTITY_SCALE));
        }
    }
}
