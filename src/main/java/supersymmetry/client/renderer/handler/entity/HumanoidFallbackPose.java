package supersymmetry.client.renderer.handler.entity;

import net.minecraft.util.math.MathHelper;

import software.bernie.geckolib3.core.snapshot.BoneSnapshot;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import supersymmetry.common.entities.humanoid.EntityHumanoid;

/**
 * Vanilla-style fallback pose for humanoid entities.
 * Applies classic biped sine limb swing, head look and a simple forward torso tilt directly to the GeckoLib rig. It is
 * used when fallback rendering is selected or when rig validation fails. The pose is written absolutely from the
 * bones rest snapshots each call, so it is the same if an entity is rendered multiple times in one frame.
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

    private HumanoidFallbackPose() {}

    /**
     * Applies the vanilla-style fallback pose to the given rig.
     *
     * @param rig          the resolved humanoid rig profile
     * @param entity       the rendered humanoid entity
     * @param partialTicks the render partial tick time
     */
    public static void apply(HumanoidRigProfile rig, EntityHumanoid entity, float partialTicks) {
        float partial = MathHelper.clamp(partialTicks, 0F, 1F);
        for (GeoBone bone : rig.getPresentBones()) {
            resetToRest(bone);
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

        addRotationX(rig.getLegLeftUpper(), legSwing);
        addRotationX(rig.getLegRightUpper(), rightLegSwing);
        addRotationX(rig.getArmLeftUpper(), leftArmSwing);
        addRotationX(rig.getArmRightUpper(), rightArmSwing);

        float bodyYaw = interpolateYaw(entity.prevRenderYawOffset, entity.renderYawOffset, partial);
        float headYaw = interpolateYaw(entity.prevRotationYawHead, entity.rotationYawHead, partial);
        float netHeadYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
        float headPitch = entity.prevRotationPitch + (entity.rotationPitch - entity.prevRotationPitch) * partial;
        addRotationX(rig.getHead(), -headPitch * DEGREES_TO_RADIANS);
        addRotationY(rig.getHead(), -netHeadYaw * DEGREES_TO_RADIANS);

        addRotationX(rig.getTorsoMiddle(), -LEAN_AMPLITUDE * limbSwingAmount);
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
     * Adds a rotation around the x axis to a bone, if present.
     *
     * @param bone    the bone to modify, or {@code null}
     * @param radians the rotation to add in radians
     */
    private static void addRotationX(GeoBone bone, float radians) {
        if (bone != null) {
            bone.setRotationX(bone.getRotationX() + radians);
        }
    }

    /**
     * Adds a rotation around the y axis to a bone, if present.
     *
     * @param bone    the bone to modify, or {@code null}
     * @param radians the rotation to add in radians
     */
    private static void addRotationY(GeoBone bone, float radians) {
        if (bone != null) {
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
