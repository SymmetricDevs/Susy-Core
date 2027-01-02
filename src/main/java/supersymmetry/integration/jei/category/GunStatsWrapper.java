package supersymmetry.integration.jei.category;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;

import org.jetbrains.annotations.NotNull;

import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeWrapper;
import supersymmetry.api.guns.attachment.AttachmentMountType;
import supersymmetry.api.guns.attachment.AttachmentSlot;
import supersymmetry.common.item.behavior.BulletTooltipBehavior;
import supersymmetry.common.item.behavior.GunFireMode;
import supersymmetry.common.item.behavior.GunMagazineBehavior;
import supersymmetry.common.item.behavior.SuSyGunBehavior;

public class GunStatsWrapper implements IRecipeWrapper {

    static final int SLOT_GUN_X = 4;
    static final int SLOT_GUN_Y = 4;
    static final int SLOT_ROW_Y = 116;
    static final int SLOT_AMMO_X = 4;
    static final int SLOT_FEED_X = 24;
    static final int SLOT_ATTACH_START_X = 72;
    static final int SLOT_STEP_X = 20;

    private static final String KEY_PREFIX = "susy.jei.gun_stats.";
    private static final int LEFT_X = 4;
    private static final int RIGHT_X = 96;
    private static final int LEFT_WIDTH = RIGHT_X - LEFT_X - 4;
    private static final int RIGHT_WIDTH = GunStatsCategory.WIDTH - RIGHT_X - 4;
    private static final int HEADER_X = 26;
    private static final int HEADER_WIDTH = GunStatsCategory.WIDTH - HEADER_X - 4;
    private static final int FULL_WIDTH = GunStatsCategory.WIDTH - 8;
    private static final int TITLE_COLOR = 0x111111;
    private static final int LABEL_COLOR = 0x555555;
    private static final int SUBTEXT_COLOR = 0x404040;
    private static final int DISABLED_SLOT_OVERLAY = 0x66303030;
    private static final int DISABLED_DASH_COLOR = 0x888888;

    private final ItemStack gunStack;
    private final SuSyGunBehavior gun;
    private final int baseReloadTicks;
    private final List<ItemStack> ammoStacks;
    private final List<ItemStack> feedStacks;
    private final Map<AttachmentSlot, List<ItemStack>> attachmentStacks;

    public GunStatsWrapper(ItemStack gunStack, SuSyGunBehavior gun, List<ItemStack> allAttachmentStacks) {
        this.gunStack = gunStack.copy();
        this.gun = gun;
        this.baseReloadTicks = gun.getBaseReloadTicks(this.gunStack);
        this.ammoStacks = Collections.unmodifiableList(BulletTooltipBehavior.getCompatibleAmmoStacks(gun.getCaliber()));
        this.feedStacks = Collections.unmodifiableList(GunMagazineBehavior.getCompatibleFeedStacks(gun));

        EnumMap<AttachmentSlot, List<ItemStack>> map = new EnumMap<>(AttachmentSlot.class);
        for (AttachmentSlot slot : AttachmentSlot.values()) {
            List<ItemStack> compatible = new ArrayList<>();
            if (gun.supportsAttachment(slot)) {
                for (ItemStack att : allAttachmentStacks) {
                    if (gun.supportsAttachment(slot, att)) {
                        compatible.add(att.copy());
                    }
                }
            }
            map.put(slot, Collections.unmodifiableList(compatible));
        }
        this.attachmentStacks = map;
    }

    public ItemStack getGunStack() {
        return this.gunStack;
    }

    public List<ItemStack> getAmmoStacks() {
        return this.ammoStacks;
    }

    public List<ItemStack> getFeedStacks() {
        return this.feedStacks;
    }

    public List<ItemStack> getAttachmentStacks(AttachmentSlot slot) {
        List<ItemStack> list = this.attachmentStacks.get(slot);
        return list == null ? Collections.emptyList() : list;
    }

    String formatMountTypes(AttachmentSlot slot) {
        Set<AttachmentMountType> allowed = this.gun.getAllowedMountTypes(slot);
        List<String> names = new ArrayList<>(allowed.size());
        for (AttachmentMountType type : AttachmentMountType.values()) {
            if (allowed.contains(type)) {
                names.add(I18n.format(KEY_PREFIX + "mount." + type.name().toLowerCase(Locale.ROOT)));
            }
        }
        return String.join(", ", names);
    }

    @Override
    public void getIngredients(@NotNull IIngredients ingredients) {
        List<List<ItemStack>> inputLists = new ArrayList<>();
        inputLists.add(Collections.singletonList(this.gunStack));
        if (!this.ammoStacks.isEmpty()) {
            inputLists.add(this.ammoStacks);
        }
        if (!this.feedStacks.isEmpty()) {
            inputLists.add(this.feedStacks);
        }
        for (AttachmentSlot slot : AttachmentSlot.values()) {
            List<ItemStack> list = this.attachmentStacks.get(slot);
            if (list != null && !list.isEmpty()) {
                inputLists.add(list);
            }
        }
        ingredients.setInputLists(VanillaTypes.ITEM, inputLists);
        ingredients.setOutput(VanillaTypes.ITEM, this.gunStack);
    }

    String getFeedSlotTooltipKey() {
        return getFeedSlotTooltipKey(this.gun.getReloadMode());
    }

    static String getFeedSlotTooltipKey(SuSyGunBehavior.GunReloadMode mode) {
        if (mode == SuSyGunBehavior.GunReloadMode.BELT) {
            return KEY_PREFIX + "slot_feed_belt";
        }
        if (mode == SuSyGunBehavior.GunReloadMode.STRIPPER_CLIP) {
            return KEY_PREFIX + "slot_feed_clip";
        }
        return KEY_PREFIX + "slot_feed_magazine";
    }

    static boolean isSingleShot(SuSyGunBehavior gun) {
        return gun != null && gun.getMaxMagazineSize() == 1;
    }

    @Override
    public void drawInfo(@NotNull Minecraft minecraft, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {
        FontRenderer font = minecraft.fontRenderer;

        drawTrimmed(font, this.gunStack.getDisplayName(), HEADER_X, 5, HEADER_WIDTH, TITLE_COLOR);

        String rawCaliber = I18n.format("susy.caliber." + this.gun.getCaliber());
        String strippedCaliber = TextFormatting.getTextWithoutFormattingCodes(rawCaliber);
        drawTrimmed(font, strippedCaliber != null ? strippedCaliber : rawCaliber, HEADER_X, 15, HEADER_WIDTH,
                SUBTEXT_COLOR);

        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "damage", formatStat(this.gun.getDamage())),
                LEFT_X, 30, LEFT_WIDTH, LABEL_COLOR);
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "muzzle_velocity", formatStat(this.gun.getMuzzleVelocity())),
                RIGHT_X, 30, RIGHT_WIDTH, LABEL_COLOR);

        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "penetration", formatStat(this.gun.getPenetration())),
                LEFT_X, 40, LEFT_WIDTH, LABEL_COLOR);
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "spread", formatStat(this.gun.getSpread())),
                RIGHT_X, 40, RIGHT_WIDTH, LABEL_COLOR);

        String aimTime = I18n.format(KEY_PREFIX + "seconds", formatSeconds(this.gun.getAimTime()));
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "aim_time", aimTime), LEFT_X, 50, LEFT_WIDTH, LABEL_COLOR);
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "recoil", formatStat(this.gun.getRecoilStrength())),
                RIGHT_X, 50, RIGHT_WIDTH, LABEL_COLOR);

        String capacity = formatCapacity(this.gun.getMinMagazineSize(), this.gun.getMaxMagazineSize());
        String reloadTime = I18n.format(KEY_PREFIX + "seconds", formatSeconds(this.baseReloadTicks));
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "capacity", capacity), LEFT_X, 60, LEFT_WIDTH, LABEL_COLOR);
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "reload_time", reloadTime), RIGHT_X, 60, RIGHT_WIDTH,
                LABEL_COLOR);

        String fireRate;
        if (isSingleShot(this.gun)) {
            fireRate = I18n.format(KEY_PREFIX + "single_shot");
        } else {
            int cooldown = this.gun.getCooldownTicks();
            fireRate = cooldown > 0 ? I18n.format(KEY_PREFIX + "rpm", formatFireRate(cooldown)) : "-";
        }
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "fire_rate", fireRate), LEFT_X, 70, LEFT_WIDTH, LABEL_COLOR);

        String feed = I18n
                .format(KEY_PREFIX + "reload_mode." + this.gun.getReloadMode().name().toLowerCase(Locale.ROOT));
        drawTrimmed(font, formatLabeledStat(KEY_PREFIX + "feed", feed), RIGHT_X, 70, RIGHT_WIDTH, LABEL_COLOR);

        int y = 81;
        String modesLine = formatLabeledStat(KEY_PREFIX + "fire_modes", formatFireModes());
        List<String> wrappedModes = font.listFormattedStringToWidth(modesLine, FULL_WIDTH);
        for (int i = 0; i < Math.min(2, wrappedModes.size()); i++) {
            font.drawString(wrappedModes.get(i), LEFT_X, y, LABEL_COLOR);
            y += 10;
        }

        font.drawString(I18n.format(KEY_PREFIX + "ammo_feed_header"), SLOT_AMMO_X, 105, SUBTEXT_COLOR);
        font.drawString(I18n.format(KEY_PREFIX + "attachments_header"), SLOT_ATTACH_START_X, 105, SUBTEXT_COLOR);

        if (this.ammoStacks.isEmpty()) {
            drawDisabledSlotOverlay(font, SLOT_AMMO_X, SLOT_ROW_Y);
        }
        if (this.feedStacks.isEmpty()) {
            drawDisabledSlotOverlay(font, SLOT_FEED_X, SLOT_ROW_Y);
        }
        AttachmentSlot[] slots = AttachmentSlot.values();
        for (int i = 0; i < slots.length; i++) {
            if (getAttachmentStacks(slots[i]).isEmpty()) {
                drawDisabledSlotOverlay(font, SLOT_ATTACH_START_X + i * SLOT_STEP_X, SLOT_ROW_Y);
            }
        }
    }

    @Override
    public @NotNull List<String> getTooltipStrings(int mouseX, int mouseY) {
        if (this.ammoStacks.isEmpty() && isInSlot(mouseX, mouseY, SLOT_AMMO_X, SLOT_ROW_Y)) {
            return Collections.singletonList(I18n.format(KEY_PREFIX + "slot_ammo_none"));
        }
        if (this.feedStacks.isEmpty() && isInSlot(mouseX, mouseY, SLOT_FEED_X, SLOT_ROW_Y)) {
            if (this.gun.getReloadMode() == SuSyGunBehavior.GunReloadMode.INTEGRAL_MAGAZINE) {
                return Collections.singletonList(I18n.format(KEY_PREFIX + "slot_feed_integral"));
            }
            return Collections.singletonList(I18n.format(KEY_PREFIX + "slot_feed_none"));
        }
        AttachmentSlot[] slots = AttachmentSlot.values();
        for (int i = 0; i < slots.length; i++) {
            int slotX = SLOT_ATTACH_START_X + i * SLOT_STEP_X;
            if (getAttachmentStacks(slots[i]).isEmpty() && isInSlot(mouseX, mouseY, slotX, SLOT_ROW_Y)) {
                String slotLabel = I18n.format("susy.gui.gun_attachments.slot." + slots[i].getSerializedName());
                if (!this.gun.supportsAttachment(slots[i])) {
                    return Collections.singletonList(I18n.format(KEY_PREFIX + "slot_unsupported", slotLabel));
                }
                return Collections.singletonList(I18n.format(KEY_PREFIX + "slot_no_items", slotLabel));
            }
        }
        return Collections.emptyList();
    }

    private static String formatLabeledStat(String key, String value) {
        return I18n.format(key, TextFormatting.BLACK + value);
    }

    private static void drawTrimmed(FontRenderer font, String text, int x, int y, int maxWidth, int color) {
        if (font.getStringWidth(text) <= maxWidth) {
            font.drawString(text, x, y, color);
            return;
        }
        String ellipsis = "...";
        int available = Math.max(0, maxWidth - font.getStringWidth(ellipsis));
        font.drawString(font.trimStringToWidth(text, available) + ellipsis, x, y, color);
    }

    private static void drawDisabledSlotOverlay(FontRenderer font, int slotX, int slotY) {
        Gui.drawRect(slotX + 1, slotY + 1, slotX + 17, slotY + 17, DISABLED_SLOT_OVERLAY);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        int dashX = slotX + (18 - font.getStringWidth("-")) / 2;
        font.drawString("-", dashX, slotY + 5, DISABLED_DASH_COLOR);
    }

    private static boolean isInSlot(int mouseX, int mouseY, int slotX, int slotY) {
        return mouseX >= slotX && mouseX < slotX + 18 && mouseY >= slotY && mouseY < slotY + 18;
    }

    private String formatFireModes() {
        List<String> labels = new ArrayList<>();
        for (GunFireMode mode : this.gun.getFireModes()) {
            String label = I18n.format("susy.gun.fire_mode." + mode.name().toLowerCase(Locale.ROOT));
            if (mode == GunFireMode.BURST && this.gun.getBurstCount() > 1) {
                label = I18n.format(KEY_PREFIX + "burst_format", label, this.gun.getBurstCount());
            }
            labels.add(label);
        }
        return String.join(", ", labels);
    }

    static String formatStat(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        if (Math.abs(rounded - Math.rint(rounded)) < 1e-6) {
            return Long.toString(Math.round(rounded));
        }
        String formatted = String.format(Locale.ROOT, "%.2f", rounded);
        int end = formatted.length();
        while (end > 0 && formatted.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && formatted.charAt(end - 1) == '.') {
            end--;
        }
        return formatted.substring(0, end);
    }

    static String formatFireRate(int cooldownTicks) {
        if (cooldownTicks <= 0) {
            return "-";
        }
        return formatStat(1200.0 / cooldownTicks);
    }

    static String formatSeconds(double ticks) {
        if (ticks <= 0.0) {
            return "0";
        }
        return formatStat(ticks / 20.0);
    }

    static String formatCapacity(int min, int max) {
        if (max <= 0) {
            return "-";
        }
        if (min <= 0 || min == max) {
            return Integer.toString(max);
        }
        return min + "-" + max;
    }
}
