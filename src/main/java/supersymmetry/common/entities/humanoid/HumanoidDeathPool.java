package supersymmetry.common.entities.humanoid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Weighted, ordered pool of humanoid death animation definitions shared by the server and client.
 * The server selects an entry index on death; the client resolves the same index to the ordered clip name and its
 * optional texture effect preset. Invalid indices fall back to the first entry in the pool.
 */
public final class HumanoidDeathPool {

    /** Shared death pool for the reference humanoid rig. */
    private static final HumanoidDeathPool SHARED = new HumanoidDeathPool(Arrays.asList(
            new Entry("death_fall_forward", 1, HumanoidBoneMask.FULL_BODY, "charred"),
            new Entry("death_fall_backward", 1, HumanoidBoneMask.FULL_BODY)));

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
     * Selects a weighted random entry index for a death event.
     *
     * @param random the random source
     * @param cause  the classified death cause, recorded for future cause-specific pools
     * @return the selected entry index, or {@code 0} when the pool is empty
     */
    public int selectIndex(Random random, HumanoidDeathCause cause) {
        if (this.entries.isEmpty() || this.totalWeight <= 0) {
            return 0;
        }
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
     * Immutable death pool entry describing one authored death clip.
     */
    public static final class Entry {

        /** GeckoLib animation name for this death clip. */
        private final String clipName;

        /** Selection weight of this entry. */
        private final int weight;

        /** Bones owned by this death clip. */
        private final HumanoidBoneMask ownershipMask;

        /** Optional client-side texture effect preset id, or {@code null} when the entry has no texture effect. */
        private final String effectPresetId;

        /**
         * Creates a death pool entry without a texture effect.
         *
         * @param clipName      the GeckoLib animation name
         * @param weight        the positive selection weight
         * @param ownershipMask the bones owned by the clip
         */
        public Entry(String clipName, int weight, HumanoidBoneMask ownershipMask) {
            this(clipName, weight, ownershipMask, null);
        }

        /**
         * Creates a death pool entry with an optional texture effect preset.
         *
         * @param clipName       the GeckoLib animation name
         * @param weight         the positive selection weight
         * @param ownershipMask  the bones owned by the clip
         * @param effectPresetId optional client-side texture effect preset id, or {@code null}
         */
        public Entry(String clipName, int weight, HumanoidBoneMask ownershipMask, String effectPresetId) {
            if (clipName == null || clipName.isEmpty()) {
                throw new IllegalArgumentException("clipName must not be empty");
            }
            if (weight <= 0) {
                throw new IllegalArgumentException("weight must be positive");
            }
            this.clipName = clipName;
            this.weight = weight;
            this.ownershipMask = Objects.requireNonNull(ownershipMask, "ownershipMask");
            this.effectPresetId = effectPresetId == null || effectPresetId.isEmpty() ? null : effectPresetId;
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
