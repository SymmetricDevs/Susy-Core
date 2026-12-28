package supersymmetry.api.warfare.ownership;

/**
 * Contract for machines whose ownership can be assigned when the machine is placed.
 * <p>
 * Extends the read-only {@link IOwned} contract so existing ownership consumers can work with both
 * immutable owned objects and owned machines. Placement and persistence remain the responsibility
 * of the implementing machine; generic placement capture only needs this interface.
 */
public interface IOwnedMachine extends IOwned {

    /**
     * Sets the machine's ownership reference. Implementations must persist the value and should
     * mark their tile entity dirty when it changes.
     *
     * @param ownership
     *                  ownership to assign, never null; use {@link Ownership#NONE} to clear
     */
    void setOwnership(Ownership ownership);
}
