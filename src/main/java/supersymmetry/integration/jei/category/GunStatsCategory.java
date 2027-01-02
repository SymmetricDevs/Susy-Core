package supersymmetry.integration.jei.category;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import gregtech.api.gui.GuiTextures;
import gregtech.integration.jei.basic.BasicRecipeCategory;
import mezz.jei.api.IGuiHelper;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.recipe.IRecipeWrapper;
import supersymmetry.Supersymmetry;
import supersymmetry.api.guns.attachment.AttachmentSlot;
import supersymmetry.common.item.SuSyMetaItems;

public class GunStatsCategory extends BasicRecipeCategory<GunStatsWrapper, GunStatsWrapper> {

    public static final String UID = Supersymmetry.MODID + ":gun_stats";

    static final int WIDTH = 176;
    static final int HEIGHT = 140;

    private static final int SLOT_INDEX_GUN = 0;
    private static final int SLOT_INDEX_AMMO = 1;
    private static final int SLOT_INDEX_FEED = 2;
    private static final int SLOT_INDEX_ATTACH_START = 3;

    private final IDrawable icon;
    private final IDrawable slot;

    public GunStatsCategory(IGuiHelper guiHelper) {
        super("gun_stats", "susy.jei.gun_stats.name", guiHelper.createBlankDrawable(WIDTH, HEIGHT), guiHelper);
        this.icon = guiHelper.createDrawableIngredient(SuSyMetaItems.BASIC_ASSAULT_RIFLE.getStackForm());
        this.slot = guiHelper.drawableBuilder(GuiTextures.SLOT.imageLocation, 0, 0, 18, 18).setTextureSize(18, 18)
                .build();
    }

    @Override
    public @NotNull String getUid() {
        return UID;
    }

    @Override
    public @NotNull String getModName() {
        return Supersymmetry.MODID;
    }

    @Nullable @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(@NotNull IRecipeLayout recipeLayout, @NotNull GunStatsWrapper recipeWrapper,
                          @NotNull IIngredients ingredients) {
        IGuiItemStackGroup itemStackGroup = recipeLayout.getItemStacks();
        itemStackGroup.init(SLOT_INDEX_GUN, true, GunStatsWrapper.SLOT_GUN_X, GunStatsWrapper.SLOT_GUN_Y);
        itemStackGroup.set(SLOT_INDEX_GUN, recipeWrapper.getGunStack());

        List<ItemStack> ammoStacks = recipeWrapper.getAmmoStacks();
        if (!ammoStacks.isEmpty()) {
            itemStackGroup.init(SLOT_INDEX_AMMO, true, GunStatsWrapper.SLOT_AMMO_X, GunStatsWrapper.SLOT_ROW_Y);
            itemStackGroup.set(SLOT_INDEX_AMMO, ammoStacks);
        }

        List<ItemStack> feedStacks = recipeWrapper.getFeedStacks();
        if (!feedStacks.isEmpty()) {
            itemStackGroup.init(SLOT_INDEX_FEED, true, GunStatsWrapper.SLOT_FEED_X, GunStatsWrapper.SLOT_ROW_Y);
            itemStackGroup.set(SLOT_INDEX_FEED, feedStacks);
        }

        AttachmentSlot[] slots = AttachmentSlot.values();
        for (int i = 0; i < slots.length; i++) {
            List<ItemStack> attStacks = recipeWrapper.getAttachmentStacks(slots[i]);
            if (!attStacks.isEmpty()) {
                int slotIdx = SLOT_INDEX_ATTACH_START + i;
                int slotX = GunStatsWrapper.SLOT_ATTACH_START_X + i * GunStatsWrapper.SLOT_STEP_X;
                itemStackGroup.init(slotIdx, true, slotX, GunStatsWrapper.SLOT_ROW_Y);
                itemStackGroup.set(slotIdx, attStacks);
            }
        }

        itemStackGroup.addTooltipCallback((slotIndex, input, ingredient, tooltip) -> {
            if (slotIndex == SLOT_INDEX_AMMO) {
                tooltip.add(TextFormatting.GRAY + I18n.format("susy.jei.gun_stats.slot_ammo"));
            } else if (slotIndex == SLOT_INDEX_FEED) {
                tooltip.add(TextFormatting.GRAY + I18n.format(recipeWrapper.getFeedSlotTooltipKey()));
            } else if (slotIndex >= SLOT_INDEX_ATTACH_START && slotIndex < SLOT_INDEX_ATTACH_START + slots.length) {
                AttachmentSlot attSlot = slots[slotIndex - SLOT_INDEX_ATTACH_START];
                tooltip.add(TextFormatting.YELLOW +
                        I18n.format("susy.gui.gun_attachments.slot." + attSlot.getSerializedName()));
                String mounts = recipeWrapper.formatMountTypes(attSlot);
                if (!mounts.isEmpty()) {
                    tooltip.add(TextFormatting.GRAY + I18n.format("susy.jei.gun_stats.mount_types", mounts));
                }
            }
        });
    }

    @Override
    public void drawExtras(@NotNull Minecraft minecraft) {
        this.slot.draw(minecraft, GunStatsWrapper.SLOT_GUN_X, GunStatsWrapper.SLOT_GUN_Y);
        this.slot.draw(minecraft, GunStatsWrapper.SLOT_AMMO_X, GunStatsWrapper.SLOT_ROW_Y);
        this.slot.draw(minecraft, GunStatsWrapper.SLOT_FEED_X, GunStatsWrapper.SLOT_ROW_Y);
        for (int i = 0; i < AttachmentSlot.values().length; i++) {
            this.slot.draw(minecraft, GunStatsWrapper.SLOT_ATTACH_START_X + i * GunStatsWrapper.SLOT_STEP_X,
                    GunStatsWrapper.SLOT_ROW_Y);
        }
        Gui.drawRect(4, 25, WIDTH - 4, 26, 0xFF8B8B8B);
        Gui.drawRect(4, 26, WIDTH - 4, 27, 0xFFFFFFFF);
        Gui.drawRect(4, 101, WIDTH - 4, 102, 0xFF8B8B8B);
        Gui.drawRect(4, 102, WIDTH - 4, 103, 0xFFFFFFFF);
        Gui.drawRect(56, GunStatsWrapper.SLOT_ROW_Y + 1, 57, GunStatsWrapper.SLOT_ROW_Y + 17, 0xFF8B8B8B);
        Gui.drawRect(57, GunStatsWrapper.SLOT_ROW_Y + 1, 58, GunStatsWrapper.SLOT_ROW_Y + 17, 0xFFFFFFFF);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Override
    public IRecipeWrapper getRecipeWrapper(GunStatsWrapper recipe) {
        return recipe;
    }
}
