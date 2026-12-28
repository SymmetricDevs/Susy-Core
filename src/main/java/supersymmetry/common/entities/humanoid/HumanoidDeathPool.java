package supersymmetry.common.entities.humanoid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.MathHelper;

/**
 * Weighted, ordered pool of humanoid death animation definitions shared by the server and client.
 * The server selects an entry index on death from the damage cause, intensity and incoming angle; the client resolves
 * the same index to the ordered clip name and its optional texture effect preset. Invalid indices fall back to the
 * first entry in the pool.
 */
public final class HumanoidDeathPool {

    /** Shared death pool for the reference humanoid rig. */
    private static final HumanoidDeathPool SHARED = new HumanoidDeathPool(Arrays.asList(
            new Entry("shot_back", 1, HumanoidBoneMask.FULL_BODY, "bloody",
                    HumanoidDeathCause.ALL_MASK, HumanoidDamageIntensity.ALL_MASK, new AngleArc(0.0F, 90.0F)),
            new Entry("shot_front", 1, HumanoidBoneMask.FULL_BODY, "bloody",
                    HumanoidDeathCause.ALL_MASK, HumanoidDamageIntensity.ALL_MASK, new AngleArc(180.0F, 90.0F))));

    /** Ordered entries in this pool. */
    private final List<Entry> entries;

    /** Sum of all entry weights. */
    private final int totalWeight;

    /**
     * Creates a death pool.
     *
     * @param entries the ordered death pool entries
     */
    public HumanoidDeathPool(List<Entry> entries) {
        Objects.requireNonNull(entries, "entries");
        List<Entry> copy = new ArrayList<>(entries.size());
        int weightSum = 0;
        for (Entry entry : entries) {
            Objects.requireNonNull(entry, "entry");
            copy.add(entry);
            weightSum += entry.getWeight();
        }
        this.entries = Collections.unmodifiableList(copy);
        this.totalWeight = weightSum;
    }

    /**
     * Returns the shared humanoid death pool.
     *
     * @return the shared death pool
     */
    public static HumanoidDeathPool shared() {
        return SHARED;
    }

    /**
     * Returns the ordered entries in this pool.
     *
     * @return an unmodifiable list of death entries
     */
    public List<Entry> getEntries() {
        return this.entries;
    }

    /**
     * Returns the number of entries in this pool.
     *
     * @return the entry count
     */
    public int getSize() {
        return this.entries.size();
    }

    /**
     * Resolves a synced animation index to a pool entry, falling back to the first entry when invalid.
     *
     * @param index the synced animation index
     * @return the resolved entry, or {@code null} when the pool is empty
     */
    public Entry resolveEntry(int index) {
        if (this.entries.isEmpty()) {
            return null;
        }
        if (index < 0 || index >= this.entries.size()) {
            return this.entries.get(0);
        }
        return this.entries.get(index);
    }

    /**
     * Selects a death entry index using only the damage cause, leaving intensity and angle unknown.
     *
     * @param random the random source
     * @param cause  the classified death cause
     * @return the selected entry index, or {@code 0} when the pool is empty
     */
    public int selectIndex(Random random, HumanoidDeathCause cause) {
        return this.selectIndex(random, cause, HumanoidDamageIntensity.UNKNOWN, Float.NaN);
    }

    /**
     * Selects a weighted random entry index matching a lethal damage event.
     * Entries are matched by allowed cause, allowed intensity and, when present, their angle arc against the incoming
     * damage angle. Among matching entries the most specific criteria win: a restricted cause takes precedence over a
     * restricted intensity, which takes precedence over a directional arc, and narrower arcs beat wider arcs at the
     * same specificity. Ties are resolved by weighted random selection. When no entry matches, selection falls back to
     * weighted random selection across the whole pool.
     *
     * @param random              the random source
     * @param cause               the classified death cause
     * @param intensity           the classified lethal damage intensity
     * @param damageAngleDegrees  the incoming damage angle in degrees relative to body facing, where {@code 0} is
     *                            directly in front and positive angles are toward the character's right, or
     *                            {@code Float.NaN} when unavailable
     * @return the selected entry index, or {@code 0} when the pool is empty
     */
    public int selectIndex(Random random, HumanoidDeathCause cause, HumanoidDamageIntensity intensity,
            float damageAngleDegrees) {
        if (this.entries.isEmpty() || this.totalWeight <= 0) {
            return 0;
        }
        int bestSpecificity = -1;
        float bestHalfWidth = Float.POSITIVE_INFINITY;
        int bestWeight = 0;
        for (int i = 0; i < this.entries.size(); i++) {
            Entry entry = this.entries.get(i);
            if (!entry.matches(cause, intensity, damageAngleDegrees)) {
                continue;
            }
            int halfWidthComparison = Float.compare(entry.arcHalfWidth, bestHalfWidth);
            if (entry.specificity > bestSpecificity ||
                    (entry.specificity == bestSpecificity && halfWidthComparison < 0)) {
                bestSpecificity = entry.specificity;
                bestHalfWidth = entry.arcHalfWidth;
                bestWeight = entry.weight;
            } else if (entry.specificity == bestSpecificity && halfWidthComparison == 0) {
                bestWeight += entry.weight;
            }
        }
        if (bestSpecificity < 0 || bestWeight <= 0) {
            return this.selectWeighted(random);
        }
        int roll = random.nextInt(bestWeight);
        int cumulative = 0;
        for (int i = 0; i < this.entries.size(); i++) {
            Entry entry = this.entries.get(i);
            if (entry.specificity != bestSpecificity ||
                    Float.compare(entry.arcHalfWidth, bestHalfWidth) != 0 ||
                    !entry.matches(cause, intensity, damageAngleDegrees)) {
                continue;
            }
            cumulative += entry.weight;
            if (roll < cumulative) {
                return i;
            }
        }
        return 0;
    }

    /**
     * Selects a weighted random entry index across all entries in the pool.
     *
     * @param random the random source
     * @return the selected entry index, or {@code 0} when the pool is empty
     */
    private int selectWeighted(Random random) {
        int roll = random.nextInt(this.totalWeight);
        int cumulative = 0;
        for (int i = 0; i < this.entries.size(); i++) {
            cumulative += this.entries.get(i).getWeight();
            if (roll < cumulative) {
                return i;
            }
        }
        return 0;
    }

    /**
     * Angular sector of incoming damage relative to the humanoid's body facing.
     * Angles are in degrees: {@code 0} is directly in front, positive angles are toward the character's right, negative
     * angles are toward the character's left, and plus or minus {@code 180} is directly behind. Each arc includes its
     * lower angular offset ({@code -halfWidth}) and excludes its upper offset ({@code +halfWidth}), so adjacent arcs
     * cover the circle without overlapping on their shared boundary.
     */
    public static final class AngleArc {

        /** Center angle of the arc relative to body facing, wrapped to {@code [-180, 180)} degrees. */
        private final float centerDegrees;

        /** Half-width of the arc in degrees, greater than zero and at most {@code 180}. */
        private final float halfWidthDegrees;

        /**
         * Creates an angular arc.
         *
         * @param centerDegrees    the arc center relative to body facing, in degrees
         * @param halfWidthDegrees the arc half-width in degrees, greater than zero and at most {@code 180}
         */
        public AngleArc(float centerDegrees, float halfWidthDegrees) {
            if (!Float.isFinite(centerDegrees) || !Float.isFinite(halfWidthDegrees)) {
                throw new IllegalArgumentException("arc angles must be finite");
            }
            if (halfWidthDegrees <= 0.0F || halfWidthDegrees > 180.0F) {
                throw new IllegalArgumentException("arc half-width must be in (0, 180]");
            }
            this.centerDegrees = MathHelper.wrapDegrees(centerDegrees);
            this.halfWidthDegrees = halfWidthDegrees;
        }

        /**
         * Returns whether an angle falls within this arc.
         *
         * @param angleDegrees the angle relative to body facing in degrees, or non-finite when unavailable
         * @return {@code true} when the angle is finite and inside this half-open arc
         */
        public boolean contains(float angleDegrees) {
            if (!Float.isFinite(angleDegrees)) {
                return false;
            }
            float delta = MathHelper.wrapDegrees(angleDegrees - this.centerDegrees);
            return delta >= -this.halfWidthDegrees && delta < this.halfWidthDegrees;
        }

        /**
         * Returns the wrapped center angle of this arc.
         *
         * @return the center angle in degrees
         */
        public float getCenterDegrees() {
            return this.centerDegrees;
        }

        /**
         * Returns the half-width of this arc.
         *
         * @return the half-width in degrees
         */
        public float getHalfWidthDegrees() {
            return this.halfWidthDegrees;
        }
    }

    /**
     * Immutable death pool entry describing one authored death clip and its selection criteria.
     */
    public static final class Entry {

        /** Specificity contribution of a cause-restricted entry. */
        private static final int SPECIFICITY_CAUSE = 4;

        /** Specificity contribution of an intensity-restricted entry. */
        private static final int SPECIFICITY_INTENSITY = 2;

        /** Specificity contribution of an angle-restricted entry. */
        private static final int SPECIFICITY_ANGLE = 1;

        /** GeckoLib animation name for this death clip. */
        private final String clipName;

        /** Selection weight of this entry. */
        private final int weight;

        /** Bones owned by this death clip. */
        private final HumanoidBoneMask ownershipMask;

        /** Optional client-side texture effect preset id, or {@code null} when the entry has no texture effect. */
        private final String effectPresetId;

        /** Bit mask of allowed death causes. */
        private final int allowedCauses;

        /** Bit mask of allowed damage intensity tiers. */
        private final int allowedIntensities;

        /** Angular arc of incoming damage, or {@code null} when direction is unrestricted. */
        private final AngleArc angleArc;

        /** Precomputed criteria specificity used to prioritize the narrowest matching entries. */
        private final int specificity;

        /** Cached arc half-width, or positive infinity when the entry has no angular restriction. */
        private final float arcHalfWidth;

        /**
         * Creates a death pool entry without a texture effect or selection restrictions.
         *
         * @param clipName      the GeckoLib animation name
         * @param weight        the positive selection weight
         * @param ownershipMask the bones owned by the clip
         */
        public Entry(String clipName, int weight, HumanoidBoneMask ownershipMask) {
            this(clipName, weight, ownershipMask, null, HumanoidDeathCause.ALL_MASK,
                    HumanoidDamageIntensity.ALL_MASK, null);
        }

        /**
         * Creates a death pool entry with an optional texture effect preset and no selection restrictions.
         *
         * @param clipName       the GeckoLib animation name
         * @param weight         the positive selection weight
         * @param ownershipMask  the bones owned by the clip
         * @param effectPresetId optional client-side texture effect preset id, or {@code null}
         */
        public Entry(String clipName, int weight, HumanoidBoneMask ownershipMask, String effectPresetId) {
            this(clipName, weight, ownershipMask, effectPresetId, HumanoidDeathCause.ALL_MASK,
                    HumanoidDamageIntensity.ALL_MASK, null);
        }

        /**
         * Creates a death pool entry with optional texture effect and damage-based selection criteria.
         *
         * @param clipName          the GeckoLib animation name
         * @param weight            the positive selection weight
         * @param ownershipMask     the bones owned by the clip
         * @param effectPresetId    optional client-side texture effect preset id, or {@code null}
         * @param allowedCauses     bit mask of allowed {@link HumanoidDeathCause} ids, normally from
         *                          {@link HumanoidDeathCause#getMask()} or {@link HumanoidDeathCause#ALL_MASK}
         * @param allowedIntensities bit mask of allowed {@link HumanoidDamageIntensity} tiers, normally from
         *                          {@link HumanoidDamageIntensity#getMask()} or
         *                          {@link HumanoidDamageIntensity#ALL_MASK}
         * @param angleArc          optional incoming-damage angle arc, or {@code null} for any direction
         */
        public Entry(String clipName, int weight, HumanoidBoneMask ownershipMask, String effectPresetId,
                int allowedCauses, int allowedIntensities, AngleArc angleArc) {
            if (clipName == null || clipName.isEmpty()) {
                throw new IllegalArgumentException("clipName must not be empty");
            }
            if (weight <= 0) {
                throw new IllegalArgumentException("weight must be positive");
            }
            int causes = allowedCauses & HumanoidDeathCause.ALL_MASK;
            if (causes == 0) {
                throw new IllegalArgumentException("allowedCauses must not be empty");
            }
            int intensities = allowedIntensities & HumanoidDamageIntensity.ALL_MASK;
            if (intensities == 0) {
                throw new IllegalArgumentException("allowedIntensities must not be empty");
            }
            this.clipName = clipName;
            this.weight = weight;
            this.ownershipMask = Objects.requireNonNull(ownershipMask, "ownershipMask");
            this.effectPresetId = effectPresetId == null || effectPresetId.isEmpty() ? null : effectPresetId;
            this.allowedCauses = causes;
            this.allowedIntensities = intensities;
            this.angleArc = angleArc;
            this.specificity = computeSpecificity(causes, intensities, angleArc);
            this.arcHalfWidth = angleArc == null ? Float.POSITIVE_INFINITY : angleArc.getHalfWidthDegrees();
        }

        /**
         * Computes the specificity score for an entry's criteria.
         *
         * @param allowedCauses      the allowed cause mask
         * @param allowedIntensities the allowed intensity mask
         * @param angleArc           the optional angle arc
         * @return the criteria specificity score
         */
        private static int computeSpecificity(int allowedCauses, int allowedIntensities, AngleArc angleArc) {
            int score = 0;
            if (allowedCauses != HumanoidDeathCause.ALL_MASK) {
                score += SPECIFICITY_CAUSE;
            }
            if (allowedIntensities != HumanoidDamageIntensity.ALL_MASK) {
                score += SPECIFICITY_INTENSITY;
            }
            if (angleArc != null) {
                score += SPECIFICITY_ANGLE;
            }
            return score;
        }

        /**
         * Returns whether this entry's criteria match a lethal damage event.
         *
         * @param cause              the classified death cause
         * @param intensity          the classified lethal damage intensity
         * @param damageAngleDegrees the incoming damage angle in degrees, or {@code Float.NaN} when unavailable
         * @return {@code true} when cause, intensity and angle all match
         */
        private boolean matches(HumanoidDeathCause cause, HumanoidDamageIntensity intensity,
                float damageAngleDegrees) {
            HumanoidDeathCause resolvedCause = cause == null ? HumanoidDeathCause.UNKNOWN : cause;
            HumanoidDamageIntensity resolvedIntensity = intensity == null ? HumanoidDamageIntensity.UNKNOWN :
                    intensity;
            if ((this.allowedCauses & resolvedCause.getMask()) == 0) {
                return false;
            }
            if ((this.allowedIntensities & resolvedIntensity.getMask()) == 0) {
                return false;
            }
            return this.angleArc == null || this.angleArc.contains(damageAngleDegrees);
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
         * Returns the selection weight.
         *
         * @return the positive weight
         */
        public int getWeight() {
            return this.weight;
        }

        /**
         * Returns the bones owned by this death clip.
         *
         * @return the ownership mask
         */
        public HumanoidBoneMask getOwnershipMask() {
            return this.ownershipMask;
        }

        /**
         * Returns the optional client-side texture effect preset id.
         *
         * @return the effect preset id, or {@code null} when this entry has no texture effect
         */
        public String getEffectPresetId() {
            return this.effectPresetId;
        }
    }
}
