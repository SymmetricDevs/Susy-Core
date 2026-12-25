package supersymmetry.common.entities.humanoid;

import java.util.Objects;

/**
 * Immutable bit mask describing which humanoid rig bones are owned by an authored clip.
 * Bones not owned by the active authored clip remain available to lower-priority pose layers such as the fallback or
 * procedural locomotion layers.
 */
public final class HumanoidBoneMask {

    /** Empty mask that owns no bones. */
    public static final HumanoidBoneMask NONE = new HumanoidBoneMask(0);

    /** Mask owning every bone of the humanoid rig. */
    public static final HumanoidBoneMask FULL_BODY = of(HumanoidBone.values());

    /** Mask owning the torso, head and arms while leaving the legs available to locomotion. */
    public static final HumanoidBoneMask UPPER_BODY = of(HumanoidBone.TORSO_UPPER, HumanoidBone.HEAD,
            HumanoidBone.ARM_LEFT_UPPER, HumanoidBone.ARM_LEFT_LOWER, HumanoidBone.ARM_RIGHT_UPPER,
            HumanoidBone.ARM_RIGHT_LOWER);

    /** Bit mask with one bit per {@link HumanoidBone} ordinal. */
    private final int bits;

    /**
     * Creates a bone mask.
     *
     * @param bits the bone bit mask
     */
    private HumanoidBoneMask(int bits) {
        this.bits = bits;
    }

    /**
     * Creates a bone mask owning the given bones.
     *
     * @param bones the bones to own
     * @return the created mask, or {@link #NONE} when no bones were supplied
     */
    public static HumanoidBoneMask of(HumanoidBone... bones) {
        if (bones == null || bones.length == 0) {
            return NONE;
        }
        int bits = 0;
        for (HumanoidBone bone : bones) {
            Objects.requireNonNull(bone, "bone");
            bits |= 1 << bone.ordinal();
        }
        return bits == 0 ? NONE : new HumanoidBoneMask(bits);
    }

    /**
     * Returns whether this mask owns the given bone.
     *
     * @param bone the bone to check, or {@code null}
     * @return {@code true} when the bone is owned by this mask
     */
    public boolean owns(HumanoidBone bone) {
        return bone != null && (this.bits & (1 << bone.ordinal())) != 0;
    }

    /**
     * Returns whether this mask owns the bone with the given name.
     *
     * @param boneName the geometry or animation bone name
     * @return {@code true} when the bone is a humanoid rig bone owned by this mask
     */
    public boolean owns(String boneName) {
        return this.owns(HumanoidBone.byName(boneName));
    }

    /**
     * Returns whether this mask owns no bones.
     *
     * @return {@code true} when the mask is empty
     */
    public boolean isEmpty() {
        return this.bits == 0;
    }

    /**
     * Returns the raw bit representation of this mask.
     *
     * @return the bit mask
     */
    public int getBits() {
        return this.bits;
    }

    /**
     * Creates a mask owning all bones owned by either this mask or the given mask.
     *
     * @param other the other mask
     * @return the combined mask
     */
    public HumanoidBoneMask union(HumanoidBoneMask other) {
        Objects.requireNonNull(other, "other");
        int combined = this.bits | other.bits;
        return combined == this.bits ? this : combined == 0 ? NONE : new HumanoidBoneMask(combined);
    }

    /**
     * Returns whether this mask shares at least one owned bone with another mask.
     *
     * @param other the other mask
     * @return {@code true} when the masks overlap
     */
    public boolean intersects(HumanoidBoneMask other) {
        Objects.requireNonNull(other, "other");
        return (this.bits & other.bits) != 0;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof HumanoidBoneMask)) {
            return false;
        }
        return this.bits == ((HumanoidBoneMask) other).bits;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(this.bits);
    }

    @Override
    public String toString() {
        return "HumanoidBoneMask{bits=" + Integer.toBinaryString(this.bits) + '}';
    }
}
