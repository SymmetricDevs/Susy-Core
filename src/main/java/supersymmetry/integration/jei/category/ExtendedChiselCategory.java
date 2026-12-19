package supersymmetry.integration.jei.category;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

import org.jetbrains.annotations.NotNull;

import gregtech.api.gui.GuiTextures;
import gregtech.integration.jei.basic.BasicRecipeCategory;
import mezz.jei.api.IGuiHelper;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeWrapper;
import supersymmetry.Supersymmetry;
import supersymmetry.common.metatileentities.SuSyMetaTileEntities;

/**
 * Custom JEI/HEI tab for the Extended Chisel Maker. When browsed directly, every recipe shows the
 * first variant of its group being converted into the remaining variants (which cycle in the output
 * slot). When reached through an item lookup, the displayed slots adapt to the focus so "How to make"
 * shows the possible inputs and "Uses" shows the possible outputs of that item's group.
 */
public class ExtendedChiselCategory
                                    extends
                                    BasicRecipeCategory<ExtendedChiselRecipeWrapper, ExtendedChiselRecipeWrapper> {

    public static final String UID = Supersymmetry.MODID + ":extended_chisel_maker";

    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;

    public ExtendedChiselCategory(IGuiHelper guiHelper) {
        super("extended_chisel_maker", "susy.jei.category.extended_chisel_maker.name",
                guiHelper.createBlankDrawable(176, 60), guiHelper);
        this.icon = guiHelper.createDrawableIngredient(SuSyMetaTileEntities.EXTENDED_CHISEL_MAKER.getStackForm());
        this.slot = guiHelper.drawableBuilder(GuiTextures.SLOT.imageLocation, 0, 0, 18, 18).setTextureSize(18, 18)
                .build();
        this.arrow = guiHelper.drawableBuilder(GuiTextures.PROGRESS_BAR_ARROW.imageLocation, 0, 20, 20, 20)
                .setTextureSize(20, 40).build();
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void drawExtras(Minecraft minecraft) {
        slot.draw(minecraft, 23, 21);
        slot.draw(minecraft, 121, 21);
        arrow.draw(minecraft, 75, 22);
    }

    @Override
    public void setRecipe(IRecipeLayout recipeLayout, ExtendedChiselRecipeWrapper recipe,
                          @NotNull IIngredients ingredients) {
        List<ItemStack> variants = recipe.getVariants();
        IFocus<?> focus = recipeLayout.getFocus();
        IFocus.Mode mode = focus == null ? null : focus.getMode();
        ItemStack focusedStack = focus != null && focus.getValue() instanceof ItemStack ?
                (ItemStack) focus.getValue() : null;
        int focusedIndex = recipe.indexOf(focusedStack);

        List<ItemStack> inputs;
        List<ItemStack> outputs;
        if (focusedIndex >= 0 && mode == IFocus.Mode.OUTPUT) {
            // "How to make X": any member of the group (including X itself) can be the input.
            inputs = new ArrayList<>(variants);
            outputs = Collections.singletonList(focusedStack.copy());
        } else if (focusedIndex >= 0 && mode == IFocus.Mode.INPUT) {
            // "Uses of X": X is the input and every group member is a possible output.
            inputs = Collections.singletonList(focusedStack.copy());
            outputs = new ArrayList<>(variants);
        } else {
            // Browsing the custom tab: keep the first variant fixed and cycle the other outputs.
            inputs = Collections.singletonList(variants.get(0).copy());
            outputs = new ArrayList<>(variants.subList(1, variants.size()));
        }

        IGuiItemStackGroup itemStacks = recipeLayout.getItemStacks();
        itemStacks.init(0, true, 23, 21);
        itemStacks.init(1, false, 121, 21);
        itemStacks.set(0, inputs);
        itemStacks.set(1, outputs);
    }

    @Override
    public IRecipeWrapper getRecipeWrapper(ExtendedChiselRecipeWrapper recipe) {
        return recipe;
    }

    @Override
    public @NotNull String getModName() {
        return Supersymmetry.MODID;
    }
}
