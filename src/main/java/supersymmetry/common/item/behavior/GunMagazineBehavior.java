package supersymmetry.common.item.behavior;

import static supersymmetry.common.item.SuSyMetaItems.*;
import static supersymmetry.common.item.behavior.SuSyGunBehavior.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;

import org.jetbrains.annotations.Nullable;

import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.items.metaitem.stats.IItemDurabilityManager;
import gregtech.api.items.metaitem.stats.ISubItemHandler;
import lombok.Getter;
import supersymmetry.api.guns.SuSyAmmoType;
import supersymmetry.common.item.SuSyMetaItems;

public class GunMagazineBehavior implements IItemBehaviour, IItemDurabilityManager, ISubItemHandler {

    @Getter
    private final int maxCapacity;
    private final double massMultiplier;

    public GunMagazineBehavior(int maxCapacity, double massMultiplier) {
        this.maxCapacity = maxCapacity;
        this.massMultiplier = massMultiplier;
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        if (!itemStack.hasTagCompound()) {
            lines.add(I18n.format("susy.gun.tooltip.empty"));
            return;
        }
        NBTTagCompound tag = itemStack.getTagCompound();
        if (tag == null || !tag.hasKey(NBT_AMMO) || tag.getInteger(NBT_AMMO) == 0) {
            lines.add(I18n.format("susy.gun.tooltip.empty"));
        } else {
            if (tag.hasKey(NBT_AMMO_TYPE)) {
                String ammoType = tag.getString(NBT_AMMO_TYPE);
                lines.add(I18n.format("susy.gun.tooltip.magazine.bullet_type",
                        I18n.format("susy.ammo_type." + ammoType)));
            }
            if (tag.hasKey(NBT_CALIBER)) {
                String caliber = tag.getString(NBT_CALIBER);
                lines.add(I18n.format("susy.gun.tooltip.magazine.caliber", I18n.format("susy.caliber." + caliber)));
            }
            lines.add(tag.getInteger(NBT_AMMO) + "/" + this.maxCapacity);
        }
    }

    /// Finds the first non-empty magazine fitting the given gun (in terms of caliber and max mag size). The mag is
    /// guaranteed to have caliber, ammo, and ammo type NBT tags. Returns null if no valid mag exists. Finds any item
    /// with an NBT_CALIBER tag matching the gun if the gun has an integral magazine.
    @Nullable public static ItemStack findValidMagazine(EntityPlayer player, ItemStack gun) {
        if (gun.getItem() instanceof MetaItem metaItem) {
            if (metaItem.getBehaviours(gun).getFirst() instanceof SuSyGunBehavior gunBehavior) {
                int minMagSize = gunBehavior.getMinMagazineSize();
                int maxMagSize = gunBehavior.getMaxMagazineSize();
                String caliber = gunBehavior.getCaliber();
                if (gunBehavior.getReloadMode() != GunReloadMode.INTEGRAL_MAGAZINE &&
                        gunBehavior.getReloadMode() != GunReloadMode.STRIPPER_CLIP) {
                    for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
                        ItemStack checkedItem = player.inventory.getStackInSlot(i);
                        if (checkedItem.getItem() instanceof MetaItem metaItem1 &&
                                !metaItem1.getBehaviours(checkedItem).isEmpty()) {
                            if (metaItem1.getBehaviours(checkedItem)
                                    .getFirst() instanceof GunMagazineBehavior magBehavior &&
                                    checkedItem.hasTagCompound()) {
                                if (magBehavior.getMaxCapacity() <= maxMagSize &&
                                        magBehavior.getMaxCapacity() >= minMagSize &&
                                        checkedItem.getTagCompound().hasKey(NBT_CALIBER) &&
                                        checkedItem.getTagCompound().hasKey(NBT_AMMO) &&
                                        checkedItem.getTagCompound().hasKey(NBT_AMMO_TYPE)) {
                                    if (checkedItem.getTagCompound().getString(NBT_CALIBER).equals(caliber) &&
                                            checkedItem.getTagCompound().getInteger(NBT_AMMO) > 0 &&
                                            (gunBehavior.getReloadMode() != GunReloadMode.BELT ||
                                                    magBehavior.getMaxCapacity() > MIN_BELT_SIZE))
                                        return checkedItem;
                                }
                            }
                        }
                    }
                } else if (gunBehavior.getReloadMode() == GunReloadMode.STRIPPER_CLIP) {
                    for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
                        ItemStack checkedItem = player.inventory.getStackInSlot(i);
                        if (checkedItem.hasTagCompound() &&
                                checkedItem.getItem() == STRIPPER_CLIP.getStackForm().getItem() &&
                                checkedItem.getMetadata() == STRIPPER_CLIP.getStackForm().getMetadata()) {
                            NBTTagCompound tag = checkedItem.getTagCompound();
                            if (tag.hasKey(NBT_CALIBER)) {
                                if (tag.getString(NBT_CALIBER).equals(caliber)) return checkedItem;
                            }
                        }
                    }
                } else {
                    for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
                        ItemStack checkedItem = player.inventory.getStackInSlot(i);
                        if (checkedItem.hasTagCompound() &&
                                (checkedItem.getMetadata() != STRIPPER_CLIP.getStackForm().getMetadata() ||
                                        checkedItem.getItem() != STRIPPER_CLIP.getStackForm().getItem())) {
                            if (checkedItem.getItem() instanceof MetaItem<?> metaItem1) {
                                if (!metaItem1.getBehaviours(checkedItem).isEmpty()) {
                                    if (metaItem1.getBehaviours(checkedItem).getFirst() instanceof GunMagazineBehavior)
                                        continue;
                                }
                            }
                            NBTTagCompound tag = checkedItem.getTagCompound();
                            if (tag.hasKey(NBT_CALIBER)) {
                                if (tag.getString(NBT_CALIBER).equals(caliber)) return checkedItem;
                            }
                        }
                    }
                }

            }
        }

        return null;
    }

    @Nullable public static GunMagazineBehavior getMagBehavior(ItemStack stack) {
        if (stack.getItem() instanceof MetaItem metaItem) {
            if (!metaItem.getBehaviours(stack).isEmpty()) {
                if (metaItem.getBehaviours(stack).getFirst() instanceof GunMagazineBehavior magazineBehavior)
                    return magazineBehavior;
            }
        }
        return null;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack itemStack) {
        if (!itemStack.hasTagCompound()) return 0;
        NBTTagCompound tag = itemStack.getTagCompound();
        if (!tag.hasKey(NBT_AMMO)) return 0;

        return (double) tag.getInteger(NBT_AMMO) / this.maxCapacity;
    }

    // "magazines" below this capacity will be magazines, ones above will be belts
    public static final int MIN_BELT_SIZE = 101;

    public static boolean fitsGun(int capacity, @Nullable SuSyGunBehavior gun) {
        if (gun == null || capacity <= 0) {
            return false;
        }
        GunReloadMode mode = gun.getReloadMode();
        if (mode == GunReloadMode.INTEGRAL_MAGAZINE || mode == GunReloadMode.STRIPPER_CLIP) {
            return false;
        }
        if (capacity < gun.getMinMagazineSize() || capacity > gun.getMaxMagazineSize()) {
            return false;
        }
        return mode == GunReloadMode.BELT ? capacity > MIN_BELT_SIZE : capacity <= MIN_BELT_SIZE;
    }

    public static String computeMagazineSubType(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty() || !itemStack.hasTagCompound()) {
            return "";
        }
        NBTTagCompound tag = itemStack.getTagCompound();
        if (tag == null || !tag.hasKey(NBT_AMMO) || tag.getInteger(NBT_AMMO) <= 0 ||
                !tag.hasKey(NBT_CALIBER) || tag.getString(NBT_CALIBER).isEmpty()) {
            return "";
        }
        String caliber = tag.getString(NBT_CALIBER);
        String ammoType = tag.hasKey(NBT_AMMO_TYPE) && !tag.getString(NBT_AMMO_TYPE).isEmpty() ?
                tag.getString(NBT_AMMO_TYPE) : FULL_METAL_JACKET.name;
        return caliber + ":" + ammoType;
    }

    public static ItemStack createFilledMagazine(ItemStack baseStack, int capacity, String caliber, String ammoType) {
        ItemStack filled = baseStack.copy();
        filled.setCount(1);
        NBTTagCompound tag = getOrCreateTag(filled);
        tag.setInteger(NBT_AMMO, capacity);
        tag.setString(NBT_CALIBER, caliber);
        tag.setString(NBT_AMMO_TYPE, ammoType);
        return filled;
    }

    public static List<SuSyAmmoType> ammoTypesForCaliber(String caliber) {
        return CALIBER_18_SHOTGUN.equals(caliber) ?
                BulletTooltipBehavior.shotgunOrderedAmmoTypes() : BulletTooltipBehavior.metallicAmmoTypes();
    }

    public static List<ItemStack> getCompatibleFeedStacks(@Nullable SuSyGunBehavior gun) {
        if (gun == null || gun.getReloadMode() == GunReloadMode.INTEGRAL_MAGAZINE) {
            return Collections.emptyList();
        }
        if (gun.getReloadMode() == GunReloadMode.STRIPPER_CLIP) {
            if (STRIPPER_CLIP == null) {
                return Collections.emptyList();
            }
            ItemStack clip = STRIPPER_CLIP.getStackForm();
            getOrCreateTag(clip).setString(NBT_CALIBER, gun.getCaliber());
            return Collections.singletonList(clip);
        }
        MetaItem<?> metaItem = SuSyMetaItems.getMetaItem();
        if (metaItem == null) {
            return Collections.emptyList();
        }
        List<MetaItem<?>.MetaValueItem> matchingMags = new ArrayList<>();
        for (MetaItem<?>.MetaValueItem valueItem : metaItem.getAllItems()) {
            GunMagazineBehavior magBehavior = findMagBehavior(valueItem);
            if (magBehavior != null && fitsGun(magBehavior.getMaxCapacity(), gun)) {
                matchingMags.add(valueItem);
            }
        }
        if (matchingMags.isEmpty()) {
            return Collections.emptyList();
        }
        matchingMags
                .sort(Comparator.<MetaItem<?>.MetaValueItem>comparingInt(item -> findMagBehavior(item).getMaxCapacity())
                        .thenComparingInt(item -> item.metaValue));

        String caliber = gun.getCaliber();
        List<SuSyAmmoType> ammoTypes = ammoTypesForCaliber(caliber);
        List<ItemStack> result = new ArrayList<>(matchingMags.size() * ammoTypes.size());
        for (SuSyAmmoType ammoType : ammoTypes) {
            for (MetaItem<?>.MetaValueItem valueItem : matchingMags) {
                GunMagazineBehavior magBehavior = findMagBehavior(valueItem);
                result.add(createFilledMagazine(valueItem.getStackForm(), magBehavior.getMaxCapacity(), caliber,
                        ammoType.name));
            }
        }
        return result;
    }

    @Nullable private static GunMagazineBehavior findMagBehavior(MetaItem<?>.MetaValueItem valueItem) {
        for (IItemBehaviour behaviour : valueItem.getBehaviours()) {
            if (behaviour instanceof GunMagazineBehavior mag) {
                return mag;
            }
        }
        return null;
    }

    @Override
    public String getItemSubType(ItemStack itemStack) {
        return computeMagazineSubType(itemStack);
    }

    @Override
    public void getSubItems(ItemStack itemStack, CreativeTabs creativeTab, NonNullList<ItemStack> subItems) {
        subItems.add(itemStack.copy());
        for (String caliber : collectCompatibleCalibers(this.maxCapacity)) {
            for (SuSyAmmoType ammoType : ammoTypesForCaliber(caliber)) {
                subItems.add(createFilledMagazine(itemStack, this.maxCapacity, caliber, ammoType.name));
            }
        }
    }

    private static Set<String> collectCompatibleCalibers(int capacity) {
        Set<String> result = new LinkedHashSet<>();
        MetaItem<?> metaItem = SuSyMetaItems.getMetaItem();
        if (metaItem == null) {
            return result;
        }
        List<MetaItem<?>.MetaValueItem> items = new ArrayList<>(metaItem.getAllItems());
        items.sort(Comparator.comparingInt(item -> item.metaValue));
        for (MetaItem<?>.MetaValueItem valueItem : items) {
            for (IItemBehaviour behaviour : valueItem.getBehaviours()) {
                if (behaviour instanceof SuSyGunBehavior gun && fitsGun(capacity, gun)) {
                    result.add(gun.getCaliber());
                }
            }
        }
        return result;
    }

    @Nullable public static ItemStack getMagFromSize(int size) {
        if (size == 5) return MAGAZINE_5.getStackForm();
        if (size == 10) return MAGAZINE_10.getStackForm();
        if (size == 15) return MAGAZINE_15.getStackForm();
        if (size == 20) return MAGAZINE_20.getStackForm();
        if (size == 30) return MAGAZINE_30.getStackForm();
        if (size == 50) return MAGAZINE_50.getStackForm();
        if (size == 200) return BELT_200.getStackForm();

        return null;
    }

    /// Finds a bullet (not magazine) matching the given caliber. Returns a stack of the given size, or null if nothing
    /// was found.
    @Nullable public static ItemStack getBulletFromCaliber(String caliber, int stackSize) {
        ItemStack stack = null;
        if (calibers.contains(caliber)) stack = BASIC_CARTRIDGE.getStackForm(stackSize);
        if (caliber.equals(CALIBER_PAPER_CARTRIDGE)) stack = PAPER_CARTRIDGE.getStackForm(stackSize);
        if (caliber.equals(CALIBER_11x24_BP)) stack = GUNPOWDER_CARTRIDGE.getStackForm(stackSize);
        if (caliber.equals(CALIBER_13x45_BP)) stack = GUNPOWDER_CARTRIDGE.getStackForm(stackSize);
        if (caliber.equals(CALIBER_18_SHOTGUN_BP)) stack = GUNPOWDER_CARTRIDGE.getStackForm(stackSize);
        if (caliber.equals(CALIBER_18_SHOTGUN)) stack = SHOTGUN_SHELL.getStackForm(stackSize);

        if (stack != null) getOrCreateTag(stack).setString(NBT_CALIBER, caliber);
        return stack;
    }
}
