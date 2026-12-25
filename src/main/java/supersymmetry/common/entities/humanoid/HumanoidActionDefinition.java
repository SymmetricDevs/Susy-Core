package supersymmetry.common.entities.humanoid;

import java.util.Objects;

import software.bernie.geckolib3.core.builder.ILoopType;

/**
 * Immutable authored clip definition for a humanoid action.
 * Each definition maps a stable action id to a GeckoLib clip name, its loop behaviour, its duration and the set of
 * bones it owns while playing.
 */
public final class HumanoidActionDefinition {

    /** Small numeric id used to synchronize the active action through the entity data manager. */
    private final int numericId;

    /** Stable string id used by gameplay code to start the action. */
    private final String id;

    /** GeckoLib animation name in the humanoid animation file. */
    private final String clipName;

    /** Mask of bones owned by this action clip. */
    private final HumanoidBoneMask ownershipMask;

    /** Loop behaviour passed to GeckoLib when the clip starts. */
    private final ILoopType loopType;

    /** Duration in ticks after which the server clears the active action. */
    private final int durationTicks;

    /**
     * Creates an action definition.
     *
     * @param numericId     small numeric sync id
     * @param id            stable action id
     * @param clipName      GeckoLib animation name
     * @param ownershipMask mask of bones owned by the clip
     * @param loopType      loop behaviour passed to GeckoLib
     * @param durationTicks duration in ticks before the server clears the action
     */
    HumanoidActionDefinition(int numericId, String id, String clipName, HumanoidBoneMask ownershipMask,
                             ILoopType loopType, int durationTicks) {
        if (numericId < 0) {
            throw new IllegalArgumentException("numericId must be non-negative");
        }
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("id must not be empty");
        }
        if (clipName == null || clipName.isEmpty()) {
            throw new IllegalArgumentException("clipName must not be empty");
        }
        if (durationTicks <= 0) {
            throw new IllegalArgumentException("durationTicks must be positive");
        }
        this.numericId = numericId;
        this.id = id;
        this.clipName = clipName;
        this.ownershipMask = Objects.requireNonNull(ownershipMask, "ownershipMask");
        this.loopType = Objects.requireNonNull(loopType, "loopType");
        this.durationTicks = durationTicks;
    }

    /**
     * Returns the small numeric sync id.
     *
     * @return the numeric id
     */
    public int getNumericId() {
        return this.numericId;
    }

    /**
     * Returns the stable action id.
     *
     * @return the action id
     */
    public String getId() {
        return this.id;
    }

    /**
     * Returns the GeckoLib animation name.
     *
     * @return the clip name
     */
    public String getClipName() {
        return this.clipName;
    }

    /**
     * Returns the bones owned by this action clip.
     *
     * @return the ownership mask
     */
    public HumanoidBoneMask getOwnershipMask() {
        return this.ownershipMask;
    }

    /**
     * Returns the loop behaviour passed to GeckoLib.
     *
     * @return the loop type
     */
    public ILoopType getLoopType() {
        return this.loopType;
    }

    /**
     * Returns the action duration in ticks.
     *
     * @return the duration in ticks
     */
    public int getDurationTicks() {
        return this.durationTicks;
    }
}
