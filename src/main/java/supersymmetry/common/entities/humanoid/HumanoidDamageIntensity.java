package supersymmetry.common.entities.humanoid;

/**
 * Coarse lethal-damage intensity tiers used as an optional humanoid death-selection criterion.
 * The tiers are a placeholder until intensity-specific death clips are authored: {@link #classify(float, float)} is
 * the single tuning point for damage thresholds and currently returns {@link #UNKNOWN}. Death pool entries that do
 * not restrict intensity allow {@link #ALL_MASK}.
 */
public enum HumanoidDamageIntensity {

    /** Light lethal damage. */
    LIGHT,

    /** Moderate lethal damage. */
    MODERATE,

    /** Heavy lethal damage. */
    HEAVY,

    /** Unknown or not-yet-classified damage intensity. */
    UNKNOWN;

    /** Bit mask allowing every intensity tier. */
    public static final int ALL_MASK = 0xF;

    /**
     * Returns the single-bit mask representing this intensity tier.
     *
     * @return the intensity mask bit
     */
    public int getMask() {
        return 1 << this.ordinal();
    }

    /**
     * Classifies lethal damage into an intensity tier.
     * Placeholder: intensity thresholds are intentionally not tuned yet and this always returns {@link #UNKNOWN}.
     * Define the light/moderate/heavy thresholds here when intensity-specific death clips are authored.
     *
     * @param damageAmount the lethal damage amount captured before armor reduction
     * @param maxHealth    the victim's maximum health
     * @return the classified intensity tier
     */
    public static HumanoidDamageIntensity classify(float damageAmount, float maxHealth) {
        return UNKNOWN;
    }
}
