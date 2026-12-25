package supersymmetry.client.renderer.handler.entity;

import net.minecraft.util.math.MathHelper;

import software.bernie.geckolib3.core.snapshot.BoneSnapshot;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import supersymmetry.common.entities.humanoid.EntityHumanoid;
import supersymmetry.common.entities.humanoid.HumanoidBone;
import supersymmetry.common.entities.humanoid.HumanoidBoneMask;

/**
 * Vanilla-style fallback pose for humanoid entities.
 * Applies classic biped sine limb swing, head look and a simple forward torso tilt directly to the GeckoLib rig. It is
 * used when fallback rendering is selected or when rig validation fails. The pose is written absolutely from the
 * bones rest snapshots each call, so it is the same if an entity is rendered multiple times in one frame. Bones owned
 * by an active authored clip are left untouched so the authored clip layer keeps priority over fallback motion.
 */
public final class HumanoidFallbackPose {

    /** Conversion factor from degrees to radians. */
    private static final float DEGREES_TO_RADIANS = (float) (Math.PI / 180.0);

    /** Frequency multiplier applied to the limb swing phase. */
    private static final float SWING_FREQUENCY = 0.6662F;

    /** Swing amplitude for upper legs. */
    private static final float LEG_SWING_AMPLITUDE = 1.4F;

    /** Swing amplitude for upper arms. */
    private static final float ARM_SWING_AMPLITUDE = 1.0F;

    /** Forward torso lean per unit of limb swing amount, in radians. */
    private static final float LEAN_AMPLITUDE = 0.08F;

    /**
     * Utility class constructor.
     */
    private HumanoidFallbackPose() {}

    /**
     * Applies the vanilla-style fallback pose to all present rig bones.
     *
     * @param rig          the resolved humanoid rig profile
     * @param entity       the rendered humanoid entity
     * @param partialTicks the render partial tick time
     */
    public static void apply(HumanoidRigProfile rig, EntityHumanoid entity, float partialTicks) {
        apply(rig, entity, partialTicks, HumanoidBoneMask.NONE);
    }

    /**
     * Applies the vanilla-style fallback pose to rig bones not owned by the active authored clip layer.
     * Full-body ownership masks skip the fallback layer entirely. Unowned bones are reset to their rest transforms
     * and then receive the fallback pose, while owned bones keep the transforms written by GeckoLib.
     *
     * @param rig          the resolved humanoid rig profile
     * @param entity       the rendered humanoid entity
     * @param partialTicks the render partial tick time
     * @param ownedMask    the bones owned by the active authored clip layer
     */
    public static void apply(HumanoidRigProfile rig, EntityHumanoid entity, float partialTicks,
                             HumanoidBoneMask ownedMask) {
        HumanoidBoneMask mask = ownedMask == null ? HumanoidBoneMask.NONE : ownedMask;
        if (mask.equals(HumanoidBoneMask.FULL_BODY)) {
            return;
        }

        float partial = MathHelper.clamp(partialTicks, 0F, 1F);
        int presentBoneCount = rig.getPresentBoneCount();
        for (int i = 0; i < presentBoneCount; i++) {
            if (!mask.owns(rig.getPresentBoneSlot(i))) {
                resetToRest(rig.getPresentBone(i));
            }
        }

        float limbSwingAmount = 0F;
        float limbSwing = 0F;
        if (entity.isEntityAlive()) {
            limbSwingAmount = entity.prevLimbSwingAmount +
                    (entity.limbSwingAmount - entity.prevLimbSwingAmount) * partial;
            limbSwing = entity.limbSwing - entity.limbSwingAmount * (1F - partial);
            if (entity.isChild()) {
                limbSwing *= 3F;
            }
            limbSwingAmount = MathHelper.clamp(limbSwingAmount, -1F, 1F);
        }

        float swing = limbSwing * SWING_FREQUENCY;
        float legSwing = MathHelper.cos(swing + (float) Math.PI) * LEG_SWING_AMPLITUDE * limbSwingAmount;
        float rightLegSwing = MathHelper.cos(swing) * LEG_SWING_AMPLITUDE * limbSwingAmount;
        float leftArmSwing = MathHelper.cos(swing) * ARM_SWING_AMPLITUDE * limbSwingAmount;
        float rightArmSwing = MathHelper.cos(swing + (float) Math.PI) * ARM_SWING_AMPLITUDE * limbSwingAmount;

        addRotationX(mask, rig.getLegLeftUpper(), HumanoidBone.LEG_LEFT_UPPER, legSwing);
        addRotationX(mask, rig.getLegRightUpper(), HumanoidBone.LEG_RIGHT_UPPER, rightLegSwing);
        addRotationX(mask, rig.getArmLeftUpper(), HumanoidBone.ARM_LEFT_UPPER, leftArmSwing);
        addRotationX(mask, rig.getArmRightUpper(), HumanoidBone.ARM_RIGHT_UPPER, rightArmSwing);

        float bodyYaw = interpolateYaw(entity.prevRenderYawOffset, entity.renderYawOffset, partial);
        float headYaw = interpolateYaw(entity.prevRotationYawHead, entity.rotationYawHead, partial);
        float netHeadYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
        float headPitch = entity.prevRotationPitch + (entity.rotationPitch - entity.prevRotationPitch) * partial;
        addRotationX(mask, rig.getHead(), HumanoidBone.HEAD, -headPitch * DEGREES_TO_RADIANS);
        addRotationY(mask, rig.getHead(), HumanoidBone.HEAD, -netHeadYaw * DEGREES_TO_RADIANS);

        addRotationX(mask, rig.getTorsoMiddle(), HumanoidBone.TORSO_MIDDLE, -LEAN_AMPLITUDE * limbSwingAmount);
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
     * Adds a rotation around the x axis to an unowned bone, if present.
     *
     * @param mask    the active authored clip ownership mask
     * @param bone    the bone to modify, or {@code null}
     * @param slot    the rig bone slot represented by {@code bone}
     * @param radians the rotation to add in radians
     */
    private static void addRotationX(HumanoidBoneMask mask, GeoBone bone, HumanoidBone slot, float radians) {
        if (bone != null && !mask.owns(slot)) {
            bone.setRotationX(bone.getRotationX() + radians);
        }
    }

    /**
     * Adds a rotation around the y axis to an unowned bone, if present.
     *
     * @param mask    the active authored clip ownership mask
     * @param bone    the bone to modify, or {@code null}
     * @param slot    the rig bone slot represented by {@code bone}
     * @param radians the rotation to add in radians
     */
    private static void addRotationY(HumanoidBoneMask mask, GeoBone bone, HumanoidBone slot, float radians) {
        if (bone != null && !mask.owns(slot)) {
            bone.setRotationY(bone.getRotationY() + radians);
        }
    }

    /**
     * Interpolates a yaw value between two ticks.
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
