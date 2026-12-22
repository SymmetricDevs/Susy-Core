package supersymmetry.api.metatileentity.multiblock;

import gregtech.api.items.metaitem.MetaItem.MetaValueItem;
import gregtech.api.recipes.ingredients.GTRecipeInput;
import net.minecraft.item.ItemStack;

import java.util.List;

public interface IWarheadAssembler {

    List<GTRecipeInput> getRecipeInputs();

    ItemStack getOutput();

    int getDuration();

    int getSelectedSlotIndex();

    boolean shouldLookForRecipe();

}
