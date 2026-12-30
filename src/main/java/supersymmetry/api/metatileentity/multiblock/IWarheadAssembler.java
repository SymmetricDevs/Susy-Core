package supersymmetry.api.metatileentity.multiblock;

import java.util.List;

import net.minecraft.item.ItemStack;

import gregtech.api.recipes.ingredients.GTRecipeInput;

public interface IWarheadAssembler {

    List<GTRecipeInput> getRecipeInputs();

    ItemStack getOutput();

    int getDuration();

    int getSelectedSlotIndex();

    boolean shouldLookForRecipe();
}
