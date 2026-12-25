package supersymmetry.client.renderer.handler.entity;

import java.util.Map;
import java.util.WeakHashMap;

import software.bernie.geckolib3.core.builder.AnimationBuilder;
import supersymmetry.common.entities.humanoid.EntityHumanoid;
import supersymmetry.common.entities.humanoid.HumanoidActionDefinition;
import supersymmetry.common.entities.humanoid.HumanoidActions;
import supersymmetry.common.entities.humanoid.HumanoidBoneMask;
import supersymmetry.common.entities.humanoid.HumanoidDeathPool;

/**
 * Per-entity client animation state used by humanoid authored clip controllers and the renderer.
 * State is latched from compact entity data manager values: the selected death animation index is latched once the
 * entity dies, and the active action is updated when the synced action id or sequence changes. Entries are stored in a
 * weak-keyed map so they are released when the corresponding entity is removed and garbage collected; values do not
 * hold strong references to their entity key. The map is only consulted when an entity does not yet carry its cached
 * state reference, keeping synchronized map lookups off the render hot path.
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

    /** Whether the action state has been initialized from the entity. */
    private boolean actionInitialized;

    /** Last observed action sequence value used to detect restarts of the same action. */
    private int observedActionSequence;

    /** Last observed synced numeric action id, or {@code -1} when no action is active. */
    private int observedActionId = -1;

    /** Resolved active action definition, or {@code null} when no action is active. */
    private HumanoidActionDefinition activeAction;

    /** Whether the action controller should reload the current action on its next predicate call. */
    private boolean actionRestartPending;

    /** Definition backing {@link #cachedActionBuilder}. */
    private HumanoidActionDefinition cachedActionDefinition;

    /** Cached GeckoLib builder for the active action clip. */
    private AnimationBuilder cachedActionBuilder;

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
     * Refreshes the latched death and action state from the entity's synced values.
     * Repeated calls within the same tick are idempotent; transition flags such as {@link #actionRestartPending}
     * are only set when the synced state actually changes. Once the death pool index has been latched it is kept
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

        int syncedActionId = entity.getSyncedActionId();
        int syncedSequence = entity.getSyncedActionSequence();
        if (!this.actionInitialized) {
            this.actionInitialized = true;
            this.observedActionId = syncedActionId;
            this.observedActionSequence = syncedSequence;
            this.activeAction = alive ? HumanoidActions.getByNumericId(syncedActionId) : null;
        } else if (syncedActionId != this.observedActionId ||
                syncedSequence != this.observedActionSequence) {
            this.observedActionId = syncedActionId;
            this.observedActionSequence = syncedSequence;
            HumanoidActionDefinition nextAction = alive ? HumanoidActions.getByNumericId(syncedActionId) : null;
            this.activeAction = nextAction;
            if (nextAction != null) {
                this.actionRestartPending = true;
            }
        }
        if (!alive && this.activeAction != null) {
            this.activeAction = null;
            this.actionRestartPending = false;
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
     * Returns the active action definition, or {@code null} when no action is active.
     *
     * @return the active action definition
     */
    public HumanoidActionDefinition getActiveAction() {
        return this.activeAction;
    }

    /**
     * Consumes and returns whether the active action should be restarted on the next predicate call.
     *
     * @return {@code true} when a restart is pending
     */
    public boolean consumeActionRestart() {
        boolean pending = this.actionRestartPending;
        this.actionRestartPending = false;
        return pending;
    }

    /**
     * Returns the cached GeckoLib builder for an action clip, creating it if the action changed.
     *
     * @param definition the active action definition
     * @return the animation builder for the action clip
     */
    public AnimationBuilder getActionAnimationBuilder(HumanoidActionDefinition definition) {
        if (this.cachedActionBuilder == null || definition != this.cachedActionDefinition) {
            this.cachedActionDefinition = definition;
            this.cachedActionBuilder = new AnimationBuilder().addAnimation(definition.getClipName(),
                    definition.getLoopType());
        }
        return this.cachedActionBuilder;
    }

    /**
     * Returns the bone ownership mask for the currently active authored clip layer.
     * Full-body death clips own every rig bone and therefore suspend lower-priority layers; masked actions only own
     * the bones listed in their definition.
     *
     * @param deathPool the ordered death pool used to resolve the death entry mask
     * @return the owned bone mask, or {@link HumanoidBoneMask#NONE} when no authored clip is active
     */
    public HumanoidBoneMask getOwnedBoneMask(HumanoidDeathPool deathPool) {
        if (this.deathActive) {
            HumanoidDeathPool pool = deathPool == null ? HumanoidDeathPool.shared() : deathPool;
            HumanoidDeathPool.Entry entry = pool.resolveEntry(this.deathAnimationIndex);
            return entry == null ? HumanoidBoneMask.NONE : entry.getOwnershipMask();
        }
        if (this.activeAction != null) {
            return this.activeAction.getOwnershipMask();
        }
        return HumanoidBoneMask.NONE;
    }
}
