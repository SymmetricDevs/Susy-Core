package supersymmetry.common.entities.humanoid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import software.bernie.geckolib3.core.builder.ILoopType;

/**
 * Registry of authored humanoid action definitions.
 * Definitions are indexed by a stable string id for gameplay code and by a small numeric id for entity data manager
 * synchronization.
 */
public final class HumanoidActions {

    /** Definitions indexed by normalized string id. */
    private static final Map<String, HumanoidActionDefinition> BY_ID = new LinkedHashMap<>();

    /** Definitions indexed by numeric sync id. */
    private static final List<HumanoidActionDefinition> BY_NUMERIC_ID = new ArrayList<>();

    /** Upper-body wave used to validate masked authored clips. */
    public static final HumanoidActionDefinition WAVE = register("wave", "action_wave", HumanoidBoneMask.UPPER_BODY,
            ILoopType.EDefaultLoopTypes.PLAY_ONCE, 20);

    /**
     * Registers an action definition and assigns its numeric sync id.
     *
     * @param id            stable action id
     * @param clipName      GeckoLib animation name
     * @param ownershipMask mask of bones owned by the clip
     * @param loopType      loop behaviour passed to GeckoLib
     * @param durationTicks duration in ticks before the server clears the action
     * @return the registered definition
     */
    private static HumanoidActionDefinition register(String id, String clipName, HumanoidBoneMask ownershipMask,
                                                     ILoopType loopType, int durationTicks) {
        String normalizedId = id.toLowerCase(Locale.ROOT);
        if (BY_ID.containsKey(normalizedId)) {
            throw new IllegalArgumentException("Duplicate humanoid action id: " + normalizedId);
        }
        int numericId = BY_NUMERIC_ID.size();
        HumanoidActionDefinition definition = new HumanoidActionDefinition(numericId, normalizedId, clipName,
                ownershipMask, loopType, durationTicks);
        BY_ID.put(normalizedId, definition);
        BY_NUMERIC_ID.add(definition);
        return definition;
    }

    /**
     * Utility class constructor.
     */
    private HumanoidActions() {}

    /**
     * Resolves an action definition from its string id.
     *
     * @param id the action id
     * @return the matching definition, or {@code null} when unknown
     */
    public static HumanoidActionDefinition get(String id) {
        return id == null ? null : BY_ID.get(id.toLowerCase(Locale.ROOT));
    }

    /**
     * Resolves an action definition from its numeric sync id.
     *
     * @param numericId the numeric sync id
     * @return the matching definition, or {@code null} when out of range
     */
    public static HumanoidActionDefinition getByNumericId(int numericId) {
        if (numericId < 0 || numericId >= BY_NUMERIC_ID.size()) {
            return null;
        }
        return BY_NUMERIC_ID.get(numericId);
    }

    /**
     * Returns all registered action definitions in numeric id order.
     *
     * @return an unmodifiable list of action definitions
     */
    public static List<HumanoidActionDefinition> getAll() {
        return Collections.unmodifiableList(BY_NUMERIC_ID);
    }
}
