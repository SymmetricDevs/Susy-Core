package supersymmetry.api.recipes.logic;

import gregtech.api.capability.impl.MultiblockRecipeLogic;
import gregtech.api.metatileentity.multiblock.RecipeMapMultiblockController;
import gregtech.api.recipes.Recipe;
import gregtech.api.recipes.ingredients.GTRecipeInput;
import supersymmetry.api.metatileentity.multiblock.IWarheadAssembler;

import java.util.List;

import static gregtech.api.GTValues.MV;
import static gregtech.api.GTValues.VA;

public class WarheadWorkshopRecipeLogic extends MultiblockRecipeLogic {

    private final int assemblyEUt;
    private IWarheadAssembler assembler;

    public <T extends RecipeMapMultiblockController & IWarheadAssembler> WarheadWorkshopRecipeLogic(T tileEntity) {
        this(tileEntity, VA[MV]);
    }

    public <T extends RecipeMapMultiblockController & IWarheadAssembler> WarheadWorkshopRecipeLogic(T tileEntity, int EUt) {
        this.assembler = tileEntity;
        this.assemblyEUt = EUt;
        super(tileEntity);
    }

    public Recipe getRecipe() {
        return getRecipeMap().recipeBuilder().inputIngredients(assembler.getRecipeInputs())
                .EUt(assemblyEUt).duration(getDuration()).output(assembler.getOutput()).build().getResult();
    }

    public int getDuration() {
        return 10;
    }
}
