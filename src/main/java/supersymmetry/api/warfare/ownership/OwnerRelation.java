package supersymmetry.api.warfare.ownership;

/**
 * Result of comparing two ownership references from the perspective of the querying owner.
 * <p>
 * Only {@link #SELF} and {@link #ALLY} are friendly. {@link #UNKNOWN} covers unowned, stale, or
 * unresolvable owners and is never friendly; each team's policy decides whether neutral or unknown
 * targets may be attacked.
 */
public enum OwnerRelation {

    /** Both references identify the same team, faction, or player. */
    SELF,
    /** Both references resolve to FTB teams that are allied. */
    ALLY,
    /** The resolved owners are explicitly hostile to each other. */
    ENEMY,
    /** Both owners resolved, but they are neither friendly nor hostile. */
    NEUTRAL,
    /** At least one owner is unowned, stale, or otherwise unresolvable. */
    UNKNOWN;

    /**
     * Returns whether this relation is friendly and should be protected from friendly fire.
     *
     * @return {@code true} for {@link #SELF} and {@link #ALLY}
     */
    public boolean isFriendly() {
        return this == SELF || this == ALLY;
    }

    /**
     * Returns whether this relation is explicitly hostile.
     *
     * @return {@code true} only for {@link #ENEMY}
     */
    public boolean isHostile() {
        return this == ENEMY;
    }
}
