package supersymmetry.client.renderer.handler.entity;

import net.minecraft.util.math.MathHelper;

import software.bernie.geckolib3.core.snapshot.BoneSnapshot;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import supersymmetry.SusyConfig;
import supersymmetry.common.entities.humanoid.EntityHumanoid;
import supersymmetry.common.entities.humanoid.HumanoidBone;
import supersymmetry.common.entities.humanoid.HumanoidBoneMask;

/**
 * Procedural locomotion pose layer for the shared humanoid rig.
 * Samples client-side movement from {@link HumanoidLocomotionState}, drives distance-based gait targets, resolves
 * legs with analytic two-bone IK, and distributes torso lean, twist and counter-rotation over the torso chain. Head
 * look-at and arm swing are applied last. The pose is written absolutely from each bone's rest snapshot and skips any
 * bone owned by the active authored clip mask, so it is idempotent when an entity is rendered more than once per frame.
 */
public final class HumanoidLocomotionPose {

    /** Conversion factor from degrees to radians. */
    private static final float DEGREES_TO_RADIANS = (float) (Math.PI / 180.0);

    /** Full circle in radians. */
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    /** Share of total torso pitch/yaw/roll assigned to the lower torso section. */
    private static final float TORSO_LOWER_WEIGHT = 0.25F;

    /** Share of total torso pitch/yaw/roll assigned to the middle torso section. */
    private static final float TORSO_MIDDLE_WEIGHT = 0.35F;

    /** Share of total torso pitch/yaw/roll assigned to the upper torso section. */
    private static final float TORSO_UPPER_WEIGHT = 0.40F;

    /** Base forward torso lean at walk speed, in radians, before torso distribution. */
    private static final float WALK_FORWARD_LEAN = 0.06F;

    /** Additional forward torso lean at full run speed, in radians, before torso distribution. */
    private static final float RUN_FORWARD_LEAN = 0.12F;

    /** Lateral torso lean while strafing, in radians, before torso distribution. */
    private static final float LATERAL_LEAN = 0.10F;

    /** Fraction of the movement direction yaw applied as torso twist. */
    private static final float MOVEMENT_TWIST_FACTOR = 0.35F;

    /** Maximum movement direction yaw considered for torso twist, in radians. */
    private static final float MAX_MOVEMENT_TWIST = 1.05F;

    /** Subtle torso counter-rotation oscillation from the gait phase, in radians, before torso distribution. */
    private static final float GAIT_COUNTER_TWIST = 0.05F;

    /** Arm swing amplitude at walk speed, in radians. */
    private static final float WALK_ARM_SWING = 0.38F;

    /** Additional arm swing amplitude at full run speed, in radians. */
    private static final float RUN_ARM_SWING = 0.35F;

    /** Subtle outward arm abduction, in radians, kept at all movement speeds. */
    private static final float ARM_ABDUCTION = 0.06F;

    /** Elbow bend at walk speed, in radians. */
    private static final float WALK_ELBOW_BEND = 0.14F;

    /** Additional elbow bend at full run speed, in radians. */
    private static final float RUN_ELBOW_BEND = 0.30F;

    /** Additional elbow bend factor applied to the forward swing of each arm. */
    private static final float FORWARD_SWING_ELBOW_BEND = 0.60F;

    /** Extra pelvis lowering beyond the geometric stride reach offset, in model units, to keep IK targets reachable. */
    private static final float REACH_BOB_MARGIN = 0.20F;

    /** Fraction of the walk gait cycle each foot spends on the ground. */
    private static final float WALK_STANCE_FRACTION = 0.5F;

    /**
     * Fraction of the run gait cycle each foot spends on the ground.
     * The longer run stride uses a shorter contact time and a flight phase to keep the foot sweep within leg reach.
     */
    private static final float RUN_STANCE_FRACTION = 0.25F;

    /** Leg swing amplitude at walk speed when foot IK is disabled, in radians. */
    private static final float WALK_LEG_SWING = 0.38F;

    /** Additional leg swing amplitude at full run speed when foot IK is disabled, in radians. */
    private static final float RUN_LEG_SWING = 0.22F;

    /** Knee bend at walk speed when foot IK is disabled, in radians. */
    private static final float WALK_KNEE_BEND = 0.55F;

    /** Additional knee bend at full run speed when foot IK is disabled, in radians. */
    private static final float RUN_KNEE_BEND = 0.25F;

    /** Maximum procedural head yaw relative to the torso, in radians. */
    private static final float MAX_HEAD_YAW = 1.30F;

    /** Maximum procedural head pitch relative to the torso, in radians. */
    private static final float MAX_HEAD_PITCH = 0.90F;

    /** Reusable algebraic two-bone solver for the legs. */
    private final HumanoidTwoBoneIK legSolver = new HumanoidTwoBoneIK();

    /** Scratch matrix element row 0, column 0 for the lower-torso rotation. */
    private float r00;

    /** Scratch matrix element row 0, column 1 for the lower-torso rotation. */
    private float r01;

    /** Scratch matrix element row 0, column 2 for the lower-torso rotation. */
    private float r02;

    /** Scratch matrix element row 1, column 0 for the lower-torso rotation. */
    private float r10;

    /** Scratch matrix element row 1, column 1 for the lower-torso rotation. */
    private float r11;

    /** Scratch matrix element row 1, column 2 for the lower-torso rotation. */
    private float r12;

    /** Scratch matrix element row 2, column 0 for the lower-torso rotation. */
    private float r20;

    /** Scratch matrix element row 2, column 1 for the lower-torso rotation. */
    private float r21;

    /** Scratch matrix element row 2, column 2 for the lower-torso rotation. */
    private float r22;

    /** Accumulated procedural torso pitch in radians, used to counter-rotate the head. */
    private float torsoAccumulatedPitch;

    /** Accumulated procedural torso yaw in radians, used to counter-rotate the head. */
    private float torsoAccumulatedYaw;

    /**
     * Applies the procedural locomotion pose to all rig bones not owned by the authored clip mask.
     * A full-body ownership mask suspends the locomotion layer entirely, leaving the authored clip pose untouched.
     *
     * @param rig          the resolved humanoid rig profile
     * @param entity       the rendered humanoid entity
     * @param partialTicks the render partial tick time
     * @param ownedMask    the bones owned by the active authored clip layer
     */
    public void apply(HumanoidRigProfile rig, EntityHumanoid entity, float partialTicks, HumanoidBoneMask ownedMask) {
        if (rig == null || entity == null || !rig.isValid()) {
            return;
        }
        HumanoidBoneMask mask = ownedMask == null ? HumanoidBoneMask.NONE : ownedMask;
        if (mask.equals(HumanoidBoneMask.FULL_BODY)) {
            return;
        }
        int presentBoneCount = rig.getPresentBoneCount();
        for (int i = 0; i < presentBoneCount; i++) {
            if (!mask.owns(rig.getPresentBoneSlot(i))) {
                resetToRest(rig.getPresentBone(i));
            }
        }

        HumanoidLocomotionState state = HumanoidLocomotionState.get(entity);
        state.updateFromEntity(entity, rig);
        float partial = MathHelper.clamp(partialTicks, 0.0F, 1.0F);
        float forward = state.getForward(partial);
        float strafe = state.getStrafe(partial);
        float phase = state.getPhase(partial);
        float speed = (float) Math.sqrt(forward * forward + strafe * strafe);
        float moveWeight = HumanoidLocomotionState.smoothstep(0.01F, 0.06F, speed);
        float runWeight = HumanoidLocomotionState.smoothstep(0.10F, 0.16F, speed);
        if (!entity.isEntityAlive()) {
            moveWeight = 0.0F;
            runWeight = 0.0F;
        }

        HumanoidRigProfile.GaitDefaults gait = rig.getGaitDefaults();
        float stride = gait.getWalkStrideLength() +
                (gait.getRunStrideLength() - gait.getWalkStrideLength()) * runWeight;
        float stepHeight = gait.getWalkStepHeight() +
                (gait.getRunStepHeight() - gait.getWalkStepHeight()) * runWeight;
        float stanceFraction = WALK_STANCE_FRACTION +
                (RUN_STANCE_FRACTION - WALK_STANCE_FRACTION) * runWeight;
        float legLength = averageLegLength(rig);
        float strideAmplitude = stride * stanceFraction * 0.5F;
        float reachOffset;
        if (legLength > strideAmplitude) {
            reachOffset = legLength -
                    (float) Math.sqrt(legLength * legLength - strideAmplitude * strideAmplitude);
        } else {
            reachOffset = legLength;
        }
        float reachDrop = reachOffset + REACH_BOB_MARGIN;

        float theta = TWO_PI * phase;
        float sinTheta = MathHelper.sin(theta);
        float cosTheta = MathHelper.cos(theta);
        float doubleSupport = 0.5F + 0.5F * MathHelper.cos(2.0F * theta);
        float pelvisSway = -sinTheta * stepHeight * 0.25F * moveWeight;

        float directionX = 0.0F;
        float directionForward = 1.0F;
        if (speed > 1.0E-4F) {
            directionX = strafe / speed;
            directionForward = forward / speed;
        }
        float moveX = directionX;
        float moveZ = -directionForward;
        float leftPhase = phase;
        float rightPhase = phase + 0.5F;
        if (rightPhase >= 1.0F) {
            rightPhase -= 1.0F;
        }
        float weightedAmplitude = strideAmplitude * moveWeight;
        float weightedStepHeight = stepHeight * moveWeight;
        float strideOffsetLeft = gaitCurve(leftPhase, stanceFraction) * weightedAmplitude;
        float strideOffsetRight = gaitCurve(rightPhase, stanceFraction) * weightedAmplitude;
        float liftLeft = gaitLift(leftPhase, stanceFraction) * weightedStepHeight;
        float liftRight = gaitLift(rightPhase, stanceFraction) * weightedStepHeight;

        // Walking lowers the pelvis at double support where the feet are most spread. Running keeps a baseline
        // lowering for its shorter stance and adds a smaller bob. The geometric clamp guarantees both IK legs can
        // still reach their targets at every phase and blend weight.
        float walkDrop = Math.max(stepHeight * 0.5F, reachDrop) * doubleSupport;
        float runDrop = reachDrop + stepHeight * 0.25F * doubleSupport;
        float blendedDrop = walkDrop + (runDrop - walkDrop) * runWeight;
        float horizontalReach = Math.max(Math.abs(strideOffsetLeft), Math.abs(strideOffsetRight)) +
                Math.abs(pelvisSway);
        float requiredDrop = (horizontalReach < legLength
                ? legLength - (float) Math.sqrt(legLength * legLength - horizontalReach * horizontalReach)
                : legLength) + REACH_BOB_MARGIN * moveWeight;
        float pelvisBob = -Math.max(blendedDrop * moveWeight, requiredDrop);

        float motionLateral = speed > 1.0E-4F ? strafe / speed : 0.0F;
        float motionForward = speed > 1.0E-4F ? forward / speed : 0.0F;
        float desiredPitch = -(WALK_FORWARD_LEAN + RUN_FORWARD_LEAN * runWeight) * moveWeight * motionForward;
        float desiredRoll = -LATERAL_LEAN * moveWeight * motionLateral;
        float movementYaw = (float) Math.atan2(strafe, Math.abs(forward) + 1.0E-4F);
        movementYaw = MathHelper.clamp(movementYaw, -MAX_MOVEMENT_TWIST, MAX_MOVEMENT_TWIST);
        float desiredYaw = -MOVEMENT_TWIST_FACTOR * movementYaw * moveWeight +
                sinTheta * GAIT_COUNTER_TWIST * moveWeight;

        if (SusyConfig.humanoidTorsoSolver) {
            applyTorsoSection(rig.getTorsoLower(), HumanoidBone.TORSO_LOWER, mask,
                    rig.getTorsoLowerLimits(), desiredPitch * TORSO_LOWER_WEIGHT,
                    desiredYaw * TORSO_LOWER_WEIGHT, desiredRoll * TORSO_LOWER_WEIGHT);
            applyTorsoSection(rig.getTorsoMiddle(), HumanoidBone.TORSO_MIDDLE, mask,
                    rig.getTorsoMiddleLimits(), desiredPitch * TORSO_MIDDLE_WEIGHT,
                    desiredYaw * TORSO_MIDDLE_WEIGHT, desiredRoll * TORSO_MIDDLE_WEIGHT);
            applyTorsoSection(rig.getTorsoUpper(), HumanoidBone.TORSO_UPPER, mask,
                    rig.getTorsoUpperLimits(), desiredPitch * TORSO_UPPER_WEIGHT,
                    desiredYaw * TORSO_UPPER_WEIGHT, desiredRoll * TORSO_UPPER_WEIGHT);
        }

        GeoBone torsoLower = rig.getTorsoLower();
        if (torsoLower != null && !mask.owns(HumanoidBone.TORSO_LOWER)) {
            addRenderPositionOffset(torsoLower, pelvisSway, pelvisBob, 0.0F);
        }

        applyArms(rig, mask, cosTheta, runWeight, moveWeight);
        if (SusyConfig.humanoidFootIK && hasUsableLegLengths(rig)) {
            applyLegIK(rig, mask, strideOffsetLeft, strideOffsetRight, liftLeft, liftRight, moveX, moveZ);
        } else {
            applySimpleLegSwing(rig, mask, cosTheta, sinTheta, moveWeight, runWeight);
        }

        this.torsoAccumulatedPitch = 0.0F;
        this.torsoAccumulatedYaw = 0.0F;
        accumulateTorsoRotation(rig.getTorsoLower());
        accumulateTorsoRotation(rig.getTorsoMiddle());
        accumulateTorsoRotation(rig.getTorsoUpper());
        if (SusyConfig.humanoidLookAt && entity.isEntityAlive()) {
            applyHeadLook(rig, entity, partial, mask);
        }
    }

    /**
     * Applies one distributed torso section rotation, clamped to the section's profile limits.
     *
     * @param bone   the torso bone to modify, or {@code null}
     * @param slot   the rig bone slot represented by {@code bone}
     * @param mask   the active authored clip ownership mask
     * @param limits the angular limits for this torso section
     * @param pitch  desired pitch rotation in radians
     * @param yaw    desired yaw rotation in radians
     * @param roll   desired roll rotation in radians
     */
    private static void applyTorsoSection(GeoBone bone, HumanoidBone slot, HumanoidBoneMask mask,
                                          HumanoidRigProfile.TorsoLimits limits, float pitch, float yaw, float roll) {
        if (bone == null || mask.owns(slot) || limits == null) {
            return;
        }
        bone.setRotationX(bone.getRotationX() +
                MathHelper.clamp(pitch, limits.getMinPitch(), limits.getMaxPitch()));
        bone.setRotationY(bone.getRotationY() +
                MathHelper.clamp(yaw, limits.getMinYaw(), limits.getMaxYaw()));
        bone.setRotationZ(bone.getRotationZ() +
                MathHelper.clamp(roll, limits.getMinRoll(), limits.getMaxRoll()));
    }

    /**
     * Returns the normalized forward foot offset for a leg phase.
     * During the stance fraction of the cycle the foot moves linearly backward relative to the body, matching the
     * distance travelled by the entity so planted feet do not slide. During the swing remainder it moves smoothly
     * forward again using a cubic smooth step.
     *
     * @param legPhase       the wrapped leg phase in the range {@code [0, 1)}
     * @param stanceFraction the fraction of the cycle the foot spends in stance
     * @return the normalized offset in the range {@code [-1, 1]}, positive toward the movement direction
     */
    private static float gaitCurve(float legPhase, float stanceFraction) {
        if (legPhase < stanceFraction) {
            return 1.0F - 2.0F * legPhase / stanceFraction;
        }
        float swing = (legPhase - stanceFraction) / (1.0F - stanceFraction);
        float smooth = swing * swing * (3.0F - 2.0F * swing);
        return 2.0F * smooth - 1.0F;
    }

    /**
     * Returns the normalized foot lift for a leg phase.
     * The foot stays on the ground during stance and rises in a smooth sine arc during the swing remainder.
     *
     * @param legPhase       the wrapped leg phase in the range {@code [0, 1)}
     * @param stanceFraction the fraction of the cycle the foot spends in stance
     * @return the lift factor in the range {@code [0, 1]}
     */
    private static float gaitLift(float legPhase, float stanceFraction) {
        if (legPhase < stanceFraction) {
            return 0.0F;
        }
        float swing = (legPhase - stanceFraction) / (1.0F - stanceFraction);
        return MathHelper.sin((float) Math.PI * swing);
    }

    /**
     * Applies procedural arm swing, elbow bend and slight outward abduction to unowned arm bones.
     *
     * @param rig        the resolved rig profile
     * @param mask       the active authored clip ownership mask
     * @param cosTheta   cosine of the leg gait phase
     * @param runWeight  run blend weight
     * @param moveWeight movement blend weight
     */
    private static void applyArms(HumanoidRigProfile rig, HumanoidBoneMask mask, float cosTheta, float runWeight,
                                  float moveWeight) {
        float armSwing = (WALK_ARM_SWING + RUN_ARM_SWING * runWeight) * moveWeight;
        float leftSwingX = -cosTheta * armSwing;
        float rightSwingX = cosTheta * armSwing;
        float elbowBend = (WALK_ELBOW_BEND + RUN_ELBOW_BEND * runWeight) * moveWeight;
        float leftLowerX = elbowBend + Math.max(0.0F, leftSwingX) * FORWARD_SWING_ELBOW_BEND;
        float rightLowerX = elbowBend + Math.max(0.0F, rightSwingX) * FORWARD_SWING_ELBOW_BEND;
        float abduction = ARM_ABDUCTION * (0.5F + 0.5F * moveWeight);

        GeoBone leftUpper = rig.getArmLeftUpper();
        if (leftUpper != null && !mask.owns(HumanoidBone.ARM_LEFT_UPPER)) {
            leftUpper.setRotationX(leftUpper.getRotationX() + leftSwingX);
            leftUpper.setRotationZ(leftUpper.getRotationZ() - abduction);
        }
        GeoBone leftLower = rig.getArmLeftLower();
        if (leftLower != null && !mask.owns(HumanoidBone.ARM_LEFT_LOWER)) {
            leftLower.setRotationX(leftLower.getRotationX() + leftLowerX);
        }
        GeoBone rightUpper = rig.getArmRightUpper();
        if (rightUpper != null && !mask.owns(HumanoidBone.ARM_RIGHT_UPPER)) {
            rightUpper.setRotationX(rightUpper.getRotationX() + rightSwingX);
            rightUpper.setRotationZ(rightUpper.getRotationZ() + abduction);
        }
        GeoBone rightLower = rig.getArmRightLower();
        if (rightLower != null && !mask.owns(HumanoidBone.ARM_RIGHT_LOWER)) {
            rightLower.setRotationX(rightLower.getRotationX() + rightLowerX);
        }
    }

    /**
     * Applies analytic two-bone IK to both legs, keeping the soles on their ground targets while the pelvis moves.
     *
     * @param rig               the resolved rig profile
     * @param mask              the active authored clip ownership mask
     * @param strideOffsetLeft  left foot forward offset along the movement direction
     * @param strideOffsetRight right foot forward offset along the movement direction
     * @param liftLeft          left foot lift height
     * @param liftRight         right foot lift height
     * @param moveX             local X component of the unit movement direction
     * @param moveZ             local Z component of the unit movement direction
     */
    private void applyLegIK(HumanoidRigProfile rig, HumanoidBoneMask mask, float strideOffsetLeft,
                            float strideOffsetRight, float liftLeft, float liftRight, float moveX, float moveZ) {
        GeoBone torsoLower = rig.getTorsoLower();
        float parentRotX = torsoLower == null ? 0.0F : torsoLower.getRotationX();
        float parentRotY = torsoLower == null ? 0.0F : torsoLower.getRotationY();
        float parentRotZ = torsoLower == null ? 0.0F : torsoLower.getRotationZ();
        setRotationMatrix(parentRotX, parentRotY, parentRotZ);
        float parentPivotX = torsoLower == null ? 0.0F : torsoLower.getPivotX();
        float parentPivotY = torsoLower == null ? 0.0F : torsoLower.getPivotY();
        float parentPivotZ = torsoLower == null ? 0.0F : torsoLower.getPivotZ();
        float parentOffsetX = torsoLower == null ? 0.0F : -torsoLower.getPositionX();
        float parentOffsetY = torsoLower == null ? 0.0F : torsoLower.getPositionY();
        float parentOffsetZ = torsoLower == null ? 0.0F : torsoLower.getPositionZ();

        solveLeg(rig.getLegLeftUpper(), rig.getLegLeftLower(), HumanoidBone.LEG_LEFT_UPPER,
                HumanoidBone.LEG_LEFT_LOWER, mask, rig.getLegLeft(), strideOffsetLeft, liftLeft, moveX, moveZ,
                parentPivotX, parentPivotY, parentPivotZ, parentOffsetX, parentOffsetY, parentOffsetZ);
        solveLeg(rig.getLegRightUpper(), rig.getLegRightLower(), HumanoidBone.LEG_RIGHT_UPPER,
                HumanoidBone.LEG_RIGHT_LOWER, mask, rig.getLegRight(), strideOffsetRight, liftRight, moveX, moveZ,
                parentPivotX, parentPivotY, parentPivotZ, parentOffsetX, parentOffsetY, parentOffsetZ);
    }

    /**
     * Solves and writes one leg chain with two-bone IK, skipping the chain when an authored clip owns either bone.
     *
     * @param upperBone       upper-leg bone, or {@code null}
     * @param lowerBone       lower-leg bone, or {@code null}
     * @param upperSlot       rig slot for the upper-leg bone
     * @param lowerSlot       rig slot for the lower-leg bone
     * @param mask            the active authored clip ownership mask
     * @param limb            limb measurements and pole direction
     * @param strideOffset    foot offset along the movement direction
     * @param lift            foot lift height
     * @param moveX           local X component of the unit movement direction
     * @param moveZ           local Z component of the unit movement direction
     * @param parentPivotX    lower-torso pivot X in model units
     * @param parentPivotY    lower-torso pivot Y in model units
     * @param parentPivotZ    lower-torso pivot Z in model units
     * @param parentOffsetX   lower-torso render X translation in model units
     * @param parentOffsetY   lower-torso render Y translation in model units
     * @param parentOffsetZ   lower-torso render Z translation in model units
     */
    private void solveLeg(GeoBone upperBone, GeoBone lowerBone, HumanoidBone upperSlot, HumanoidBone lowerSlot,
                          HumanoidBoneMask mask, HumanoidRigProfile.Limb limb, float strideOffset, float lift,
                          float moveX, float moveZ, float parentPivotX, float parentPivotY, float parentPivotZ,
                          float parentOffsetX, float parentOffsetY, float parentOffsetZ) {
        if (upperBone == null || lowerBone == null || limb == null ||
                mask.owns(upperSlot) || mask.owns(lowerSlot)) {
            return;
        }
        float restX = upperBone.getPivotX();
        float restZ = upperBone.getPivotZ();
        float restY = upperBone.getPivotY() - limb.getTotalLength();
        float targetX = restX + moveX * strideOffset;
        float targetY = restY + lift;
        float targetZ = restZ + moveZ * strideOffset;

        float relativeX = targetX - parentOffsetX - parentPivotX;
        float relativeY = targetY - parentOffsetY - parentPivotY;
        float relativeZ = targetZ - parentOffsetZ - parentPivotZ;
        float rotatedX = this.r00 * relativeX + this.r10 * relativeY + this.r20 * relativeZ;
        float rotatedY = this.r01 * relativeX + this.r11 * relativeY + this.r21 * relativeZ;
        float rotatedZ = this.r02 * relativeX + this.r12 * relativeY + this.r22 * relativeZ;
        float localTargetX = rotatedX - (upperBone.getPivotX() - parentPivotX);
        float localTargetY = rotatedY - (upperBone.getPivotY() - parentPivotY);
        float localTargetZ = rotatedZ - (upperBone.getPivotZ() - parentPivotZ);

        this.legSolver.solve(localTargetX, localTargetY, localTargetZ, limb.getUpperLength(),
                limb.getLowerLength(), limb.getPoleX(), limb.getPoleY(), limb.getPoleZ());
        upperBone.setRotationX(upperBone.getRotationX() + this.legSolver.getUpperRotationX());
        upperBone.setRotationY(upperBone.getRotationY() + this.legSolver.getUpperRotationY());
        upperBone.setRotationZ(upperBone.getRotationZ() + this.legSolver.getUpperRotationZ());
        lowerBone.setRotationX(lowerBone.getRotationX() + this.legSolver.getLowerRotationX());
        lowerBone.setRotationY(lowerBone.getRotationY() + this.legSolver.getLowerRotationY());
        lowerBone.setRotationZ(lowerBone.getRotationZ() + this.legSolver.getLowerRotationZ());
    }

    /**
     * Applies a simple sinusoidal leg swing and knee bend when foot IK is disabled.
     *
     * @param rig        the resolved rig profile
     * @param mask       the active authored clip ownership mask
     * @param cosTheta   cosine of the leg gait phase
     * @param sinTheta   sine of the leg gait phase
     * @param moveWeight movement blend weight
     * @param runWeight  run blend weight
     */
    private static void applySimpleLegSwing(HumanoidRigProfile rig, HumanoidBoneMask mask, float cosTheta,
                                            float sinTheta, float moveWeight, float runWeight) {
        float swingAmplitude = (WALK_LEG_SWING + RUN_LEG_SWING * runWeight) * moveWeight;
        float kneeAmplitude = (WALK_KNEE_BEND + RUN_KNEE_BEND * runWeight) * moveWeight;
        float leftSwing = cosTheta * swingAmplitude;
        float rightSwing = -cosTheta * swingAmplitude;
        float leftKnee = -Math.max(0.0F, -sinTheta) * kneeAmplitude;
        float rightKnee = -Math.max(0.0F, sinTheta) * kneeAmplitude;
        applySimpleLeg(rig.getLegLeftUpper(), rig.getLegLeftLower(), HumanoidBone.LEG_LEFT_UPPER,
                HumanoidBone.LEG_LEFT_LOWER, mask, leftSwing, leftKnee);
        applySimpleLeg(rig.getLegRightUpper(), rig.getLegRightLower(), HumanoidBone.LEG_RIGHT_UPPER,
                HumanoidBone.LEG_RIGHT_LOWER, mask, rightSwing, rightKnee);
    }

    /**
     * Applies simple leg swing rotations to one unowned leg chain.
     *
     * @param upperBone  upper-leg bone, or {@code null}
     * @param lowerBone  lower-leg bone, or {@code null}
     * @param upperSlot  rig slot for the upper-leg bone
     * @param lowerSlot  rig slot for the lower-leg bone
     * @param mask       the active authored clip ownership mask
     * @param upperSwing upper-leg pitch rotation in radians
     * @param kneeBend   lower-leg knee bend rotation in radians
     */
    private static void applySimpleLeg(GeoBone upperBone, GeoBone lowerBone, HumanoidBone upperSlot,
                                       HumanoidBone lowerSlot, HumanoidBoneMask mask, float upperSwing,
                                       float kneeBend) {
        if (upperBone == null || lowerBone == null ||
                mask.owns(upperSlot) || mask.owns(lowerSlot)) {
            return;
        }
        upperBone.setRotationX(upperBone.getRotationX() + upperSwing);
        lowerBone.setRotationX(lowerBone.getRotationX() + kneeBend);
    }

    /**
     * Applies procedural head look-at tracking on the head bone when it is not owned by an authored clip.
     *
     * @param rig          the resolved rig profile
     * @param entity       the rendered humanoid entity
     * @param partialTicks the render partial tick time
     * @param mask         the active authored clip ownership mask
     */
    private void applyHeadLook(HumanoidRigProfile rig, EntityHumanoid entity, float partialTicks,
                               HumanoidBoneMask mask) {
        GeoBone head = rig.getHead();
        if (head == null || mask.owns(HumanoidBone.HEAD)) {
            return;
        }
        float bodyYaw = interpolateYaw(entity.prevRenderYawOffset, entity.renderYawOffset, partialTicks);
        float headYaw = interpolateYaw(entity.prevRotationYawHead, entity.rotationYawHead, partialTicks);
        float netHeadYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
        float headPitch = entity.prevRotationPitch +
                (entity.rotationPitch - entity.prevRotationPitch) * partialTicks;
        float targetYaw = -netHeadYaw * DEGREES_TO_RADIANS - this.torsoAccumulatedYaw;
        float targetPitch = -headPitch * DEGREES_TO_RADIANS - this.torsoAccumulatedPitch;
        head.setRotationX(head.getRotationX() +
                MathHelper.clamp(targetPitch, -MAX_HEAD_PITCH, MAX_HEAD_PITCH));
        head.setRotationY(head.getRotationY() +
                MathHelper.clamp(targetYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW));
    }

    /**
     * Adds one torso bone's deviation from its rest rotation to the accumulated torso pitch and yaw.
     *
     * @param bone the torso bone to accumulate, or {@code null}
     */
    private void accumulateTorsoRotation(GeoBone bone) {
        if (bone == null) {
            return;
        }
        BoneSnapshot rest = bone.getInitialSnapshot();
        float restX = rest == null ? 0.0F : rest.rotationValueX;
        float restY = rest == null ? 0.0F : rest.rotationValueY;
        this.torsoAccumulatedPitch += bone.getRotationX() - restX;
        this.torsoAccumulatedYaw += bone.getRotationY() - restY;
    }

    /**
     * Computes a GeckoLib-compatible rotation matrix using the {@code Rz * Ry * Rx} order into scratch fields.
     *
     * @param rotX rotation around the x axis in radians
     * @param rotY rotation around the y axis in radians
     * @param rotZ rotation around the z axis in radians
     */
    private void setRotationMatrix(float rotX, float rotY, float rotZ) {
        float cx = MathHelper.cos(rotX);
        float sx = MathHelper.sin(rotX);
        float cy = MathHelper.cos(rotY);
        float sy = MathHelper.sin(rotY);
        float cz = MathHelper.cos(rotZ);
        float sz = MathHelper.sin(rotZ);
        this.r00 = cz * cy;
        this.r01 = cz * sy * sx - sz * cx;
        this.r02 = cz * sy * cx + sz * sx;
        this.r10 = sz * cy;
        this.r11 = sz * sy * sx + cz * cx;
        this.r12 = sz * sy * cx - cz * sx;
        this.r20 = -sy;
        this.r21 = cy * sx;
        this.r22 = cy * cx;
    }

    /**
     * Adds a translation expressed in render-space model units to a bone's current position offsets.
     *
     * @param bone the bone to translate
     * @param dx   render-space X translation in model units
     * @param dy   render-space Y translation in model units
     * @param dz   render-space Z translation in model units
     */
    private static void addRenderPositionOffset(GeoBone bone, float dx, float dy, float dz) {
        bone.setPositionX(bone.getPositionX() - dx);
        bone.setPositionY(bone.getPositionY() + dy);
        bone.setPositionZ(bone.getPositionZ() + dz);
    }

    /**
     * Computes the average total leg length in model units.
     *
     * @param rig the resolved rig profile
     * @return the average leg length
     */
    private static float averageLegLength(HumanoidRigProfile rig) {
        HumanoidRigProfile.Limb left = rig.getLegLeft();
        HumanoidRigProfile.Limb right = rig.getLegRight();
        return (left.getTotalLength() + right.getTotalLength()) * 0.5F;
    }

    /**
     * Returns whether both legs have valid positive lengths for analytic IK.
     *
     * @param rig the resolved rig profile
     * @return {@code true} when both legs can be solved
     */
    private static boolean hasUsableLegLengths(HumanoidRigProfile rig) {
        HumanoidRigProfile.Limb left = rig.getLegLeft();
        HumanoidRigProfile.Limb right = rig.getLegRight();
        return left.getUpperLength() > 0.0F && left.getLowerLength() > 0.0F &&
                right.getUpperLength() > 0.0F && right.getLowerLength() > 0.0F;
    }

    /**
     * Resets a bone to the rotation, position and scale stored in its initial rest snapshot.
     *
     * @param bone the bone to reset
     */
    private static void resetToRest(GeoBone bone) {
        BoneSnapshot rest = bone.getInitialSnapshot();
        if (rest == null) {
            return;
        }
        bone.setRotationX(rest.rotationValueX);
        bone.setRotationY(rest.rotationValueY);
        bone.setRotationZ(rest.rotationValueZ);
        bone.setPositionX(rest.positionOffsetX);
        bone.setPositionY(rest.positionOffsetY);
        bone.setPositionZ(rest.positionOffsetZ);
        bone.setScaleX(rest.scaleValueX);
        bone.setScaleY(rest.scaleValueY);
        bone.setScaleZ(rest.scaleValueZ);
    }

    /**
     * Interpolates a yaw angle between two ticks using wrapped angular difference.
     *
     * @param previous the previous yaw
     * @param current  the current yaw
     * @param partial  the interpolation factor
     * @return the interpolated yaw
     */
    private static float interpolateYaw(float previous, float current, float partial) {
        return previous + MathHelper.wrapDegrees(current - previous) * partial;
    }
}
