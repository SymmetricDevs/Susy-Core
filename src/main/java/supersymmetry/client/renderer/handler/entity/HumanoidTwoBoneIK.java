package supersymmetry.client.renderer.handler.entity;

/**
 * Allocation-free analytic two-bone inverse kinematics solver for the humanoid rig.
 * The chain starts at the local origin, bends toward a pole direction and reaches a target with two segments. The
 * solver computes the middle joint and writes GeckoLib-compatible local Euler rotations for the upper and lower
 * bones. All inputs and outputs are expressed in the parent space of the upper bone, using the rig's rest pose where
 * a hanging limb points along {@code (0, -1, 0)}. Degenerate targets, out-of-reach targets and parallel pole vectors
 * are clamped or given a deterministic fallback so the solver never produces non-finite rotations.
 */
public final class HumanoidTwoBoneIK {

    /** Small epsilon used to avoid division by zero. */
    private static final float EPSILON = 1.0E-5F;

    /** Minimum reachable distance from the upper bone pivot to the end target. */
    private static final float MIN_REACH_MARGIN = 1.0E-4F;

    /** Mutable rotation matrix row 0, column 0 used while converting a direction to an Euler rotation. */
    private float m00;

    /** Mutable rotation matrix row 0, column 1 used while converting a direction to an Euler rotation. */
    private float m01;

    /** Mutable rotation matrix row 0, column 2 used while converting a direction to an Euler rotation. */
    private float m02;

    /** Mutable rotation matrix row 1, column 0 used while converting a direction to an Euler rotation. */
    private float m10;

    /** Mutable rotation matrix row 1, column 1 used while converting a direction to an Euler rotation. */
    private float m11;

    /** Mutable rotation matrix row 1, column 2 used while converting a direction to an Euler rotation. */
    private float m12;

    /** Mutable rotation matrix row 2, column 0 used while converting a direction to an Euler rotation. */
    private float m20;

    /** Mutable rotation matrix row 2, column 1 used while converting a direction to an Euler rotation. */
    private float m21;

    /** Mutable rotation matrix row 2, column 2 used while converting a direction to an Euler rotation. */
    private float m22;

    /** X coordinate of the solved middle joint relative to the upper bone pivot. */
    private float kneeX;

    /** Y coordinate of the solved middle joint relative to the upper bone pivot. */
    private float kneeY;

    /** Z coordinate of the solved middle joint relative to the upper bone pivot. */
    private float kneeZ;

    /** X coordinate of the clamped end effector relative to the upper bone pivot. */
    private float endX;

    /** Y coordinate of the clamped end effector relative to the upper bone pivot. */
    private float endY;

    /** Z coordinate of the clamped end effector relative to the upper bone pivot. */
    private float endZ;

    /** Local X Euler rotation, in radians, for the upper bone. */
    private float upperRotationX;

    /** Local Y Euler rotation, in radians, for the upper bone. */
    private float upperRotationY;

    /** Local Z Euler rotation, in radians, for the upper bone. */
    private float upperRotationZ;

    /** Local X Euler rotation, in radians, for the lower bone. */
    private float lowerRotationX;

    /** Local Y Euler rotation, in radians, for the lower bone. */
    private float lowerRotationY;

    /** Local Z Euler rotation, in radians, for the lower bone. */
    private float lowerRotationZ;

    /**
     * Creates a reusable two-bone solver. Instances hold scratch state and are not thread-safe.
     */
    public HumanoidTwoBoneIK() {}

    /**
     * Solves a two-bone chain from the local origin to a target.
     *
     * @param targetX     target X in parent-space units
     * @param targetY     target Y in parent-space units
     * @param targetZ     target Z in parent-space units
     * @param upperLength length of the upper bone in parent-space units
     * @param lowerLength length of the lower bone from its pivot to the end effector in parent-space units
     * @param poleX       X component of the middle-joint pole direction
     * @param poleY       Y component of the middle-joint pole direction
     * @param poleZ       Z component of the middle-joint pole direction
     */
    public void solve(float targetX, float targetY, float targetZ, float upperLength, float lowerLength,
                      float poleX, float poleY, float poleZ) {
        this.resetOutputs();
        if (!(upperLength > EPSILON) || !(lowerLength > EPSILON)) {
            return;
        }

        float targetDistanceSq = targetX * targetX + targetY * targetY + targetZ * targetZ;
        float targetDistance;
        float dirX;
        float dirY;
        float dirZ;
        if (targetDistanceSq > EPSILON * EPSILON) {
            targetDistance = (float) Math.sqrt(targetDistanceSq);
            dirX = targetX / targetDistance;
            dirY = targetY / targetDistance;
            dirZ = targetZ / targetDistance;
        } else {
            targetDistance = 0.0F;
            dirX = 0.0F;
            dirY = -1.0F;
            dirZ = 0.0F;
        }

        float minimumReach = Math.abs(upperLength - lowerLength) + MIN_REACH_MARGIN;
        float maximumReach = upperLength + lowerLength - MIN_REACH_MARGIN;
        float reachableDistance = clamp(targetDistance, minimumReach, maximumReach);

        float along = (upperLength * upperLength - lowerLength * lowerLength +
                reachableDistance * reachableDistance) / (2.0F * reachableDistance);
        float heightSq = upperLength * upperLength - along * along;
        float bendHeight = heightSq > 0.0F ? (float) Math.sqrt(heightSq) : 0.0F;

        float poleDot = poleX * dirX + poleY * dirY + poleZ * dirZ;
        float perpendicularX = poleX - dirX * poleDot;
        float perpendicularY = poleY - dirY * poleDot;
        float perpendicularZ = poleZ - dirZ * poleDot;
        float perpendicularLengthSq = perpendicularX * perpendicularX + perpendicularY * perpendicularY +
                perpendicularZ * perpendicularZ;
        if (!(perpendicularLengthSq > EPSILON * EPSILON)) {
            perpendicularX = -dirZ;
            perpendicularY = 0.0F;
            perpendicularZ = dirX;
            if (Math.abs(dirY) > 0.9F) {
                perpendicularX = 1.0F;
                perpendicularY = 0.0F;
                perpendicularZ = 0.0F;
            }
            float fallbackDot = perpendicularX * dirX + perpendicularY * dirY + perpendicularZ * dirZ;
            perpendicularX -= dirX * fallbackDot;
            perpendicularY -= dirY * fallbackDot;
            perpendicularZ -= dirZ * fallbackDot;
            perpendicularLengthSq = perpendicularX * perpendicularX + perpendicularY * perpendicularY +
                    perpendicularZ * perpendicularZ;
        }
        if (perpendicularLengthSq > EPSILON * EPSILON) {
            float inversePerpendicular = 1.0F / (float) Math.sqrt(perpendicularLengthSq);
            perpendicularX *= inversePerpendicular;
            perpendicularY *= inversePerpendicular;
            perpendicularZ *= inversePerpendicular;
        } else {
            perpendicularX = 0.0F;
            perpendicularY = 0.0F;
            perpendicularZ = 0.0F;
        }

        this.kneeX = dirX * along + perpendicularX * bendHeight;
        this.kneeY = dirY * along + perpendicularY * bendHeight;
        this.kneeZ = dirZ * along + perpendicularZ * bendHeight;
        this.endX = dirX * reachableDistance;
        this.endY = dirY * reachableDistance;
        this.endZ = dirZ * reachableDistance;

        float upperDirX = this.kneeX / upperLength;
        float upperDirY = this.kneeY / upperLength;
        float upperDirZ = this.kneeZ / upperLength;
        float upperDirLength = (float) Math.sqrt(upperDirX * upperDirX + upperDirY * upperDirY +
                upperDirZ * upperDirZ);
        if (!(upperDirLength > EPSILON)) {
            return;
        }
        upperDirX /= upperDirLength;
        upperDirY /= upperDirLength;
        upperDirZ /= upperDirLength;

        float lowerDirX = this.endX - this.kneeX;
        float lowerDirY = this.endY - this.kneeY;
        float lowerDirZ = this.endZ - this.kneeZ;
        float lowerDirLength = (float) Math.sqrt(lowerDirX * lowerDirX + lowerDirY * lowerDirY +
                lowerDirZ * lowerDirZ);
        if (!(lowerDirLength > EPSILON)) {
            return;
        }
        lowerDirX /= lowerDirLength;
        lowerDirY /= lowerDirLength;
        lowerDirZ /= lowerDirLength;

        this.setRotationFromDown(upperDirX, upperDirY, upperDirZ);
        float upperM00 = this.m00;
        float upperM01 = this.m01;
        float upperM02 = this.m02;
        float upperM10 = this.m10;
        float upperM11 = this.m11;
        float upperM12 = this.m12;
        float upperM20 = this.m20;
        float upperM21 = this.m21;
        float upperM22 = this.m22;
        this.extractEuler(true);

        float localLowerX = upperM00 * lowerDirX + upperM10 * lowerDirY + upperM20 * lowerDirZ;
        float localLowerY = upperM01 * lowerDirX + upperM11 * lowerDirY + upperM21 * lowerDirZ;
        float localLowerZ = upperM02 * lowerDirX + upperM12 * lowerDirY + upperM22 * lowerDirZ;
        this.setRotationFromDown(localLowerX, localLowerY, localLowerZ);
        this.extractEuler(false);
    }

    /**
     * Resets all outputs to rest values before a solve so invalid inputs leave the chain straight.
     */
    private void resetOutputs() {
        this.kneeX = 0.0F;
        this.kneeY = 0.0F;
        this.kneeZ = 0.0F;
        this.endX = 0.0F;
        this.endY = 0.0F;
        this.endZ = 0.0F;
        this.upperRotationX = 0.0F;
        this.upperRotationY = 0.0F;
        this.upperRotationZ = 0.0F;
        this.lowerRotationX = 0.0F;
        this.lowerRotationY = 0.0F;
        this.lowerRotationZ = 0.0F;
    }

    /**
     * Builds the minimal rotation matrix that maps the rest limb direction {@code (0, -1, 0)} to a unit direction.
     * The matrix is stored in the mutable matrix fields for subsequent Euler extraction or vector transforms.
     *
     * @param dirX unit direction X
     * @param dirY unit direction Y
     * @param dirZ unit direction Z
     */
    private void setRotationFromDown(float dirX, float dirY, float dirZ) {
        float axisX = -dirZ;
        float axisZ = dirX;
        float sinAngle = (float) Math.sqrt(axisX * axisX + axisZ * axisZ);
        float cosAngle = -dirY;
        if (sinAngle <= EPSILON) {
            if (cosAngle >= 0.0F) {
                this.m00 = 1.0F;
                this.m01 = 0.0F;
                this.m02 = 0.0F;
                this.m10 = 0.0F;
                this.m11 = 1.0F;
                this.m12 = 0.0F;
                this.m20 = 0.0F;
                this.m21 = 0.0F;
                this.m22 = 1.0F;
            } else {
                this.m00 = 1.0F;
                this.m01 = 0.0F;
                this.m02 = 0.0F;
                this.m10 = 0.0F;
                this.m11 = -1.0F;
                this.m12 = 0.0F;
                this.m20 = 0.0F;
                this.m21 = 0.0F;
                this.m22 = -1.0F;
            }
            return;
        }

        float inverseSin = 1.0F / sinAngle;
        float kx = axisX * inverseSin;
        float kz = axisZ * inverseSin;
        float oneMinusCos = 1.0F - cosAngle;
        this.m00 = 1.0F - oneMinusCos * kz * kz;
        this.m01 = -sinAngle * kz;
        this.m02 = oneMinusCos * kx * kz;
        this.m10 = sinAngle * kz;
        this.m11 = cosAngle;
        this.m12 = -sinAngle * kx;
        this.m20 = oneMinusCos * kx * kz;
        this.m21 = sinAngle * kx;
        this.m22 = 1.0F - oneMinusCos * kx * kx;
    }

    /**
     * Extracts GeckoLib Euler rotations from the current rotation matrix using the {@code Rz * Ry * Rx} order.
     *
     * @param upper {@code true} to write the upper bone rotations, {@code false} for the lower bone rotations
     */
    private void extractEuler(boolean upper) {
        float sinY = clamp(-this.m20, -1.0F, 1.0F);
        float rotationY = (float) Math.asin(sinY);
        float cosY = (float) Math.cos(rotationY);
        float rotationX;
        float rotationZ;
        if (Math.abs(cosY) > EPSILON) {
            rotationX = (float) Math.atan2(this.m21, this.m22);
            rotationZ = (float) Math.atan2(this.m10, this.m00);
        } else {
            rotationX = 0.0F;
            rotationZ = (float) Math.atan2(-this.m01, this.m11);
        }
        if (upper) {
            this.upperRotationX = rotationX;
            this.upperRotationY = rotationY;
            this.upperRotationZ = rotationZ;
        } else {
            this.lowerRotationX = rotationX;
            this.lowerRotationY = rotationY;
            this.lowerRotationZ = rotationZ;
        }
    }

    /**
     * Clamps a value to a range without using external math helpers.
     *
     * @param value the value to clamp
     * @param min   minimum allowed value
     * @param max   maximum allowed value
     * @return the clamped value
     */
    private static float clamp(float value, float min, float max) {
        return value < min ? min : value > max ? max : value;
    }

    /**
     * Returns the solved knee X coordinate relative to the upper bone pivot.
     *
     * @return the knee X coordinate
     */
    public float getKneeX() {
        return this.kneeX;
    }

    /**
     * Returns the solved knee Y coordinate relative to the upper bone pivot.
     *
     * @return the knee Y coordinate
     */
    public float getKneeY() {
        return this.kneeY;
    }

    /**
     * Returns the solved knee Z coordinate relative to the upper bone pivot.
     *
     * @return the knee Z coordinate
     */
    public float getKneeZ() {
        return this.kneeZ;
    }

    /**
     * Returns the clamped end effector X coordinate relative to the upper bone pivot.
     *
     * @return the end effector X coordinate
     */
    public float getEndX() {
        return this.endX;
    }

    /**
     * Returns the clamped end effector Y coordinate relative to the upper bone pivot.
     *
     * @return the end effector Y coordinate
     */
    public float getEndY() {
        return this.endY;
    }

    /**
     * Returns the clamped end effector Z coordinate relative to the upper bone pivot.
     *
     * @return the end effector Z coordinate
     */
    public float getEndZ() {
        return this.endZ;
    }

    /**
     * Returns the solved local X Euler rotation for the upper bone.
     *
     * @return the upper bone X rotation in radians
     */
    public float getUpperRotationX() {
        return this.upperRotationX;
    }

    /**
     * Returns the solved local Y Euler rotation for the upper bone.
     *
     * @return the upper bone Y rotation in radians
     */
    public float getUpperRotationY() {
        return this.upperRotationY;
    }

    /**
     * Returns the solved local Z Euler rotation for the upper bone.
     *
     * @return the upper bone Z rotation in radians
     */
    public float getUpperRotationZ() {
        return this.upperRotationZ;
    }

    /**
     * Returns the solved local X Euler rotation for the lower bone.
     *
     * @return the lower bone X rotation in radians
     */
    public float getLowerRotationX() {
        return this.lowerRotationX;
    }

    /**
     * Returns the solved local Y Euler rotation for the lower bone.
     *
     * @return the lower bone Y rotation in radians
     */
    public float getLowerRotationY() {
        return this.lowerRotationY;
    }

    /**
     * Returns the solved local Z Euler rotation for the lower bone.
     *
     * @return the lower bone Z rotation in radians
     */
    public float getLowerRotationZ() {
        return this.lowerRotationZ;
    }
}
