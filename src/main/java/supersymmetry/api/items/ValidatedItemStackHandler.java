package supersymmetry.api.items;

import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.item.ItemStack;

import org.jetbrains.annotations.NotNull;

import gregtech.api.items.itemhandlers.GTItemStackHandler;
import gregtech.api.metatileentity.MetaTileEntity;

/**
 * Item handler for a machine's internal GUI slots. It accepts only the items allowed by its
 * predicate and limits every slot to {@code slotLimit} items. The handler stays internal to the
 * machine's GUI; it is not an automation import or export inventory.
 */
public class ValidatedItemStackHandler extends GTItemStackHandler {

    private final int slotLimit;
    private final Predicate<ItemStack> validator;

    public ValidatedItemStackHandler(MetaTileEntity metaTileEntity, int slots, int slotLimit,
                                     Predicate<ItemStack> validator) {
        super(metaTileEntity, slots);
        this.slotLimit = slotLimit;
        this.validator = Objects.requireNonNull(validator, "Item stack validator must not be null");
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return !stack.isEmpty() && validator.test(stack);
    }

    @Override
    public int getSlotLimit(int slot) {
        return slotLimit;
    }

    @Override
    public int getStackLimit(int slot, @NotNull ItemStack stack) {
        return Math.min(slotLimit, super.getStackLimit(slot, stack));
    }

    @Override
    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        if (!stack.isEmpty() && !validator.test(stack)) {
            return;
        }
        super.setStackInSlot(slot, stack);
    }
}
