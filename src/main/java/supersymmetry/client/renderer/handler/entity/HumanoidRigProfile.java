package supersymmetry.client.renderer.handler.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import supersymmetry.common.entities.humanoid.HumanoidBone;
import supersymmetry.common.entities.humanoid.HumanoidDeathPool;

/**
 * Immutable, resolved description of the shared humanoid rig.
 * The profile caches the required {@link GeoBone} references and derives measurements such as limb lengths, gait
 * defaults and torso limits from a loaded GeckoLib {@link GeoModel}. It is built once per loaded model and shared by
 * all humanoid entities using that model.
 */
public final class HumanoidRigProfile {

    /** Expected parent bone name for every required bone; the root maps to {@code null}. */
    private static final Map<String, String> EXPECTED_PARENTS;

    /** Required limb-chain bones that must have an unbaked rest rotation. */
    private static final String[] LIMB_CHAIN_BONES = {
            "arm_left_upper", "arm_left_lower", "arm_right_upper", "arm_right_lower",
            "leg_left_upper", "leg_left_lower", "leg_right_upper", "leg_right_lower"
    };

    /** Maximum allowed rest rotation, in radians, for limb-chain bones. */
    private static final float REST_ROTATION_EPSILON = 0.0001F;

    /** Default angular limits for the lower torso section, in radians. */
    private static final TorsoLimits DEFAULT_TORSO_LOWER_LIMITS = TorsoLimits.ofDegrees(-15F, 20F, -20F, 20F, -10F,
            10F);

    /** Default angular limits for the middle torso section, in radians. */
    private static final TorsoLimits DEFAULT_TORSO_MIDDLE_LIMITS = TorsoLimits.ofDegrees(-15F, 20F, -25F, 25F, -12F,
            12F);

    /** Default angular limits for the upper torso section, in radians. */
    private static final TorsoLimits DEFAULT_TORSO_UPPER_LIMITS = TorsoLimits.ofDegrees(-20F, 25F, -30F, 30F, -15F,
            15F);

    static {
        Map<String, String> parents = new LinkedHashMap<>();
        parents.put("root", null);
        parents.put("torso_lower", "root");
        parents.put("torso_middle", "torso_lower");
        parents.put("torso_upper", "torso_middle");
        parents.put("head", "torso_upper");
        parents.put("arm_left_upper", "torso_upper");
        parents.put("arm_left_lower", "arm_left_upper");
        parents.put("arm_right_upper", "torso_upper");
        parents.put("arm_right_lower", "arm_right_upper");
        parents.put("leg_left_upper", "torso_lower");
        parents.put("leg_left_lower", "leg_left_upper");
        parents.put("leg_right_upper", "torso_lower");
        parents.put("leg_right_lower", "leg_right_upper");
        EXPECTED_PARENTS = Collections.unmodifiableMap(parents);
    }

    /** The root bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone root;

    /** The lower torso bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone torsoLower;

    /** The middle torso bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone torsoMiddle;

    /** The upper torso bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone torsoUpper;

    /** The head bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone head;

    /** The left upper-arm bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone armLeftUpper;

    /** The left lower-arm bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone armLeftLower;

    /** The right upper-arm bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone armRightUpper;

    /** The right lower-arm bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone armRightLower;

    /** The left upper-leg bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone legLeftUpper;

    /** The left lower-leg bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone legLeftLower;

    /** The right upper-leg bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone legRightUpper;

    /** The right lower-leg bone, or {@code null} when the model is invalid and the bone is missing. */
    private final GeoBone legRightLower;

    /** All required bones that were found in the model, in rig-contract order. */
    private final List<GeoBone> presentBones;

    /** Maps each present rig bone to its rig bone slot for allocation-free ownership checks. */
    private final Map<GeoBone, HumanoidBone> presentBoneSlots;

    /** Present rig bone slots indexed in the same order as {@link #presentBones}, for allocation-free resets. */
    private final HumanoidBone[] presentBoneSlotArray;

    /** Validation errors collected while resolving the model; empty when the rig is valid. */
    private final List<String> validationErrors;

    /** Human-readable summary of {@link #validationErrors}. */
    private final String validationError;

    /** Whether the model satisfies the humanoid rig contract. */
    private final boolean valid;

    /** Measurements and pole direction for the left arm. */
    private final Limb armLeft;

    /** Measurements and pole direction for the right arm. */
    private final Limb armRight;

    /** Measurements and pole direction for the left leg. */
    private final Limb legLeft;

    /** Measurements and pole direction for the right leg. */
    private final Limb legRight;

    /** Default gait distances derived from the reference rig's leg length. */
    private final GaitDefaults gaitDefaults;

    /** Angular limits for the lower torso section. */
    private final TorsoLimits torsoLowerLimits;

    /** Angular limits for the middle torso section. */
    private final TorsoLimits torsoMiddleLimits;

    /** Angular limits for the upper torso section. */
    private final TorsoLimits torsoUpperLimits;

    /** Ordered death clip pool associated with this rig. */
    private final HumanoidDeathPool deathPool;

    /**
     * Creates a resolved rig profile.
     *
     * @param bones             the required bones found in the model, keyed by bone name
     * @param errors            validation errors collected during resolution
     * @param armLeft           left-arm measurements
     * @param armRight          right-arm measurements
     * @param legLeft           left-leg measurements
     * @param legRight          right-leg measurements
     * @param gaitDefaults      default gait measurements
     * @param torsoLowerLimits  lower-torso angular limits
     * @param torsoMiddleLimits middle-torso angular limits
     * @param torsoUpperLimits  upper-torso angular limits
     * @param deathPool         death clip pool associated with this rig
     */
    private HumanoidRigProfile(Map<String, GeoBone> bones, List<String> errors, Limb armLeft, Limb armRight,
                               Limb legLeft, Limb legRight, GaitDefaults gaitDefaults, TorsoLimits torsoLowerLimits,
                               TorsoLimits torsoMiddleLimits, TorsoLimits torsoUpperLimits,
                               HumanoidDeathPool deathPool) {
        this.root = bones.get("root");
        this.torsoLower = bones.get("torso_lower");
        this.torsoMiddle = bones.get("torso_middle");
        this.torsoUpper = bones.get("torso_upper");
        this.head = bones.get("head");
        this.armLeftUpper = bones.get("arm_left_upper");
        this.armLeftLower = bones.get("arm_left_lower");
        this.armRightUpper = bones.get("arm_right_upper");
        this.armRightLower = bones.get("arm_right_lower");
        this.legLeftUpper = bones.get("leg_left_upper");
        this.legLeftLower = bones.get("leg_left_lower");
        this.legRightUpper = bones.get("leg_right_upper");
        this.legRightLower = bones.get("leg_right_lower");
        List<GeoBone> present = new ArrayList<>(bones.size());
        HumanoidBone[] slotArray = new HumanoidBone[bones.size()];
        Map<GeoBone, HumanoidBone> boneSlots = new HashMap<>();
        int boneIndex = 0;
        for (Map.Entry<String, GeoBone> entry : bones.entrySet()) {
            HumanoidBone slot = HumanoidBone.byName(entry.getKey());
            present.add(entry.getValue());
            slotArray[boneIndex++] = slot;
            if (slot != null) {
                boneSlots.put(entry.getValue(), slot);
            }
        }
        this.presentBones = Collections.unmodifiableList(present);
        this.presentBoneSlotArray = slotArray;
        this.presentBoneSlots = Collections.unmodifiableMap(boneSlots);
        this.validationErrors = Collections.unmodifiableList(new ArrayList<>(errors));
        this.validationError = String.join("; ", this.validationErrors);
        this.valid = this.validationErrors.isEmpty();
        this.armLeft = armLeft;
        this.armRight = armRight;
        this.legLeft = legLeft;
        this.legRight = legRight;
        this.gaitDefaults = gaitDefaults;
        this.torsoLowerLimits = torsoLowerLimits;
        this.torsoMiddleLimits = torsoMiddleLimits;
        this.torsoUpperLimits = torsoUpperLimits;
        this.deathPool = deathPool;
    }

    /**
     * Resolves the rig contract and measurements from a loaded GeckoLib model using the shared humanoid death pool.
     *
     * @param model the loaded model to inspect
     * @return the resolved profile, which may be invalid if validation failed
     */
    public static HumanoidRigProfile resolve(GeoModel model) {
        return resolve(model, HumanoidDeathPool.shared());
    }

    /**
     * Resolves the rig contract and measurements from a loaded GeckoLib model with a specific death clip pool.
     *
     * @param model     the loaded model to inspect
     * @param deathPool the ordered death clip pool associated with the rig
     * @return the resolved profile, which may be invalid if validation failed
     */
    public static HumanoidRigProfile resolve(GeoModel model, HumanoidDeathPool deathPool) {
        Map<String, List<GeoBone>> collected = new HashMap<>();
        for (GeoBone topLevelBone : model.topLevelBones) {
            collectBones(topLevelBone, collected);
        }

        List<String> errors = new ArrayList<>();
        Map<String, GeoBone> found = new LinkedHashMap<>();
        for (String boneName : EXPECTED_PARENTS.keySet()) {
            List<GeoBone> matches = collected.get(boneName);
            if (matches == null || matches.isEmpty()) {
                errors.add("missing bone '" + boneName + "'");
                continue;
            }
            if (matches.size() > 1) {
                errors.add("duplicate bone '" + boneName + "'");
            }
            found.put(boneName, matches.get(0));
        }

        validateParents(found, errors);
        validatePivots(found, errors);
        validateLimbRestRotations(found, errors);

        Limb armLeft = emptyLimb(0F, 0F, 0F, 0F, 1F);
        Limb armRight = emptyLimb(0F, 0F, 0F, 0F, 1F);
        Limb legLeft = emptyLimb(0F, 0F, 0F, 0F, -1F);
        Limb legRight = emptyLimb(0F, 0F, 0F, 0F, -1F);
        GaitDefaults gaitDefaults = new GaitDefaults(0F, 0F, 0F, 0F);

        if (errors.isEmpty()) {
            float armLeftUpperLength = measurePivotDistance(found.get("arm_left_upper"), found.get("arm_left_lower"),
                    "arm_left_upper", errors);
            float armLeftLowerLength = measureLowerEndOffset(found.get("arm_left_lower"), "arm_left_lower", errors);
            float armRightUpperLength = measurePivotDistance(found.get("arm_right_upper"),
                    found.get("arm_right_lower"), "arm_right_upper", errors);
            float armRightLowerLength = measureLowerEndOffset(found.get("arm_right_lower"), "arm_right_lower",
                    errors);
            float legLeftUpperLength = measurePivotDistance(found.get("leg_left_upper"), found.get("leg_left_lower"),
                    "leg_left_upper", errors);
            float legLeftLowerLength = measureLowerEndOffset(found.get("leg_left_lower"), "leg_left_lower", errors);
            float legRightUpperLength = measurePivotDistance(found.get("leg_right_upper"),
                    found.get("leg_right_lower"), "leg_right_upper", errors);
            float legRightLowerLength = measureLowerEndOffset(found.get("leg_right_lower"), "leg_right_lower",
                    errors);

            armLeft = new Limb(armLeftUpperLength, armLeftLowerLength, 0F, 0F, 1F);
            armRight = new Limb(armRightUpperLength, armRightLowerLength, 0F, 0F, 1F);
            legLeft = new Limb(legLeftUpperLength, legLeftLowerLength, 0F, 0F, -1F);
            legRight = new Limb(legRightUpperLength, legRightLowerLength, 0F, 0F, -1F);

            float averageLegLength = (legLeftUpperLength + legLeftLowerLength + legRightUpperLength +
                    legRightLowerLength) * 0.25F;
            // Walk stride is 50 percent longer and run stride is twice as long as the original reference ratios.
            gaitDefaults = new GaitDefaults(averageLegLength * 1.875F, averageLegLength * 3.8F,
                    averageLegLength * 0.10F, averageLegLength * 0.16F);
        }

        return new HumanoidRigProfile(found, errors, armLeft, armRight, legLeft, legRight, gaitDefaults,
                DEFAULT_TORSO_LOWER_LIMITS, DEFAULT_TORSO_MIDDLE_LIMITS, DEFAULT_TORSO_UPPER_LIMITS,
                deathPool == null ? HumanoidDeathPool.shared() : deathPool);
    }

    /**
     * Recursively collects bones by name, including duplicate occurrences.
     *
     * @param bone      the bone to collect
     * @param collected map receiving the collected bones
     */
    private static void collectBones(GeoBone bone, Map<String, List<GeoBone>> collected) {
        if (bone.name != null) {
            collected.computeIfAbsent(bone.name, key -> new ArrayList<>()).add(bone);
        }
        for (GeoBone child : bone.childBones) {
            collectBones(child, collected);
        }
    }

    /**
     * Validates that present bones have the parent relationships required by the rig contract.
     *
     * @param found  the required bones found in the model
     * @param errors list receiving validation errors
     */
    private static void validateParents(Map<String, GeoBone> found, List<String> errors) {
        for (Map.Entry<String, String> entry : EXPECTED_PARENTS.entrySet()) {
            GeoBone bone = found.get(entry.getKey());
            if (bone == null) {
                continue;
            }
            String expectedParentName = entry.getValue();
            GeoBone parent = bone.parent;
            if (expectedParentName == null) {
                if (parent != null) {
                    errors.add("bone '" + entry.getKey() + "' must be a root bone but is parented to '" + parent.name +
                            "'");
                }
            } else if (parent == null) {
                errors.add("bone '" + entry.getKey() + "' must be parented to '" + expectedParentName +
                        "' but has no parent");
            } else if (!expectedParentName.equals(parent.name)) {
                errors.add("bone '" + entry.getKey() + "' must be parented to '" + expectedParentName +
                        "' but is parented to '" + parent.name + "'");
            }
        }
    }

    /**
     * Validates that present bones have finite pivot coordinates.
     *
     * @param found  the required bones found in the model
     * @param errors list receiving validation errors
     */
    private static void validatePivots(Map<String, GeoBone> found, List<String> errors) {
        for (Map.Entry<String, GeoBone> entry : found.entrySet()) {
            GeoBone bone = entry.getValue();
            if (!Float.isFinite(bone.getPivotX()) || !Float.isFinite(bone.getPivotY()) ||
                    !Float.isFinite(bone.getPivotZ())) {
                errors.add("bone '" + entry.getKey() + "' has a non-finite pivot");
            }
        }
    }

    /**
     * Validates that limb-chain bones have an unbaked rest rotation.
     *
     * @param found  the required bones found in the model
     * @param errors list receiving validation errors
     */
    private static void validateLimbRestRotations(Map<String, GeoBone> found, List<String> errors) {
        for (String boneName : LIMB_CHAIN_BONES) {
            GeoBone bone = found.get(boneName);
            if (bone == null) {
                continue;
            }
            if (Math.abs(bone.getRotationX()) > REST_ROTATION_EPSILON ||
                    Math.abs(bone.getRotationY()) > REST_ROTATION_EPSILON ||
                    Math.abs(bone.getRotationZ()) > REST_ROTATION_EPSILON) {
                errors.add("limb bone '" + boneName + "' has a non-zero rest rotation");
            }
        }
    }

    /**
     * Measures the straight-line distance between two bone pivots in model units.
     *
     * @param parentBone  the parent bone
     * @param childBone   the child bone
     * @param description human-readable description used in validation errors
     * @param errors      list receiving validation errors
     * @return the measured length, or {@code 0} when the measurement is invalid
     */
    private static float measurePivotDistance(GeoBone parentBone, GeoBone childBone, String description,
                                              List<String> errors) {
        float dx = parentBone.getPivotX() - childBone.getPivotX();
        float dy = parentBone.getPivotY() - childBone.getPivotY();
        float dz = parentBone.getPivotZ() - childBone.getPivotZ();
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!Float.isFinite(length) || length <= 0F) {
            errors.add("bone '" + description + "' has an invalid pivot length");
            return 0F;
        }
        return length;
    }

    /**
     * Measures the downward distance from a lower-limb pivot to the lowest point of its cubes.
     *
     * @param bone        the lower-limb bone whose cubes are inspected
     * @param description human-readable description used in validation errors
     * @param errors      list receiving validation errors
     * @return the measured offset in model units, or {@code 0} when it cannot be derived
     */
    private static float measureLowerEndOffset(GeoBone bone, String description, List<String> errors) {
        float minimumY = Float.POSITIVE_INFINITY;
        boolean foundVertex = false;
        for (GeoCube cube : bone.childCubes) {
            for (GeoQuad quad : cube.quads) {
                if (quad == null) {
                    continue;
                }
                for (GeoVertex vertex : quad.vertices) {
                    if (vertex == null) {
                        continue;
                    }
                    minimumY = Math.min(minimumY, vertex.position.getY() * 16F);
                    foundVertex = true;
                }
            }
        }
        if (!foundVertex) {
            errors.add("bone '" + description + "' has no cubes to derive its end offset from");
            return 0F;
        }
        float offset = bone.getPivotY() - minimumY;
        if (!Float.isFinite(offset) || offset <= 0F) {
            errors.add("bone '" + description + "' has an invalid end offset");
            return 0F;
        }
        return offset;
    }

    /**
     * Creates a limb measurement object used for invalid profiles.
     *
     * @param upperLength upper-segment length
     * @param lowerLength lower-segment length
     * @param poleX       pole direction x component
     * @param poleY       pole direction y component
     * @param poleZ       pole direction z component
     * @return the limb measurement object
     */
    private static Limb emptyLimb(float upperLength, float lowerLength, float poleX, float poleY, float poleZ) {
        return new Limb(upperLength, lowerLength, poleX, poleY, poleZ);
    }

    /**
     * Returns whether the model satisfies the rig contract.
     *
     * @return {@code true} when the rig is valid
     */
    public boolean isValid() {
        return this.valid;
    }

    /**
     * Returns the validation errors collected while resolving the model.
     *
     * @return an unmodifiable list of validation errors
     */
    public List<String> getValidationErrors() {
        return this.validationErrors;
    }

    /**
     * Returns a human-readable summary of the validation errors.
     *
     * @return the validation error summary, or an empty string when valid
     */
    public String getValidationError() {
        return this.validationError;
    }

    /**
     * Returns all required bones that were found in the model.
     *
     * @return an unmodifiable list of present rig bones
     */
    public List<GeoBone> getPresentBones() {
        return this.presentBones;
    }

    /**
     * Returns the rig bone slot represented by a present bone.
     *
     * @param bone a present rig bone
     * @return the matching rig bone slot, or {@code null} when the bone is not part of the rig contract
     */
    public HumanoidBone getPresentBoneSlot(GeoBone bone) {
        return bone == null ? null : this.presentBoneSlots.get(bone);
    }

    /**
     * Returns the number of required rig bones found in the model.
     *
     * @return the present bone count
     */
    public int getPresentBoneCount() {
        return this.presentBoneSlotArray.length;
    }

    /**
     * Returns a present rig bone by its index in {@link #getPresentBones()}.
     *
     * @param index the present bone index
     * @return the present rig bone
     */
    public GeoBone getPresentBone(int index) {
        return this.presentBones.get(index);
    }

    /**
     * Returns the rig bone slot for a present rig bone index without a map lookup.
     *
     * @param index the present bone index
     * @return the matching rig bone slot
     */
    public HumanoidBone getPresentBoneSlot(int index) {
        return this.presentBoneSlotArray[index];
    }

    /**
     * Returns the root bone.
     *
     * @return the root bone, or {@code null} when missing
     */
    public GeoBone getRoot() {
        return this.root;
    }

    /**
     * Returns the lower torso bone.
     *
     * @return the lower torso bone, or {@code null} when missing
     */
    public GeoBone getTorsoLower() {
        return this.torsoLower;
    }

    /**
     * Returns the middle torso bone.
     *
     * @return the middle torso bone, or {@code null} when missing
     */
    public GeoBone getTorsoMiddle() {
        return this.torsoMiddle;
    }

    /**
     * Returns the upper torso bone.
     *
     * @return the upper torso bone, or {@code null} when missing
     */
    public GeoBone getTorsoUpper() {
        return this.torsoUpper;
    }

    /**
     * Returns the head bone.
     *
     * @return the head bone, or {@code null} when missing
     */
    public GeoBone getHead() {
        return this.head;
    }

    /**
     * Returns the left upper-arm bone.
     *
     * @return the left upper-arm bone, or {@code null} when missing
     */
    public GeoBone getArmLeftUpper() {
        return this.armLeftUpper;
    }

    /**
     * Returns the left lower-arm bone.
     *
     * @return the left lower-arm bone, or {@code null} when missing
     */
    public GeoBone getArmLeftLower() {
        return this.armLeftLower;
    }

    /**
     * Returns the right upper-arm bone.
     *
     * @return the right upper-arm bone, or {@code null} when missing
     */
    public GeoBone getArmRightUpper() {
        return this.armRightUpper;
    }

    /**
     * Returns the right lower-arm bone.
     *
     * @return the right lower-arm bone, or {@code null} when missing
     */
    public GeoBone getArmRightLower() {
        return this.armRightLower;
    }

    /**
     * Returns the left upper-leg bone.
     *
     * @return the left upper-leg bone, or {@code null} when missing
     */
    public GeoBone getLegLeftUpper() {
        return this.legLeftUpper;
    }

    /**
     * Returns the left lower-leg bone.
     *
     * @return the left lower-leg bone, or {@code null} when missing
     */
    public GeoBone getLegLeftLower() {
        return this.legLeftLower;
    }

    /**
     * Returns the right upper-leg bone.
     *
     * @return the right upper-leg bone, or {@code null} when missing
     */
    public GeoBone getLegRightUpper() {
        return this.legRightUpper;
    }

    /**
     * Returns the right lower-leg bone.
     *
     * @return the right lower-leg bone, or {@code null} when missing
     */
    public GeoBone getLegRightLower() {
        return this.legRightLower;
    }

    /**
     * Returns left-arm measurements and pole direction.
     *
     * @return the left-arm rig data
     */
    public Limb getArmLeft() {
        return this.armLeft;
    }

    /**
     * Returns right-arm measurements and pole direction.
     *
     * @return the right-arm rig data
     */
    public Limb getArmRight() {
        return this.armRight;
    }

    /**
     * Returns left-leg measurements and pole direction.
     *
     * @return the left-leg rig data
     */
    public Limb getLegLeft() {
        return this.legLeft;
    }

    /**
     * Returns right-leg measurements and pole direction.
     *
     * @return the right-leg rig data
     */
    public Limb getLegRight() {
        return this.legRight;
    }

    /**
     * Returns default gait measurements derived from the reference rig.
     *
     * @return the default gait measurements
     */
    public GaitDefaults getGaitDefaults() {
        return this.gaitDefaults;
    }

    /**
     * Returns the angular limits for the lower torso section.
     *
     * @return the lower-torso limits
     */
    public TorsoLimits getTorsoLowerLimits() {
        return this.torsoLowerLimits;
    }

    /**
     * Returns the angular limits for the middle torso section.
     *
     * @return the middle-torso limits
     */
    public TorsoLimits getTorsoMiddleLimits() {
        return this.torsoMiddleLimits;
    }

    /**
     * Returns the angular limits for the upper torso section.
     *
     * @return the upper-torso limits
     */
    public TorsoLimits getTorsoUpperLimits() {
        return this.torsoUpperLimits;
    }

    /**
     * Returns the ordered death clip pool associated with this rig.
     *
     * @return the death clip pool
     */
    public HumanoidDeathPool getDeathPool() {
        return this.deathPool;
    }

    /**
     * Immutable measurements and pole direction for a two-bone limb chain.
     */
    public static final class Limb {

        /** Upper-segment length, in model units. */
        private final float upperLength;

        /** Lower-segment length from pivot to end, in model units. */
        private final float lowerLength;

        /** X component of the unit pole direction for the middle joint. */
        private final float poleX;

        /** Y component of the unit pole direction for the middle joint. */
        private final float poleY;

        /** Z component of the unit pole direction for the middle joint. */
        private final float poleZ;

        /**
         * Creates a limb measurement.
         *
         * @param upperLength upper-segment length
         * @param lowerLength lower-segment length
         * @param poleX       pole direction x component
         * @param poleY       pole direction y component
         * @param poleZ       pole direction z component
         */
        private Limb(float upperLength, float lowerLength, float poleX, float poleY, float poleZ) {
            this.upperLength = upperLength;
            this.lowerLength = lowerLength;
            this.poleX = poleX;
            this.poleY = poleY;
            this.poleZ = poleZ;
        }

        /**
         * Returns the upper-segment length in model units.
         *
         * @return the upper-segment length
         */
        public float getUpperLength() {
            return this.upperLength;
        }

        /**
         * Returns the lower-segment length in model units.
         *
         * @return the lower-segment length
         */
        public float getLowerLength() {
            return this.lowerLength;
        }

        /**
         * Returns the total limb length in model units.
         *
         * @return the combined upper- and lower-segment length
         */
        public float getTotalLength() {
            return this.upperLength + this.lowerLength;
        }

        /**
         * Returns the x component of the middle-joint pole direction.
         *
         * @return the pole x component
         */
        public float getPoleX() {
            return this.poleX;
        }

        /**
         * Returns the y component of the middle-joint pole direction.
         *
         * @return the pole y component
         */
        public float getPoleY() {
            return this.poleY;
        }

        /**
         * Returns the z component of the middle-joint pole direction.
         *
         * @return the pole z component
         */
        public float getPoleZ() {
            return this.poleZ;
        }
    }

    /**
     * Immutable default walk and run gait measurements, in model units.
     */
    public static final class GaitDefaults {

        /** Distance covered per walk gait cycle. */
        private final float walkStrideLength;

        /** Distance covered per run gait cycle. */
        private final float runStrideLength;

        /** Peak foot lift during walking. */
        private final float walkStepHeight;

        /** Peak foot lift during running. */
        private final float runStepHeight;

        /**
         * Creates gait defaults.
         *
         * @param walkStrideLength distance covered per walk gait cycle
         * @param runStrideLength  distance covered per run gait cycle
         * @param walkStepHeight   peak foot lift while walking
         * @param runStepHeight    peak foot lift while running
         */
        private GaitDefaults(float walkStrideLength, float runStrideLength, float walkStepHeight,
                             float runStepHeight) {
            this.walkStrideLength = walkStrideLength;
            this.runStrideLength = runStrideLength;
            this.walkStepHeight = walkStepHeight;
            this.runStepHeight = runStepHeight;
        }

        /**
         * Returns the distance covered per walk gait cycle.
         *
         * @return the walk stride length
         */
        public float getWalkStrideLength() {
            return this.walkStrideLength;
        }

        /**
         * Returns the distance covered per run gait cycle.
         *
         * @return the run stride length
         */
        public float getRunStrideLength() {
            return this.runStrideLength;
        }

        /**
         * Returns the peak foot lift while walking.
         *
         * @return the walk step height
         */
        public float getWalkStepHeight() {
            return this.walkStepHeight;
        }

        /**
         * Returns the peak foot lift while running.
         *
         * @return the run step height
         */
        public float getRunStepHeight() {
            return this.runStepHeight;
        }
    }

    /**
     * Immutable per-axis angular limits for one torso section, in radians.
     */
    public static final class TorsoLimits {

        /** Minimum pitch rotation. */
        private final float minPitch;

        /** Maximum pitch rotation. */
        private final float maxPitch;

        /** Minimum yaw rotation. */
        private final float minYaw;

        /** Maximum yaw rotation. */
        private final float maxYaw;

        /** Minimum roll rotation. */
        private final float minRoll;

        /** Maximum roll rotation. */
        private final float maxRoll;

        /**
         * Creates angular limits from degree values.
         *
         * @param minPitchDegrees minimum pitch in degrees
         * @param maxPitchDegrees maximum pitch in degrees
         * @param minYawDegrees   minimum yaw in degrees
         * @param maxYawDegrees   maximum yaw in degrees
         * @param minRollDegrees  minimum roll in degrees
         * @param maxRollDegrees  maximum roll in degrees
         * @return the angular limits in radians
         */
        private static TorsoLimits ofDegrees(float minPitchDegrees, float maxPitchDegrees, float minYawDegrees,
                                             float maxYawDegrees, float minRollDegrees, float maxRollDegrees) {
            return new TorsoLimits((float) Math.toRadians(minPitchDegrees),
                    (float) Math.toRadians(maxPitchDegrees), (float) Math.toRadians(minYawDegrees),
                    (float) Math.toRadians(maxYawDegrees), (float) Math.toRadians(minRollDegrees),
                    (float) Math.toRadians(maxRollDegrees));
        }

        /**
         * Creates angular limits.
         *
         * @param minPitch minimum pitch rotation in radians
         * @param maxPitch maximum pitch rotation in radians
         * @param minYaw   minimum yaw rotation in radians
         * @param maxYaw   maximum yaw rotation in radians
         * @param minRoll  minimum roll rotation in radians
         * @param maxRoll  maximum roll rotation in radians
         */
        private TorsoLimits(float minPitch, float maxPitch, float minYaw, float maxYaw, float minRoll, float maxRoll) {
            this.minPitch = minPitch;
            this.maxPitch = maxPitch;
            this.minYaw = minYaw;
            this.maxYaw = maxYaw;
            this.minRoll = minRoll;
            this.maxRoll = maxRoll;
        }

        /**
         * Returns the minimum pitch rotation.
         *
         * @return the minimum pitch in radians
         */
        public float getMinPitch() {
            return this.minPitch;
        }

        /**
         * Returns the maximum pitch rotation.
         *
         * @return the maximum pitch in radians
         */
        public float getMaxPitch() {
            return this.maxPitch;
        }

        /**
         * Returns the minimum yaw rotation.
         *
         * @return the minimum yaw in radians
         */
        public float getMinYaw() {
            return this.minYaw;
        }

        /**
         * Returns the maximum yaw rotation.
         *
         * @return the maximum yaw in radians
         */
        public float getMaxYaw() {
            return this.maxYaw;
        }

        /**
         * Returns the minimum roll rotation.
         *
         * @return the minimum roll in radians
         */
        public float getMinRoll() {
            return this.minRoll;
        }

        /**
         * Returns the maximum roll rotation.
         *
         * @return the maximum roll in radians
         */
        public float getMaxRoll() {
            return this.maxRoll;
        }
    }
}
