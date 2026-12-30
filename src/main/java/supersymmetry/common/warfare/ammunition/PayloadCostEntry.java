package supersymmetry.common.warfare.ammunition;

import java.util.Objects;

import net.minecraft.item.ItemStack;

/**
 * One item requirement in a derived payload cost list.
 * <p>
 * The stored item stack is a single-item template; the required quantity is kept separately so
 * counts are not limited by the item's stack size. Derived costs are never stored in NBT and are
 * recomputed from the current design when needed.
 */
public final class PayloadCostEntry {

    private final ItemStack itemStack;
    private final int count;

    /**
     * Creates a cost entry for one item type and quantity.
     *
     * @param itemStack item stack template; only the item, metadata, and NBT are retained
     * @param count     required item quantity, at least 1
     * @throws NullPointerException     if {@code itemStack} is {@code null}
     * @throws IllegalArgumentException if {@code itemStack} is empty or {@code count} is not
     *                                  positive
     */
    public PayloadCostEntry(ItemStack itemStack, int count) {
        Objects.requireNonNull(itemStack, "Cost item stack must not be null");
        if (itemStack.isEmpty()) {
            throw new IllegalArgumentException("Cost item stack must not be empty");
        }
        if (count < 1) {
            throw new IllegalArgumentException("Cost item count must be at least 1, got " + count);
        }
        this.itemStack = itemStack.copy();
        this.itemStack.setCount(1);
        this.count = count;
    }

    /**
     * @return a single-item copy of the required item stack
     */
    public ItemStack getItemStack() {
        return itemStack.copy();
    }

    /**
     * @return the required item quantity
     */
    public int getCount() {
        return count;
    }

    @Override
    public String toString() {
        return itemStack.getTranslationKey() + " x" + count;
    }
}
