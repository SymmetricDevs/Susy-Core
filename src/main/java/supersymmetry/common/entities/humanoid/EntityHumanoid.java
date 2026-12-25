package supersymmetry.common.entities.humanoid;

import java.util.Locale;
import java.util.regex.Pattern;

import net.minecraft.entity.EntityLiving;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import supersymmetry.client.renderer.handler.entity.HumanoidAnimationState;
import supersymmetry.client.renderer.handler.entity.HumanoidLocomotionState;
import supersymmetry.client.renderer.handler.entity.HumanoidTextureEffectState;

/**
 * Basic humanoid NPC entity.
 * This is meant to be used as a base class for fancy NPCs, or for development testing purposes. Entities share the
 * humanoid rig and geometry, and vary by synced texture variant and per-entity render scale. Authored GeckoLib clips
 * are used for full-body deaths and masked actions, with their discrete state synchronized through the entity data
 * manager.
 */
public class EntityHumanoid extends EntityLiving implements IAnimatable {

    /** Default texture variant used when none is specified. */
    public static final String DEFAULT_TEXTURE_VARIANT = "humanoid";

    /** Minimum allowed per-entity render scale multiplier. */
    public static final float MIN_ENTITY_SCALE = 0.125F;

    /** Maximum allowed per-entity render scale multiplier. */
    public static final float MAX_ENTITY_SCALE = 8.0F;

    /** Pattern matching allowed texture variant path characters. */
    private static final Pattern TEXTURE_VARIANT_PATTERN = Pattern.compile("[a-z0-9_./-]+");

    /** Synced texture variant name used to resolve this entity's texture. */
    private static final DataParameter<String> TEXTURE_VARIANT = EntityDataManager
            .createKey(EntityHumanoid.class, DataSerializers.STRING);

    /** Synced per-entity global render scale multiplier. */
    private static final DataParameter<Float> ENTITY_SCALE = EntityDataManager.createKey(EntityHumanoid.class,
            DataSerializers.FLOAT);

    /** Synced id of the classified death cause, encoded as a small byte. */
    private static final DataParameter<Byte> DEATH_CAUSE = EntityDataManager.createKey(EntityHumanoid.class,
            DataSerializers.BYTE);

    /** Synced selected death pool index, or {@code -1} before a death selection has been made. */
    private static final DataParameter<Byte> DEATH_ANIMATION_INDEX = EntityDataManager.createKey(EntityHumanoid.class,
            DataSerializers.BYTE);

    /** Synced numeric id of the active action, or {@code -1} when no action is active. */
    private static final DataParameter<Byte> ACTION_ID = EntityDataManager.createKey(EntityHumanoid.class,
            DataSerializers.BYTE);

    /** Synced byte sequence incremented on every action start so repeated actions restart on clients. */
    private static final DataParameter<Byte> ACTION_SEQUENCE = EntityDataManager.createKey(EntityHumanoid.class,
            DataSerializers.BYTE);

    /** NBT key storing the texture variant. */
    private static final String NBT_TEXTURE_VARIANT = "TextureVariant";

    /** NBT key storing the per-entity scale. */
    private static final String NBT_ENTITY_SCALE = "EntityScale";

    /**
     * NBT key enabling the debug locomotion loop.
     * When set to a nonzero boolean, the entity repeatedly moves forward, backward, left and right in body-local
     * directions, first at walking speed and then at running speed.
     */
    public static final String NBT_DEBUG_LOCOMOTION = "DebugLocomotion";

    /**
     * NBT key enabling the debug walking circle.
     * When set to a nonzero boolean, the entity walks around a circle of {@link #DEBUG_CIRCLE_RADIUS} blocks centred
     * beside its spawn position. Takes precedence over {@link #NBT_DEBUG_LOCOMOTION}.
     */
    public static final String NBT_DEBUG_CIRCLE_WALK = "DebugCircleWalk";

    /**
     * NBT key enabling the debug running circle.
     * When set to a nonzero boolean, the entity runs around a circle of {@link #DEBUG_CIRCLE_RADIUS} blocks centred
     * beside its spawn position. Takes precedence over {@link #NBT_DEBUG_CIRCLE_WALK} and
     * {@link #NBT_DEBUG_LOCOMOTION}.
     */
    public static final String NBT_DEBUG_CIRCLE_RUN = "DebugCircleRun";

    /** Radius in blocks of the debug circle locomotion paths. */
    private static final double DEBUG_CIRCLE_RADIUS = 5.0D;

    /** Distance in blocks travelled by each segment of the debug locomotion loop. */
    private static final double DEBUG_SEGMENT_DISTANCE = 10.0D;

    /** Movement speed in blocks per tick used by the walking segments of the debug locomotion loop. */
    private static final double DEBUG_WALK_SPEED = 0.07D;

    /** Movement speed in blocks per tick used by the running segments of the debug locomotion loop. */
    private static final double DEBUG_RUN_SPEED = 0.20D;

    /** Number of segments in one complete debug locomotion cycle. */
    private static final int DEBUG_SEGMENT_COUNT = 8;

    /** Entity collision width in blocks. */
    private static final float WIDTH = 0.6F;

    /** Entity collision height in blocks. */
    private static final float HEIGHT = 1.8F;

    /** Server-side action currently playing, or {@code null} when no action is active. */
    private HumanoidActionDefinition activeAction;

    /** Server-side world time at which the active action expires, or {@code -1} when no action is active. */
    private long actionExpirationWorldTime = -1L;

    /** Server-side byte sequence counter incremented whenever an action is started. */
    private byte actionSequenceCounter;

    /** Whether the debug locomotion loop is enabled through NBT. */
    private boolean debugLocomotion;

    /** Whether the debug locomotion position tracking has been initialized for this tick sequence. */
    private boolean debugLocomotionInitialized;

    /** Current segment of the debug locomotion loop, from {@code 0} to {@code 7}. */
    private int debugSegment;

    /** Distance already travelled in the current debug locomotion segment, in blocks. */
    private double debugSegmentTravelled;

    /** Entity X position at the end of the previous debug locomotion tick. */
    private double debugLastX;

    /** Entity Z position at the end of the previous debug locomotion tick. */
    private double debugLastZ;

    /** Whether the debug walking circle is enabled through NBT. */
    private boolean debugCircleWalk;

    /** Whether the debug running circle is enabled through NBT. */
    private boolean debugCircleRun;

    /** Whether the debug circle centre has been initialized for this tick sequence. */
    private boolean debugCircleInitialized;

    /** World X coordinate of the debug circle centre. */
    private double debugCircleCenterX;

    /** World Z coordinate of the debug circle centre. */
    private double debugCircleCenterZ;

    /** GeckoLib animation factory for the humanoid controllers. */
    private final AnimationFactory factory = new AnimationFactory(this);

    /** Client-side cached animation state, or {@code null} until first requested. */
    private transient HumanoidAnimationState clientAnimationState;

    /** Client-side cached locomotion state, or {@code null} until first requested. */
    private transient HumanoidLocomotionState clientLocomotionState;

    /** Client-side cached texture effect state, or {@code null} until first requested. */
    private transient HumanoidTextureEffectState clientTextureEffectState;

    /**
     * Creates a humanoid entity in the given world.
     *
     * @param worldIn the world the entity belongs to
     */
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
        this.dataManager.register(DEATH_CAUSE, (byte) 0);
        this.dataManager.register(DEATH_ANIMATION_INDEX, (byte) -1);
        this.dataManager.register(ACTION_ID, (byte) -1);
        this.dataManager.register(ACTION_SEQUENCE, (byte) 0);
    }

    /**
     * Registers the GeckoLib controllers for the authored death and action clip layers.
     *
     * @param animationData the entity's animation data
     */
    @Override
    public void registerControllers(AnimationData animationData) {
        animationData.addAnimationController(
                new AnimationController<EntityHumanoid>(this, "death", 0.0F, this::deathPredicate));
        animationData.addAnimationController(
                new AnimationController<EntityHumanoid>(this, "action", 0.0F, this::actionPredicate));
    }

    /**
     * Evaluates the authored death clip controller.
     * The controller resolves the latched death animation index against the ordered death pool and keeps the
     * selected clip requested until the entity is removed or revived.
     *
     * @param event the GeckoLib animation event
     * @return {@code CONTINUE} while a death clip is active, otherwise {@code STOP}
     */
    private PlayState deathPredicate(AnimationEvent<EntityHumanoid> event) {
        EntityHumanoid entity = event.getAnimatable();
        HumanoidAnimationState state = HumanoidAnimationState.get(entity);
        state.updateFromEntity(entity);
        if (!state.isDeathActive()) {
            return PlayState.STOP;
        }
        HumanoidDeathPool.Entry entry = entity.getDeathPool().resolveEntry(state.getDeathAnimationIndex());
        if (entry == null) {
            return PlayState.STOP;
        }
        event.getController().setAnimation(state.getDeathAnimationBuilder(entry.getClipName()));
        return PlayState.CONTINUE;
    }

    /**
     * Evaluates the authored action clip controller.
     * Action clips are suppressed while a death clip is active; repeated starts of the same action force a controller
     * reload so the clip restarts from the beginning.
     *
     * @param event the GeckoLib animation event
     * @return {@code CONTINUE} while an action is active, otherwise {@code STOP}
     */
    private PlayState actionPredicate(AnimationEvent<EntityHumanoid> event) {
        EntityHumanoid entity = event.getAnimatable();
        HumanoidAnimationState state = HumanoidAnimationState.get(entity);
        state.updateFromEntity(entity);
        if (state.isDeathActive()) {
            return PlayState.STOP;
        }
        HumanoidActionDefinition action = state.getActiveAction();
        if (action == null) {
            return PlayState.STOP;
        }
        if (state.consumeActionRestart()) {
            event.getController().markNeedsReload();
        }
        event.getController().setAnimation(state.getActionAnimationBuilder(action));
        return PlayState.CONTINUE;
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }

    /**
     * Returns the cached client-side animation state attached to this entity.
     *
     * @return the cached animation state, or {@code null} when it has not been created yet
     */
    public HumanoidAnimationState getClientAnimationState() {
        return this.clientAnimationState;
    }

    /**
     * Stores the client-side animation state attached to this entity.
     *
     * @param state the new cached animation state, or {@code null} to discard it
     */
    public void setClientAnimationState(HumanoidAnimationState state) {
        this.clientAnimationState = state;
    }

    /**
     * Returns the cached client-side locomotion state attached to this entity.
     *
     * @return the cached locomotion state, or {@code null} when it has not been created yet
     */
    public HumanoidLocomotionState getClientLocomotionState() {
        return this.clientLocomotionState;
    }

    /**
     * Stores the client-side locomotion state attached to this entity.
     *
     * @param state the new cached locomotion state, or {@code null} to discard it
     */
    public void setClientLocomotionState(HumanoidLocomotionState state) {
        this.clientLocomotionState = state;
    }

    /**
     * Returns the cached client-side texture effect state attached to this entity.
     *
     * @return the cached texture effect state, or {@code null} when it has not been created yet
     */
    public HumanoidTextureEffectState getClientTextureEffectState() {
        return this.clientTextureEffectState;
    }

    /**
     * Stores the client-side texture effect state attached to this entity.
     *
     * @param state the new cached texture effect state, or {@code null} to discard it
     */
    public void setClientTextureEffectState(HumanoidTextureEffectState state) {
        this.clientTextureEffectState = state;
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

    /**
     * Returns the synced per-entity render scale multiplier.
     *
     * @return the render scale multiplier
     */
    public float getEntityScale() {
        return this.dataManager.get(ENTITY_SCALE);
    }

    /**
     * Sets the synced per-entity render scale multiplier.
     *
     * @param scale the desired scale; non-finite values fall back to {@code 1} and values are clamped
     */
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

    /**
     * Returns the classified death cause synced for this entity.
     *
     * @return the classified death cause, or {@link HumanoidDeathCause#UNKNOWN} when unset or invalid
     */
    public HumanoidDeathCause getDeathCause() {
        return HumanoidDeathCause.fromId(this.dataManager.get(DEATH_CAUSE));
    }

    /**
     * Returns the server-selected death pool index synced for this entity.
     *
     * @return the death pool index, or {@code -1} before death selection
     */
    public int getDeathAnimationIndex() {
        return this.dataManager.get(DEATH_ANIMATION_INDEX);
    }

    /**
     * Returns the ordered death clip pool used for server selection and client resolution.
     *
     * @return the humanoid death pool
     */
    public HumanoidDeathPool getDeathPool() {
        return HumanoidDeathPool.shared();
    }

    /**
     * Returns the synced numeric id of the currently active action.
     *
     * @return the active action numeric id, or {@code -1} when no action is active
     */
    public int getSyncedActionId() {
        return this.dataManager.get(ACTION_ID);
    }

    /**
     * Returns the synced action start sequence used by clients to detect repeated starts of the same action.
     *
     * @return the signed byte action sequence value
     */
    public int getSyncedActionSequence() {
        return this.dataManager.get(ACTION_SEQUENCE);
    }

    /**
     * Starts an authored action on server side, replacing any active action.
     *
     * @param action the action definition to start
     * @return {@code true} when the action was started on the server
     */
    public boolean startAction(HumanoidActionDefinition action) {
        if (action == null || this.world == null || this.world.isRemote || this.dead || this.getHealth() <= 0.0F) {
            return false;
        }
        this.activeAction = action;
        this.actionExpirationWorldTime = this.world.getTotalWorldTime() + action.getDurationTicks();
        this.actionSequenceCounter = (byte) (this.actionSequenceCounter + 1);
        this.dataManager.set(ACTION_ID, (byte) action.getNumericId());
        this.dataManager.set(ACTION_SEQUENCE, this.actionSequenceCounter);
        return true;
    }

    /**
     * Returns whether this entity currently has an active server-side action.
     *
     * @return {@code true} when an action is active
     */
    public boolean isActionActive() {
        return this.activeAction != null;
    }

    /**
     * Clears the active action on server side and syncs the cleared action id to clients.
     */
    private void clearActiveAction() {
        this.activeAction = null;
        this.actionExpirationWorldTime = -1L;
        if (this.world != null && !this.world.isRemote) {
            this.dataManager.set(ACTION_ID, (byte) -1);
        }
    }

    /**
     * Updates server-side action expiry and any enabled debug locomotion behaviour before living update processing.
     * Expired actions are cleared so clients stop the authored action clip and fall back to the remaining layers.
     */
    @Override
    public void onLivingUpdate() {
        boolean debugCircle = this.debugCircleWalk || this.debugCircleRun;
        if (!this.world.isRemote && this.isEntityAlive()) {
            if (debugCircle) {
                this.prepareDebugCircle();
            } else if (this.debugLocomotion) {
                this.prepareDebugLocomotion();
            }
        }
        super.onLivingUpdate();
        if (!this.world.isRemote) {
            if (this.debugLocomotion && !debugCircle && this.isEntityAlive()) {
                this.advanceDebugLocomotion();
            }
            if (this.activeAction != null && this.world.getTotalWorldTime() >= this.actionExpirationWorldTime) {
                this.clearActiveAction();
            }
        }
    }

    /**
     * Steers the entity one step along a circle of {@link #DEBUG_CIRCLE_RADIUS} blocks centred beside its initial
     * position, turning its body and head to face the movement direction.
     * The circle uses the running speed when {@link #NBT_DEBUG_CIRCLE_RUN} is set, otherwise the walking speed.
     */
    private void prepareDebugCircle() {
        if (!this.debugCircleInitialized) {
            this.debugCircleInitialized = true;
            double yawRadians = Math.toRadians(this.rotationYaw);
            this.debugCircleCenterX = this.posX - DEBUG_CIRCLE_RADIUS * Math.cos(yawRadians);
            this.debugCircleCenterZ = this.posZ - DEBUG_CIRCLE_RADIUS * Math.sin(yawRadians);
        }
        double speed = this.debugCircleRun ? DEBUG_RUN_SPEED : DEBUG_WALK_SPEED;
        double angle = Math.atan2(this.posZ - this.debugCircleCenterZ,
                this.posX - this.debugCircleCenterX);
        double nextAngle = angle + speed / DEBUG_CIRCLE_RADIUS;
        double targetX = this.debugCircleCenterX + DEBUG_CIRCLE_RADIUS * Math.cos(nextAngle);
        double targetZ = this.debugCircleCenterZ + DEBUG_CIRCLE_RADIUS * Math.sin(nextAngle);
        this.motionX = targetX - this.posX;
        this.motionZ = targetZ - this.posZ;

        float yaw = MathHelper.wrapDegrees((float) Math.toDegrees(nextAngle));
        this.rotationYaw = yaw;
        this.rotationYawHead = yaw;
        this.renderYawOffset = yaw;
    }

    /**
     * Sets the body-relative velocity for the current segment of the debug locomotion loop.
     * The entity's body yaw is kept fixed so strafing and backpedaling are not turned into forward movement.
     */
    private void prepareDebugLocomotion() {
        if (!this.debugLocomotionInitialized) {
            this.debugLocomotionInitialized = true;
            this.debugSegment = 0;
            this.debugSegmentTravelled = 0.0D;
            this.debugLastX = this.posX;
            this.debugLastZ = this.posZ;
        }
        this.rotationYawHead = this.rotationYaw;
        this.renderYawOffset = this.rotationYaw;

        double yawRadians = Math.toRadians(this.rotationYaw);
        double forwardX = -Math.sin(yawRadians);
        double forwardZ = Math.cos(yawRadians);
        double leftX = Math.cos(yawRadians);
        double leftZ = Math.sin(yawRadians);
        double directionX;
        double directionZ;
        switch (this.debugSegment % 4) {
            case 0:
                directionX = forwardX;
                directionZ = forwardZ;
                break;
            case 1:
                directionX = -forwardX;
                directionZ = -forwardZ;
                break;
            case 2:
                directionX = leftX;
                directionZ = leftZ;
                break;
            case 3:
            default:
                directionX = -leftX;
                directionZ = -leftZ;
                break;
        }
        double speed = this.debugSegment < 4 ? DEBUG_WALK_SPEED : DEBUG_RUN_SPEED;
        this.motionX = directionX * speed;
        this.motionZ = directionZ * speed;
    }

    /**
     * Advances the debug locomotion loop by the distance actually moved since the previous tick.
     * Starting a new segment resets its travelled distance and keeps the entity's body facing unchanged.
     */
    private void advanceDebugLocomotion() {
        double deltaX = this.posX - this.debugLastX;
        double deltaZ = this.posZ - this.debugLastZ;
        this.debugLastX = this.posX;
        this.debugLastZ = this.posZ;
        this.debugSegmentTravelled += Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
        if (this.debugSegmentTravelled >= DEBUG_SEGMENT_DISTANCE) {
            this.debugSegment = (this.debugSegment + 1) % DEBUG_SEGMENT_COUNT;
            this.debugSegmentTravelled = 0.0D;
        }
    }

    /**
     * Classifies the lethal damage source and selects a death animation index on server side, then syncs both as
     * compact entity data values. Client-side status updates and duplicate calls do not overwrite the selection.
     *
     * @param cause the lethal damage source
     */
    @Override
    public void onDeath(DamageSource cause) {
        boolean wasDead = this.dead;
        super.onDeath(cause);
        if (!wasDead && this.dead && this.world != null && !this.world.isRemote) {
            this.clearActiveAction();
            HumanoidDeathCause classified = HumanoidDeathCause.fromDamageSource(cause);
            int selectedIndex = this.getDeathPool().selectIndex(this.world.rand, classified);
            this.dataManager.set(DEATH_CAUSE, (byte) classified.getId());
            this.dataManager.set(DEATH_ANIMATION_INDEX, (byte) selectedIndex);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setString(NBT_TEXTURE_VARIANT, this.getTextureVariant());
        compound.setFloat(NBT_ENTITY_SCALE, this.getEntityScale());
        if (this.debugLocomotion) {
            compound.setBoolean(NBT_DEBUG_LOCOMOTION, true);
        }
        if (this.debugCircleWalk) {
            compound.setBoolean(NBT_DEBUG_CIRCLE_WALK, true);
        }
        if (this.debugCircleRun) {
            compound.setBoolean(NBT_DEBUG_CIRCLE_RUN, true);
        }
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
        if (compound.hasKey(NBT_DEBUG_LOCOMOTION, Constants.NBT.TAG_ANY_NUMERIC)) {
            this.debugLocomotion = compound.getBoolean(NBT_DEBUG_LOCOMOTION);
            this.debugLocomotionInitialized = false;
        }
        if (compound.hasKey(NBT_DEBUG_CIRCLE_WALK, Constants.NBT.TAG_ANY_NUMERIC)) {
            this.debugCircleWalk = compound.getBoolean(NBT_DEBUG_CIRCLE_WALK);
            this.debugCircleInitialized = false;
        }
        if (compound.hasKey(NBT_DEBUG_CIRCLE_RUN, Constants.NBT.TAG_ANY_NUMERIC)) {
            this.debugCircleRun = compound.getBoolean(NBT_DEBUG_CIRCLE_RUN);
            this.debugCircleInitialized = false;
        }
    }
}
