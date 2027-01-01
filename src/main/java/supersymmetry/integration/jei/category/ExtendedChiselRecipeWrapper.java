package supersymmetry.integration.jei.category;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeWrapper;
import supersymmetry.api.chisel.ExtendedChiselGroup;
import supersymmetry.api.chisel.ExtendedChiselItem;

/**
 * One JEI recipe per {@link ExtendedChiselGroup}: every member of the group is both a possible input
 * and a possible output. That makes the same recipe appear in "How to make" and "Uses" lookups for
 * every block of the group, while the category decides which variants to actually display based on
 * the current JEI focus.
 */
public class ExtendedChiselRecipeWrapper implements IRecipeWrapper {

    private final String groupName;
    private final List<ItemStack> variants;

    public ExtendedChiselRecipeWrapper(ExtendedChiselGroup group) {
        this.groupName = group.getName();
        List<ItemStack> stacks = new ArrayList<>();
        for (ExtendedChiselItem item : group.getItems()) {
            ItemStack stack = item.getStack();
            if (!stack.isEmpty()) {
                stacks.add(stack);
            }
        }
        this.variants = Collections.unmodifiableList(stacks);
    }

    public String getGroupName() {
        return groupName;
    }

    public int getVariantCount() {
        return variants.size();
    }

    /** All group members, in registration order. */
    public List<ItemStack> getVariants() {
        return variants;
    }

    /** Index of the given stack within this group, or {@code -1} if it is not a member. */
    public int indexOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return -1;
        }
        for (int i = 0; i < variants.size(); i++) {
            if (variants.get(i).isItemEqual(stack)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void getIngredients(IIngredients ingredients) {
        ingredients.setInputs(VanillaTypes.ITEM, new ArrayList<>(variants));
        ingredients.setOutputs(VanillaTypes.ITEM, new ArrayList<>(variants));
    }

    @Override
    public void drawInfo(Minecraft minecraft, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {
        String label = I18n.format("susy.jei.category.extended_chisel_maker.group", groupName);
        minecraft.fontRenderer.drawString(label, (recipeWidth - minecraft.fontRenderer.getStringWidth(label)) / 2, 2,
                0x404040);
    }
}
