package supersymmetry.client.renderer.handler.entity;

import java.util.Map;
import java.util.WeakHashMap;

import software.bernie.geckolib3.core.builder.AnimationBuilder;
import supersymmetry.common.entities.humanoid.EntityHumanoid;
import supersymmetry.common.entities.humanoid.HumanoidBoneMask;
import supersymmetry.common.entities.humanoid.HumanoidDeathPool;

/**
 * Per-entity client animation state used by humanoid authored clip controllers and the renderer.
 * State is latched from compact entity data manager values: the selected death animation index is latched once the
 * entity dies. Entries are stored in a weak-keyed map so they are released when the corresponding entity is removed
 * and garbage collected; values do not hold strong references to their entity key. The map is only consulted when an
 * entity does not yet carry its cached state reference, keeping synchronized map lookups off the render hot path.
 */
public final class HumanoidAnimationState {

    /** Weakly keyed per-entity animation states. */
    private static final Map<EntityHumanoid, HumanoidAnimationState> STATES = new WeakHashMap<>();

    /** Whether the death state has been initialized from the entity. */
    private boolean deathInitialized;

    /** Whether the entity is currently playing its latched authored death clip. */
    private boolean deathActive;

    /** Latched death pool index; invalid values resolve to the first death clip. */
    private int deathAnimationIndex = -1;

    /** Whether a non-negative death pool index has already been latched. */
    private boolean deathIndexLatched;

    /** Clip name backing {@link #cachedDeathBuilder}. */
    private String cachedDeathClipName;

    /** Cached GeckoLib builder for the active death clip. */
    private AnimationBuilder cachedDeathBuilder;

    /**
     * Returns the client animation state for an entity, creating it on first use.
     *
     * @param entity the humanoid entity
     * @return the per-entity animation state
     */
    public static HumanoidAnimationState get(EntityHumanoid entity) {
        HumanoidAnimationState state = entity.getClientAnimationState();
        if (state != null) {
            return state;
        }
        synchronized (STATES) {
            state = STATES.computeIfAbsent(entity, key -> new HumanoidAnimationState());
        }
        entity.setClientAnimationState(state);
        return state;
    }

    /**
     * Removes the cached state for an entity.
     *
     * @param entity the entity whose state should be discarded
     */
    public static void remove(EntityHumanoid entity) {
        if (entity != null) {
            entity.setClientAnimationState(null);
        }
        synchronized (STATES) {
            STATES.remove(entity);
        }
    }

    /**
     * Discards all cached per-entity animation states, for example when a client world unloads.
     */
    public static void clearAll() {
        synchronized (STATES) {
            for (EntityHumanoid entity : STATES.keySet()) {
                entity.setClientAnimationState(null);
            }
            STATES.clear();
        }
    }

    /**
     * Refreshes the latched death state from the entity's synced values.
     * Repeated calls within the same tick are idempotent. Once the death pool index has been latched it is kept
     * until the entity is revived, while a still-missing index is upgraded as soon as a valid value arrives.
     *
     * @param entity the humanoid entity
     */
    public void updateFromEntity(EntityHumanoid entity) {
        boolean alive = entity.isEntityAlive() && entity.getHealth() > 0.0F;
        int syncedDeathIndex = entity.getDeathAnimationIndex();
        if (!this.deathInitialized) {
            this.deathInitialized = true;
            if (!alive) {
                this.beginDeath(syncedDeathIndex);
            }
        } else if (alive) {
            if (this.deathActive) {
                this.resetDeath();
            }
        } else if (!this.deathActive) {
            this.beginDeath(syncedDeathIndex);
        } else if (!this.deathIndexLatched && syncedDeathIndex >= 0) {
            this.deathAnimationIndex = syncedDeathIndex;
            this.deathIndexLatched = true;
            this.cachedDeathClipName = null;
            this.cachedDeathBuilder = null;
        }
    }

    /**
     * Latches the death state and selected death animation index from the entity's synced data.
     *
     * @param syncedDeathIndex the synced death pool index, or {@code -1} when not yet received
     */
    private void beginDeath(int syncedDeathIndex) {
        this.deathActive = true;
        this.deathAnimationIndex = syncedDeathIndex;
        this.deathIndexLatched = syncedDeathIndex >= 0;
        this.cachedDeathClipName = null;
        this.cachedDeathBuilder = null;
    }

    /**
     * Clears the latched death state after the entity is revived.
     */
    private void resetDeath() {
        this.deathActive = false;
        this.deathAnimationIndex = -1;
        this.deathIndexLatched = false;
        this.cachedDeathClipName = null;
        this.cachedDeathBuilder = null;
    }

    /**
     * Returns whether the entity is currently playing an authored death clip.
     *
     * @return {@code true} when the death clip layer is active
     */
    public boolean isDeathActive() {
        return this.deathActive;
    }

    /**
     * Returns whether the given death pool contains a clip for the latched death animation index.
     *
     * @param deathPool the ordered death pool
     * @return {@code true} when a death clip can be resolved from the pool
     */
    public boolean hasDeathClip(HumanoidDeathPool deathPool) {
        if (!this.deathActive) {
            return false;
        }
        HumanoidDeathPool pool = deathPool == null ? HumanoidDeathPool.shared() : deathPool;
        return pool.resolveEntry(this.deathAnimationIndex) != null;
    }

    /**
     * Returns the latched death pool index.
     *
     * @return the latched death animation index, or {@code -1} when no valid index has been seen
     */
    public int getDeathAnimationIndex() {
        return this.deathAnimationIndex;
    }

    /**
     * Returns the cached GeckoLib builder for a death clip, creating it if the clip changed.
     *
     * @param clipName the resolved death clip name
     * @return the animation builder for the clip
     */
    public AnimationBuilder getDeathAnimationBuilder(String clipName) {
        if (this.cachedDeathBuilder == null || !clipName.equals(this.cachedDeathClipName)) {
            this.cachedDeathClipName = clipName;
            this.cachedDeathBuilder = new AnimationBuilder().playAndHold(clipName);
        }
        return this.cachedDeathBuilder;
    }

    /**
     * Returns the bone ownership mask for the currently active authored death clip layer.
     * Full-body death clips own every rig bone and therefore suspend lower-priority layers.
     *
     * @param deathPool the ordered death pool used to resolve the death entry mask
     * @return the owned bone mask, or {@link HumanoidBoneMask#NONE} when no authored death clip is active
     */
    public HumanoidBoneMask getOwnedBoneMask(HumanoidDeathPool deathPool) {
        if (this.deathActive) {
            HumanoidDeathPool pool = deathPool == null ? HumanoidDeathPool.shared() : deathPool;
            HumanoidDeathPool.Entry entry = pool.resolveEntry(this.deathAnimationIndex);
            return entry == null ? HumanoidBoneMask.NONE : entry.getOwnershipMask();
        }
        return HumanoidBoneMask.NONE;
    }
}
