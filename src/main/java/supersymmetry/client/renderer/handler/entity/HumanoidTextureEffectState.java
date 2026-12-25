package supersymmetry.client.renderer.handler.entity;

import java.util.Map;
import java.util.WeakHashMap;

import supersymmetry.common.entities.humanoid.EntityHumanoid;
import supersymmetry.common.entities.humanoid.HumanoidDeathPool;

/**
 * Per-entity client texture effect state.
 * The active effect preset is latched from the death pool entry selected by the synced death animation index, with
 * invalid or unknown presets falling back to no overlay pass. Entries are stored in a weak-keyed map so they are
 * released when the corresponding entity is removed and garbage collected; values do not hold strong references to
 * their entity key. The map is only consulted when an entity does not yet carry its cached state reference, keeping
 * synchronized map lookups off the render hot path.
 */
public final class HumanoidTextureEffectState {

    /** Weakly keyed per-entity texture effect states. */
    private static final Map<EntityHumanoid, HumanoidTextureEffectState> STATES = new WeakHashMap<>();

    /** Whether the death state has been initialized from the entity. */
    private boolean initialized;

    /** Whether the entity is currently in its death effect state. */
    private boolean deathActive;

    /** Latched death pool index; invalid values resolve to the first death pool entry. */
    private int deathAnimationIndex = -1;

    /** Whether a non-negative death pool index has already been latched. */
    private boolean deathIndexLatched;

    /** Resolved effect preset for the latched death entry, or {@code null} when the entry has no usable preset. */
    private HumanoidTextureEffectPreset activePreset;

    /**
     * Returns the client texture effect state for an entity, creating it on first use.
     *
     * @param entity the humanoid entity
     * @return the per-entity texture effect state
     */
    public static HumanoidTextureEffectState get(EntityHumanoid entity) {
        HumanoidTextureEffectState state = entity.getClientTextureEffectState();
        if (state != null) {
            return state;
        }
        synchronized (STATES) {
            state = STATES.computeIfAbsent(entity, key -> new HumanoidTextureEffectState());
        }
        entity.setClientTextureEffectState(state);
        return state;
    }

    /**
     * Removes the cached texture effect state for an entity.
     *
     * @param entity the entity whose state should be discarded
     */
    public static void remove(EntityHumanoid entity) {
        if (entity != null) {
            entity.setClientTextureEffectState(null);
        }
        synchronized (STATES) {
            STATES.remove(entity);
        }
    }

    /**
     * Discards all cached per-entity texture effect states, for example when a client world unloads.
     */
    public static void clearAll() {
        synchronized (STATES) {
            for (EntityHumanoid entity : STATES.keySet()) {
                entity.setClientTextureEffectState(null);
            }
            STATES.clear();
        }
    }

    /**
     * Refreshes the latched death entry and effect preset from the entity's synced values.
     * Repeated calls within the same tick are idempotent. Once the death pool index has been latched it is kept until
     * the entity is revived, while a still-missing index is upgraded as soon as a valid value arrives.
     *
     * @param entity the humanoid entity
     */
    public void updateFromEntity(EntityHumanoid entity) {
        boolean alive = entity.isEntityAlive() && entity.getHealth() > 0.0F;
        int syncedDeathIndex = entity.getDeathAnimationIndex();
        HumanoidDeathPool deathPool = entity.getDeathPool();
        if (!this.initialized) {
            this.initialized = true;
            if (!alive) {
                this.beginDeath(syncedDeathIndex, deathPool);
            }
        } else if (alive) {
            if (this.deathActive) {
                this.resetDeath();
            }
        } else if (!this.deathActive) {
            this.beginDeath(syncedDeathIndex, deathPool);
        } else if (!this.deathIndexLatched && syncedDeathIndex >= 0) {
            this.deathAnimationIndex = syncedDeathIndex;
            this.deathIndexLatched = true;
            this.resolvePreset(deathPool);
        }
    }

    /**
     * Latches the death state and resolves the effect preset from the synced death animation index.
     *
     * @param syncedDeathIndex the synced death pool index, or {@code -1} when not yet received
     * @param deathPool        the ordered death pool
     */
    private void beginDeath(int syncedDeathIndex, HumanoidDeathPool deathPool) {
        this.deathActive = true;
        this.deathAnimationIndex = syncedDeathIndex;
        this.deathIndexLatched = syncedDeathIndex >= 0;
        this.resolvePreset(deathPool);
    }

    /**
     * Resolves the active preset from the latched death pool entry.
     *
     * @param deathPool the ordered death pool
     */
    private void resolvePreset(HumanoidDeathPool deathPool) {
        HumanoidDeathPool pool = deathPool == null ? HumanoidDeathPool.shared() : deathPool;
        HumanoidDeathPool.Entry entry = pool.resolveEntry(this.deathAnimationIndex);
        this.activePreset = entry == null ? null : HumanoidTextureEffectPresets.get(entry.getEffectPresetId());
    }

    /**
     * Clears the latched death effect state after the entity is revived.
     */
    private void resetDeath() {
        this.deathActive = false;
        this.deathAnimationIndex = -1;
        this.deathIndexLatched = false;
        this.activePreset = null;
    }

    /**
     * Returns the latched effect preset, or {@code null} when no overlay effect is active.
     *
     * @return the active effect preset, or {@code null}
     */
    public HumanoidTextureEffectPreset getActivePreset() {
        return this.activePreset;
    }
}
