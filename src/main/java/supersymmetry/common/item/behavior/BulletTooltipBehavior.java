package supersymmetry.common.item.behavior;

import static supersymmetry.common.item.SuSyMetaItems.BASIC_CARTRIDGE;
import static supersymmetry.common.item.SuSyMetaItems.GUNPOWDER_CARTRIDGE;
import static supersymmetry.common.item.SuSyMetaItems.PAPER_CARTRIDGE;
import static supersymmetry.common.item.SuSyMetaItems.SHOTGUN_SHELL;
import static supersymmetry.common.item.behavior.SuSyGunBehavior.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;

import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.MetaItem.MetaValueItem;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.items.metaitem.stats.ISubItemHandler;
import supersymmetry.api.guns.SuSyAmmoType;
import supersymmetry.common.item.SuSyMetaItems;

public class BulletTooltipBehavior implements IItemBehaviour, ISubItemHandler {

    private static final List<String> METALLIC_CALIBERS = Collections.unmodifiableList(Arrays.asList(
            CALIBER_11x24,
            CALIBER_7_5x55,
            CALIBER_5_7x30,
            CALIBER_5_5x45,
            CALIBER_8_6x70,
            CALIBER_13x30,
            CALIBER_13x100,
            CALIBER_6_8x50));

    private final Map<String, List<SuSyAmmoType>> configuredVariants;
    private final boolean caliberOnly;
    private final boolean dynamicStripperClipCalibers;

    public BulletTooltipBehavior() {
        this(Collections.emptyMap(), false, false);
    }

    private BulletTooltipBehavior(Map<String, List<SuSyAmmoType>> configuredVariants, boolean caliberOnly,
                                  boolean dynamicStripperClipCalibers) {
        this.configuredVariants = configuredVariants;
        this.caliberOnly = caliberOnly;
        this.dynamicStripperClipCalibers = dynamicStripperClipCalibers;
    }

    public static BulletTooltipBehavior paperCartridge() {
        Map<String, List<SuSyAmmoType>> variants = new LinkedHashMap<>();
        variants.put(CALIBER_PAPER_CARTRIDGE, Arrays.asList(FULL_METAL_JACKET, BUCKSHOT));
        return new BulletTooltipBehavior(variants, false, false);
    }

    public static BulletTooltipBehavior gunpowderCartridge() {
        Map<String, List<SuSyAmmoType>> variants = new LinkedHashMap<>();
        variants.put(CALIBER_11x24_BP, Collections.singletonList(FULL_METAL_JACKET));
        variants.put(CALIBER_13x45_BP, Collections.singletonList(FULL_METAL_JACKET));
        variants.put(CALIBER_18_SHOTGUN_BP, Arrays.asList(BUCKSHOT, FULL_METAL_JACKET));
        return new BulletTooltipBehavior(variants, false, false);
    }

    public static BulletTooltipBehavior stripperClip() {
        return new BulletTooltipBehavior(Collections.emptyMap(), true, true);
    }

    public static BulletTooltipBehavior shotgunShell() {
        Map<String, List<SuSyAmmoType>> variants = new LinkedHashMap<>();
        variants.put(CALIBER_18_SHOTGUN, shotgunOrderedAmmoTypes());
        return new BulletTooltipBehavior(variants, false, false);
    }

    public static BulletTooltipBehavior metallicCartridge() {
        List<SuSyAmmoType> metallicTypes = metallicAmmoTypes();
        Map<String, List<SuSyAmmoType>> variants = new LinkedHashMap<>();
        for (String caliber : METALLIC_CALIBERS) {
            variants.put(caliber, metallicTypes);
        }
        return new BulletTooltipBehavior(variants, false, false);
    }

    static List<SuSyAmmoType> shotgunOrderedAmmoTypes() {
        List<SuSyAmmoType> ordered = new ArrayList<>(ammoTypes.size());
        ordered.add(BUCKSHOT);
        for (SuSyAmmoType type : ammoTypes) {
            if (type != BUCKSHOT) {
                ordered.add(type);
            }
        }
        return Collections.unmodifiableList(ordered);
    }

    static List<SuSyAmmoType> metallicAmmoTypes() {
        List<SuSyAmmoType> metallic = new ArrayList<>(ammoTypes.size());
        for (SuSyAmmoType type : ammoTypes) {
            if (type != BUCKSHOT) {
                metallic.add(type);
            }
        }
        return Collections.unmodifiableList(metallic);
    }

    public static String computeBulletSubType(ItemStack stack, boolean caliberOnly) {
        if (stack == null || stack.isEmpty() || !stack.hasTagCompound()) {
            return "";
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return "";
        }
        boolean hasCaliber = tag.hasKey(NBT_CALIBER);
        boolean hasAmmoType = tag.hasKey(NBT_AMMO_TYPE);
        if (!hasCaliber && !hasAmmoType) {
            return "";
        }
        String caliber = tag.getString(NBT_CALIBER);
        if (caliberOnly) {
            return caliber;
        }
        String ammoType = hasAmmoType && !tag.getString(NBT_AMMO_TYPE).isEmpty() ? tag.getString(NBT_AMMO_TYPE) :
                FULL_METAL_JACKET.name;
        return caliber + ":" + ammoType;
    }

    public static List<ItemStack> getCompatibleAmmoStacks(String caliber) {
        if (caliber == null || caliber.isEmpty()) {
            return Collections.emptyList();
        }
        List<ItemStack> result = new ArrayList<>();
        MetaValueItem[] ammoItems = { PAPER_CARTRIDGE, GUNPOWDER_CARTRIDGE, SHOTGUN_SHELL, BASIC_CARTRIDGE };
        for (MetaValueItem item : ammoItems) {
            if (item == null) {
                continue;
            }
            NonNullList<ItemStack> subItems = NonNullList.create();
            item.getSubItemHandler().getSubItems(item.getStackForm(), CreativeTabs.SEARCH, subItems);
            for (ItemStack stack : subItems) {
                NBTTagCompound tag = stack.getTagCompound();
                if (tag != null && caliber.equals(tag.getString(NBT_CALIBER))) {
                    result.add(stack.copy());
                }
            }
        }
        return result;
    }

    @Override
    public String getItemSubType(ItemStack itemStack) {
        return computeBulletSubType(itemStack, this.caliberOnly);
    }

    @Override
    public void getSubItems(ItemStack itemStack, CreativeTabs creativeTab, NonNullList<ItemStack> subItems) {
        subItems.add(itemStack.copy());
        if (this.dynamicStripperClipCalibers) {
            for (String caliber : collectStripperClipCalibers()) {
                ItemStack variant = itemStack.copy();
                variant.setCount(1);
                getOrCreateTag(variant).setString(NBT_CALIBER, caliber);
                subItems.add(variant);
            }
            return;
        }
        for (Map.Entry<String, List<SuSyAmmoType>> entry : this.configuredVariants.entrySet()) {
            String caliber = entry.getKey();
            for (SuSyAmmoType ammoType : entry.getValue()) {
                ItemStack variant = itemStack.copy();
                variant.setCount(1);
                NBTTagCompound tag = getOrCreateTag(variant);
                tag.setString(NBT_CALIBER, caliber);
                if (!this.caliberOnly) {
                    tag.setString(NBT_AMMO_TYPE, ammoType.name);
                }
                subItems.add(variant);
            }
        }
    }

    private static Set<String> collectStripperClipCalibers() {
        Set<String> result = new LinkedHashSet<>();
        MetaItem<?> metaItem = SuSyMetaItems.getMetaItem();
        if (metaItem != null) {
            List<MetaItem<?>.MetaValueItem> items = new ArrayList<>(metaItem.getAllItems());
            items.sort(Comparator.comparingInt(item -> item.metaValue));
            for (MetaItem<?>.MetaValueItem valueItem : items) {
                for (IItemBehaviour behaviour : valueItem.getBehaviours()) {
                    if (behaviour instanceof SuSyGunBehavior gun &&
                            gun.getReloadMode() == GunReloadMode.STRIPPER_CLIP) {
                        result.add(gun.getCaliber());
                    }
                }
            }
        }
        if (result.isEmpty()) {
            result.add(CALIBER_7_5x55);
        }
        return result;
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        if (itemStack.hasTagCompound()) {
            NBTTagCompound tag = itemStack.getTagCompound();
            if (tag.hasKey(NBT_CALIBER)) {
                lines.add(I18n.format("susy.gun.tooltip.caliber",
                        I18n.format("susy.caliber." + tag.getString(NBT_CALIBER))));
            }
            if (tag.hasKey(NBT_AMMO_TYPE)) {
                lines.add(I18n.format("susy.gun.tooltip.bullet_type",
                        I18n.format("susy.ammo_type." + tag.getString(NBT_AMMO_TYPE))));
            }
        }
    }
}
