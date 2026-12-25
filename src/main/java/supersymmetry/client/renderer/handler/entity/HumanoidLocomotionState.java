package supersymmetry.client.renderer.handler.entity;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.util.math.MathHelper;

import supersymmetry.common.entities.humanoid.EntityHumanoid;

/**
 * Per-entity client-side locomotion state derived from position deltas.
 * Position changes are sampled once per client entity tick, projected onto the entity's body-facing basis and smoothed
 * for continuous blending. The gait phase advances by distance travelled in model space, divided by the current
 * stride length, so foot contact stays synchronized with ground speed. Entries are stored in a weak-keyed map and do
 * not hold strong references to entities; the map is cleared when a client world unloads. The map is only consulted
 * when an entity does not yet carry its cached state reference, keeping synchronized map lookups off the render hot
 * path.
 */
public final class HumanoidLocomotionState {

    /** Weakly keyed per-entity locomotion states. */
    private static final Map<EntityHumanoid, HumanoidLocomotionState> STATES = new WeakHashMap<>();

    /** Fraction of the remaining velocity error removed each tick while smoothing sampled movement. */
    private static final float VELOCITY_SMOOTHING = 0.35F;

    /** Movement speed, in blocks per tick, at which running fully replaces walking. */
    private static final float RUN_SPEED_START = 0.10F;

    /** Movement speed, in blocks per tick, at which the run blend reaches full strength. */
    private static final float RUN_SPEED_END = 0.16F;

    /** Maximum block distance treated as normal movement in one tick before resynchronizing. */
    private static final double TELEPORT_DISTANCE_PER_TICK = 0.60D;

    /** Extra block distance allowance added to the teleport threshold for multi-tick samples. */
    private static final double TELEPORT_DISTANCE_MARGIN = 1.0D;

    /** Maximum elapsed ticks processed in one sample before resynchronizing. */
    private static final int MAX_SAMPLE_ELAPSED_TICKS = 8;

    /** Whether the state has captured an initial position sample. */
    private boolean initialized;

    /** Entity tick count at the last processed sample. */
    private int lastSampleTick;

    /** World X position at the last processed sample. */
    private double lastX;

    /** World Z position at the last processed sample. */
    private double lastZ;

    /** Smoothed forward velocity, in blocks per tick, before the latest sample. */
    private float previousForward;

    /** Smoothed strafe velocity, in blocks per tick, before the latest sample. */
    private float previousStrafe;

    /** Smoothed forward velocity, in blocks per tick, at the latest sample. */
    private float forward;

    /** Smoothed strafe velocity, in blocks per tick, at the latest sample. */
    private float strafe;

    /** Wrapped gait phase, in cycles, before the latest sample. */
    private float previousPhase;

    /** Wrapped gait phase, in cycles, at the latest sample. */
    private float phase;

    /** Unwrapped gait phase advance, in cycles, from the previous sample to the latest sample. */
    private float phaseDelta;

    /**
     * Returns the client locomotion state for an entity, creating it on first use.
     *
     * @param entity the humanoid entity
     * @return the per-entity locomotion state
     */
    public static HumanoidLocomotionState get(EntityHumanoid entity) {
        HumanoidLocomotionState state = entity.getClientLocomotionState();
        if (state != null) {
            return state;
        }
        synchronized (STATES) {
            state = STATES.computeIfAbsent(entity, key -> new HumanoidLocomotionState());
        }
        entity.setClientLocomotionState(state);
        return state;
    }

    /**
     * Removes the cached locomotion state for an entity.
     *
     * @param entity the entity whose state should be discarded
     */
    public static void remove(EntityHumanoid entity) {
        if (entity != null) {
            entity.setClientLocomotionState(null);
        }
        synchronized (STATES) {
            STATES.remove(entity);
        }
    }

    /**
     * Discards all cached per-entity locomotion states, for example when a client world unloads.
     */
    public static void clearAll() {
        synchronized (STATES) {
            for (EntityHumanoid entity : STATES.keySet()) {
                entity.setClientLocomotionState(null);
            }
            STATES.clear();
        }
    }

    /**
     * Samples movement for one entity tick and advances the distance-driven gait phase.
     * Calls on the same entity tick are ignored so the state is independent of how often the entity is rendered.
     *
     * @param entity the rendered humanoid entity
     * @param rig    the resolved rig profile supplying gait stride defaults
     */
    public void updateFromEntity(EntityHumanoid entity, HumanoidRigProfile rig) {
        if (entity == null) {
            return;
        }
        int currentTick = entity.ticksExisted;
        double currentX = entity.posX;
        double currentZ = entity.posZ;
        if (!this.initialized) {
            this.initialized = true;
            this.lastSampleTick = currentTick;
            this.lastX = currentX;
            this.lastZ = currentZ;
            this.previousForward = 0.0F;
            this.forward = 0.0F;
            this.previousStrafe = 0.0F;
            this.strafe = 0.0F;
            this.previousPhase = 0.0F;
            this.phase = 0.0F;
            this.phaseDelta = 0.0F;
            return;
        }
        if (currentTick == this.lastSampleTick) {
            return;
        }
        int elapsed = currentTick - this.lastSampleTick;
        double deltaX = currentX - this.lastX;
        double deltaZ = currentZ - this.lastZ;
        this.lastX = currentX;
        this.lastZ = currentZ;
        this.lastSampleTick = currentTick;
        double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
        if (elapsed <= 0 || elapsed > MAX_SAMPLE_ELAPSED_TICKS ||
                distance > TELEPORT_DISTANCE_PER_TICK * elapsed + TELEPORT_DISTANCE_MARGIN) {
            this.previousForward = 0.0F;
            this.forward = 0.0F;
            this.previousStrafe = 0.0F;
            this.strafe = 0.0F;
            this.previousPhase = this.phase;
            this.phaseDelta = 0.0F;
            return;
        }

        float yawRadians = (float) Math.toRadians(entity.renderYawOffset);
        float sinYaw = MathHelper.sin(yawRadians);
        float cosYaw = MathHelper.cos(yawRadians);
        double forwardBlocks = (-deltaX * sinYaw + deltaZ * cosYaw) / elapsed;
        double strafeBlocks = (-deltaX * cosYaw - deltaZ * sinYaw) / elapsed;
        float alpha = 1.0F - (float) Math.pow(1.0F - VELOCITY_SMOOTHING, elapsed);
        this.previousForward = this.forward;
        this.previousStrafe = this.strafe;
        this.forward += ((float) forwardBlocks - this.forward) * alpha;
        this.strafe += ((float) strafeBlocks - this.strafe) * alpha;

        this.previousPhase = this.phase;
        this.phaseDelta = 0.0F;
        if (distance > 0.0D && rig != null && rig.isValid()) {
            HumanoidRigProfile.GaitDefaults gait = rig.getGaitDefaults();
            float speed = (float) Math.sqrt(this.forward * this.forward + this.strafe * this.strafe);
            float runWeight = smoothstep(RUN_SPEED_START, RUN_SPEED_END, speed);
            float stride = gait.getWalkStrideLength() +
                    (gait.getRunStrideLength() - gait.getWalkStrideLength()) * runWeight;
            if (stride > 0.0F) {
                float renderScale = HumanoidRenderer.BASE_SCALE * entity.getEntityScale();
                float unitsPerBlock = renderScale > 1.0E-4F ? 16.0F / renderScale : 16.0F;
                float distanceUnits = (float) distance * unitsPerBlock;
                float advance = distanceUnits / stride;
                this.phase = wrapPhase(this.phase + advance);
                this.phaseDelta = advance;
            }
        }
    }

    /**
     * Returns the interpolated forward movement speed in blocks per tick.
     *
     * @param partialTicks the render partial tick time
     * @return the forward speed, positive when moving in the body-facing direction
     */
    public float getForward(float partialTicks) {
        float partial = MathHelper.clamp(partialTicks, 0.0F, 1.0F);
        return this.previousForward + (this.forward - this.previousForward) * partial;
    }

    /**
     * Returns the interpolated lateral movement speed in blocks per tick.
     *
     * @param partialTicks the render partial tick time
     * @return the strafe speed, positive toward the rig's positive-X side
     */
    public float getStrafe(float partialTicks) {
        float partial = MathHelper.clamp(partialTicks, 0.0F, 1.0F);
        return this.previousStrafe + (this.strafe - this.previousStrafe) * partial;
    }

    /**
     * Returns the interpolated gait phase in cycles.
     *
     * @param partialTicks the render partial tick time
     * @return the wrapped gait phase in the range {@code [0, 1)}
     */
    public float getPhase(float partialTicks) {
        float partial = MathHelper.clamp(partialTicks, 0.0F, 1.0F);
        return wrapPhase(this.previousPhase + this.phaseDelta * partial);
    }

    /**
     * Applies a smooth Hermite interpolation between two edges.
     *
     * @param edge0 the lower edge
     * @param edge1 the upper edge
     * @param value the value to interpolate
     * @return the smooth-step result in the range {@code [0, 1]}
     */
    public static float smoothstep(float edge0, float edge1, float value) {
        if (edge1 <= edge0) {
            return value >= edge1 ? 1.0F : 0.0F;
        }
        float t = MathHelper.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /**
     * Wraps a gait phase into the range {@code [0, 1)}.
     *
     * @param value the phase value to wrap
     * @return the wrapped phase
     */
    private static float wrapPhase(float value) {
        float wrapped = value % 1.0F;
        return wrapped < 0.0F ? wrapped + 1.0F : wrapped;
    }
}
