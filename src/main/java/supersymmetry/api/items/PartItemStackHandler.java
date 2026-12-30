package supersymmetry.api.items;

import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.item.ItemStack;

import gregtech.api.metatileentity.MetaTileEntity;

/**
 * Validated item stack handler that runs a callback whenever its contents change.
 */
public class PartItemStackHandler extends ValidatedItemStackHandler {

    private final Runnable onContentsChanged;

    public PartItemStackHandler(MetaTileEntity metaTileEntity, int slots, int slotLimit,
                                Predicate<ItemStack> validator, Runnable onContentsChanged) {
        super(metaTileEntity, slots, slotLimit, validator);
        this.onContentsChanged = Objects.requireNonNull(onContentsChanged,
                "Change callback must not be null");
    }

    @Override
    protected void onContentsChanged(int slot) {
        super.onContentsChanged(slot);
        onContentsChanged.run();
    }
}
