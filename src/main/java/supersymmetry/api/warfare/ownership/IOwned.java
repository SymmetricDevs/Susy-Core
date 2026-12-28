package supersymmetry.api.warfare.ownership;

/**
 * Contract implemented by warfare objects and machines that carry an ownership reference.
 * <p>
 * Implementations expose a read-only ownership value. Mutable owners such as machines manage
 * changes through their own placement or persistence code. All game logic must query ownership on
 * the server side only.
 */
public interface IOwned {

    /**
     * Returns the ownership reference for this object or machine.
     *
     * @return the ownership reference, never null; unowned objects return {@link Ownership#NONE}
     */
    Ownership getOwnership();
}
