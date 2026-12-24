package supersymmetry.common.metatileentities.multi.electric;

import gregtech.api.capability.IMultipleTankHandler;
import gregtech.api.capability.impl.MultiblockRecipeLogic;
import gregtech.api.recipes.Recipe;
import gregtech.api.recipes.RecipeBuilder;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;

import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.RecipeMapMultiblockController;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.unification.material.Materials;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockBoilerCasing;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.BlockTurbineCasing;
import gregtech.common.blocks.MetaBlocks;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;
import supersymmetry.api.recipes.SuSyRecipeMaps;
import supersymmetry.api.recipes.logic.SuSyParallelLogic;
import supersymmetry.client.renderer.textures.SusyTextures;

import java.util.List;

public class MetaTileEntityLargeBubbleColumnReactor extends RecipeMapMultiblockController {

    public MetaTileEntityLargeBubbleColumnReactor(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId, SuSyRecipeMaps.LARGE_BCR);
        this.recipeMapWorkable = new LargeBCRLogic(this);
    }

    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle(" F F ", " SSS ", " SSS ", "  S  ", "     ", "     ", "     ", "     ", "     ", "     ",
                        "     ")
                .aisle("F   F", "SCCCS", "SCCCS", " CCC ", " CCC ", " CCC ", " CCC ", " CCC ", " CCC ", " CCC ",
                        "     ")
                .aisle("  F  ", "SCCCS", "SCCCS", "SC#CS", " C#C ", " C#C ", " C#C ", " C#C ", " C#C ", " CCC ",
                        "  P  ")
                .aisle("F   F", "SCCCS", "SCCCS", " CCC ", " CCC ", " CCC ", " CCC ", " CCC ", " CCC ", " CCC ",
                        "  P  ")
                .aisle(" F F ", " SSS ", " STS ", "  S  ", "  P  ", "  P  ", "  P  ", "  P  ", "  P  ", "  P  ",
                        "  P  ")
                .where('T', selfPredicate())
                .where('F', frames(Materials.Steel))
                .where('S', states(MetaBlocks.METAL_CASING
                        .getState(BlockMetalCasing.MetalCasingType.STEEL_SOLID))
                        .or(autoAbilities(true, true, true, true, true, true, false)))
                .where('C', states(MetaBlocks.METAL_CASING
                        .getState(BlockMetalCasing.MetalCasingType.STAINLESS_CLEAN)))
                .where('R', frames(Materials.StainlessSteel))
                .where('#', air())
                .where(' ', any())
                .where('P', states(MetaBlocks.BOILER_CASING.getState(BlockBoilerCasing.BoilerCasingType.STEEL_PIPE)))
                .where('G',
                        states(MetaBlocks.TURBINE_CASING
                                .getState(BlockTurbineCasing.TurbineCasingType.STAINLESS_STEEL_GEARBOX)))
                .build();
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return Textures.SOLID_STEEL_CASING;
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity iGregTechTileEntity) {
        return new MetaTileEntityLargeBubbleColumnReactor(metaTileEntityId);
    }

    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        super.addInformation(stack, player, tooltip, advanced);
        tooltip.add(I18n.format("susy.machine.parallel_pure", 16));
    }

    @SideOnly(Side.CLIENT)
    @NonNull
    @Override
    protected ICubeRenderer getFrontOverlay() {
        return SusyTextures.BUBBLE_COLUMN_REACTOR_OVERLAY;
    }

    private class LargeBCRLogic extends MultiblockRecipeLogic {

        public LargeBCRLogic(RecipeMapMultiblockController tileEntity) {
            super(tileEntity);
        }

        @Override
        public int getParallelLimit() {
            return 16;
        }

        @Override
        protected long getMaxParallelVoltage() {
            return 2147432767L;
        }

        @Override
        public Recipe findParallelRecipe(@NotNull Recipe currentRecipe, @NotNull IItemHandlerModifiable inputs,
                                         @NotNull IMultipleTankHandler fluidInputs,
                                         @NotNull IItemHandlerModifiable outputs,
                                         @NotNull IMultipleTankHandler fluidOutputs, long maxVoltage,
                                         int parallelLimit) {
            if (parallelLimit > 1 && this.getRecipeMap() != null) {
                RecipeBuilder<?> parallelBuilder;
                parallelBuilder = SuSyParallelLogic.pureParallelRecipe(currentRecipe, this.getRecipeMap(), inputs,
                        fluidInputs, outputs, fluidOutputs, parallelLimit, maxVoltage, this.getMetaTileEntity());

                if (parallelBuilder == null) {
                    this.invalidateInputs();
                    return null;
                } else if (parallelBuilder.getParallel() == 0) {
                    this.invalidateOutputs();
                    return null;
                } else {
                    this.setParallelRecipesPerformed(parallelBuilder.getParallel());
                    this.applyParallelBonus(parallelBuilder);
                    return parallelBuilder.build().getResult();
                }
            } else {
                return currentRecipe;
            }
        }
    }
}
