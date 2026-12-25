package supersymmetry.common.entities.humanoid;

import java.util.HashMap;
import java.util.Map;

/**
 * Bone names defined by the shared humanoid rig contract.
 */
public enum HumanoidBone {

    /** Root of the humanoid rig. */
    ROOT("root"),

    /** Lower torso section. */
    TORSO_LOWER("torso_lower"),

    /** Middle torso section. */
    TORSO_MIDDLE("torso_middle"),

    /** Upper torso section. */
    TORSO_UPPER("torso_upper"),

    /** Head bone. */
    HEAD("head"),

    /** Left upper-arm bone. */
    ARM_LEFT_UPPER("arm_left_upper"),

    /** Left lower-arm bone. */
    ARM_LEFT_LOWER("arm_left_lower"),

    /** Right upper-arm bone. */
    ARM_RIGHT_UPPER("arm_right_upper"),

    /** Right lower-arm bone. */
    ARM_RIGHT_LOWER("arm_right_lower"),

    /** Left upper-leg bone. */
    LEG_LEFT_UPPER("leg_left_upper"),

    /** Left lower-leg bone. */
    LEG_LEFT_LOWER("leg_left_lower"),

    /** Right upper-leg bone. */
    LEG_RIGHT_UPPER("leg_right_upper"),

    /** Right lower-leg bone. */
    LEG_RIGHT_LOWER("leg_right_lower");

    /** Map from bone name to enum value for mask lookups. */
    private static final Map<String, HumanoidBone> BY_NAME = new HashMap<>();

    static {
        for (HumanoidBone bone : values()) {
            BY_NAME.put(bone.boneName, bone);
        }
    }

    /** Bone name used in the geometry and animation files. */
    private final String boneName;

    /**
     * Creates a humanoid bone constant.
     *
     * @param boneName the geometry and animation bone name
     */
    HumanoidBone(String boneName) {
        this.boneName = boneName;
    }

    /**
     * Returns the geometry and animation bone name.
     *
     * @return the bone name
     */
    public String getBoneName() {
        return this.boneName;
    }

    /**
     * Resolves a geometry or animation bone name to its rig bone constant.
     *
     * @param boneName the bone name to resolve
     * @return the matching bone, or {@code null} when the name is not part of the humanoid rig
     */
    public static HumanoidBone byName(String boneName) {
        return boneName == null ? null : BY_NAME.get(boneName);
    }
}
