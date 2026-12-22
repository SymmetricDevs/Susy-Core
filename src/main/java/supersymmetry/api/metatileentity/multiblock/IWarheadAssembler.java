package supersymmetry.api.metatileentity.multiblock;

import gregtech.api.items.metaitem.MetaItem.MetaValueItem;
import gregtech.api.recipes.ingredients.GTRecipeInput;

import java.util.List;

public interface IWarheadAssembler {

    List<GTRecipeInput> getRecipeInputs();

    MetaValueItem getOutput();

    int getDuration();

}
