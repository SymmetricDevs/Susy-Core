package supersymmetry.common.entities.humanoid;

import net.minecraft.util.DamageSource;

/**
 * Compact death-cause identifiers recorded on humanoid entities for animation and future effect selection.
 */
public enum HumanoidDeathCause {

    /** Unknown or unclassified damage source. */
    UNKNOWN(0),

    /** Direct melee or entity contact damage. */
    MELEE(1),

    /** Projectile damage such as arrows. */
    PROJECTILE(2),

    /** Explosion damage. */
    EXPLOSION(3),

    /** Fire or lava damage. */
    FIRE(4),

    /** Fall damage. */
    FALL(5);

    /** Bit mask allowing every classified death cause. */
    public static final int ALL_MASK = 0xFFFF;

    /** Lookup table indexed by cause id. */
    private static final HumanoidDeathCause[] BY_ID = new HumanoidDeathCause[16];

    static {
        for (HumanoidDeathCause cause : values()) {
            if (cause.id >= 0 && cause.id < BY_ID.length) {
                BY_ID[cause.id] = cause;
            }
        }
    }

    /** Small numeric id synced to clients. */
    private final int id;

    /**
     * Creates a death-cause constant.
     *
     * @param id the numeric cause id
     */
    HumanoidDeathCause(int id) {
        this.id = id;
    }

    /**
     * Returns the small numeric id synced to clients.
     *
     * @return the cause id
     */
    public int getId() {
        return this.id;
    }

    /**
     * Returns the single-bit mask representing this death cause.
     *
     * @return the cause mask bit
     */
    public int getMask() {
        return 1 << this.id;
    }

    /**
     * Resolves a cause id received from an entity data parameter.
     *
     * @param id the numeric cause id
     * @return the matching cause, or {@link #UNKNOWN} when invalid
     */
    public static HumanoidDeathCause fromId(int id) {
        if (id < 0 || id >= BY_ID.length || BY_ID[id] == null) {
            return UNKNOWN;
        }
        return BY_ID[id];
    }

    /**
     * Classifies a vanilla damage source into a compact death cause.
     *
     * @param source the lethal damage source, or {@code null}
     * @return the classified death cause
     */
    public static HumanoidDeathCause fromDamageSource(DamageSource source) {
        if (source == null) {
            return UNKNOWN;
        }
        if (source.isExplosion()) {
            return EXPLOSION;
        }
        if (source.isFireDamage()) {
            return FIRE;
        }
        if (source.isProjectile()) {
            return PROJECTILE;
        }
        if ("fall".equals(source.getDamageType())) {
            return FALL;
        }
        if (source.getTrueSource() != null || source.getImmediateSource() != null) {
            return MELEE;
        }
        return UNKNOWN;
    }
}
