package supersymmetry.api.recipes.logic;

import static gregtech.api.GTValues.MV;
import static gregtech.api.GTValues.VA;

import net.minecraftforge.items.IItemHandlerModifiable;

import org.jetbrains.annotations.Nullable;

import gregtech.api.capability.IMultipleTankHandler;
import gregtech.api.capability.impl.MultiblockRecipeLogic;
import gregtech.api.metatileentity.multiblock.RecipeMapMultiblockController;
import gregtech.api.recipes.Recipe;
import gregtech.api.util.EnumValidationResult;
import gregtech.api.util.ValidationResult;
import supersymmetry.api.metatileentity.multiblock.IWarheadAssembler;

public class WarheadWorkshopRecipeLogic extends MultiblockRecipeLogic {

    private final int assemblyEUt;
    private int lastSlot = 0;
    private IWarheadAssembler assembler;

    public <T extends RecipeMapMultiblockController & IWarheadAssembler> WarheadWorkshopRecipeLogic(T tileEntity) {
        this(tileEntity, VA[MV]);
    }

    public <T extends RecipeMapMultiblockController & IWarheadAssembler> WarheadWorkshopRecipeLogic(T tileEntity,
                                                                                                    int EUt) {
        this.assembler = tileEntity;
        this.assemblyEUt = EUt;
        super(tileEntity);
    }

    public @Nullable Recipe getRecipe() {
        int selectedSlot = assembler.getSelectedSlotIndex();
        ValidationResult<Recipe> result = getRecipeMap().recipeBuilder()
                .inputIngredients(assembler.getRecipeInputs())
                .EUt(assemblyEUt).duration(assembler.getDuration())
                .outputs(assembler.getOutput()).build();
        if (result.getType() != EnumValidationResult.VALID) {
            return null;
        }
        lastSlot = selectedSlot;
        return result.getResult();
    }

    @Override
    protected boolean checkPreviousRecipe() {
        return assembler.shouldLookForRecipe() &&
                lastSlot == assembler.getSelectedSlotIndex() &&
                super.checkPreviousRecipe();
    }

    @Override
    protected @Nullable Recipe findRecipe(long maxVoltage, IItemHandlerModifiable inputs,
                                          IMultipleTankHandler fluidInputs) {
        return assembler.shouldLookForRecipe() ? getRecipe() : null;
    }
}
