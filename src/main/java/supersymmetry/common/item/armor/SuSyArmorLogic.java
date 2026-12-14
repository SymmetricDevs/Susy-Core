package supersymmetry.common.item.armor;

import gregtech.api.items.armor.ArmorMetaItem;
import gregtech.api.items.armor.IArmorLogic;
import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.stats.IItemDurabilityManager;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.ISpecialArmor;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.Nullable;
import supersymmetry.Supersymmetry;
import supersymmetry.api.items.IBreathingArmorLogic;
import supersymmetry.api.util.SuSyBulletDamageSource;
import supersymmetry.client.renderer.handler.ITextureRegistrar;

import java.util.ArrayList;
import java.util.List;

import static supersymmetry.api.util.SuSyUtility.susyId;

@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public class SuSyArmorLogic implements IBreathingArmorLogic, IItemDurabilityManager, ITextureRegistrar {

    public static final double PENETRATION_PER_MELEE_DAMAGE = 0.5;
    public static final int BASE_DURABILITY_DAMAGE_FROM_FULL_PENETRATION = 5;

    private static final EntityEquipmentSlot[] ARMOR_SLOTS = { EntityEquipmentSlot.FEET, EntityEquipmentSlot.LEGS,
            EntityEquipmentSlot.CHEST, EntityEquipmentSlot.HEAD };

    @SideOnly(Side.CLIENT)
    protected ModelBiped model;

    protected final EntityEquipmentSlot SLOT;

    private static final double DEFAULT_ABSORPTION = 0;

    protected int maxDurability;

    protected final String name;

    public SuSyArmorLogic(EntityEquipmentSlot slot, int maxDurability, String name) {
        SLOT = slot;
        this.maxDurability = maxDurability;
        this.name = name;
    }

    @Override
    public EntityEquipmentSlot getEquipmentSlot(ItemStack itemStack) {
        return SLOT;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return switch (SLOT) {
            case HEAD -> "susy:textures/armor/" + name +"_helmet.png";
            case CHEST -> "susy:textures/armor/" + name +"_chestplate.png";
            case LEGS -> "susy:textures/armor/" + name +"_leggings.png";
            case FEET -> "susy:textures/armor/" + name +"_boots.png";
            default -> null;
        };
    }

    @SideOnly(Side.CLIENT)
    @Override
    public @Nullable ModelBiped getArmorModel(EntityLivingBase entityLiving, ItemStack itemStack,
                                              EntityEquipmentSlot armorSlot, ModelBiped defaultModel) {
        return null; // will be set by extending classes (?)
    }

    @Override
    public void damageArmor(EntityLivingBase entity, ItemStack itemStack, DamageSource source, int damage,
                            EntityEquipmentSlot equipmentSlot) {
        changeDurability(itemStack, -damage);
    }

    @Override
    public boolean mayBreatheWith(ItemStack stack, EntityPlayer player) {
        return false;
    }

    @Override
    public double getDamageAbsorbed(ItemStack stack, EntityPlayer player) {
        return DEFAULT_ABSORPTION;
    }

    @Override
    public void addInformation(ItemStack stack, List<String> tooltips) {

    }

    @Override
    public double getDurabilityForDisplay(ItemStack itemStack) {
        if (this.maxDurability <= 0) return 1;
        return Math.clamp((double) getDurability(itemStack) / maxDurability, 0, 1);
    }

    int getDurability(ItemStack stack) {
        if (stack.getTagCompound() == null) {
            return maxDurability;
        }
        if (!stack.getTagCompound().hasKey("durability")) {
            stack.getTagCompound().setInteger("durability", maxDurability);
        }
        return stack.getTagCompound().getInteger("durability");
    }

    void changeDurability(ItemStack stack, int durabilityChange) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        NBTTagCompound compound = stack.getTagCompound();
        int newDurability = Math.clamp(getDurability(stack) + durabilityChange, 0, maxDurability);
        compound.setInteger("durability", newDurability);
        stack.setTagCompound(compound);
        if (newDurability <= 0) stack.setCount(0);
    }

    @Override
    public List<ResourceLocation> getTextureLocations() {
        List<ResourceLocation> models = new ArrayList<>();
        switch (SLOT) {
            case HEAD -> models.add(susyId("armor/gas_mask"));
            case CHEST -> models.add(susyId("armor/gas_tank"));
        }
        return models;
    }

    public static boolean hasSuSyArmor(EntityLivingBase target) {
        for (ItemStack armorItem : target.getArmorInventoryList()) {
            if (getSuSyArmor(armorItem) != null) return true;
        }
        return false;
    }

    public static SimpleArmor getSuSyArmor(ItemStack itemStack) {
        if (itemStack.getItem() instanceof ArmorMetaItem<?> metaItem) {
            IArmorLogic logic = metaItem.getItem(itemStack).getArmorLogic();
            return logic instanceof SimpleArmor armor ? armor : null;
        }
        return null;
    }

    /// {@link ISpecialArmor.ArmorProperties getProperties} only works for players, so mob protection has to be applied
    /// elsewhere; also applies durability damage to a player's armor if it was fully penetrated, since forge doesn't do
    /// that normally
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        if (target.world.isRemote) return;

        DamageSource source = event.getSource();
        if (!(target instanceof EntityPlayer)) {
            applyMobProtection(event, target, source);
            return;
        }
        wearFullyPenetratedArmor(event, target, source);
    }

    /// mob version of {@link ISpecialArmor.ArmorProperties getProperties}; the same damage scaling but no durability damage
    /// to prevent cheese
    private static void applyMobProtection(LivingHurtEvent event, EntityLivingBase target, DamageSource source) {
        double damage = event.getAmount();
        if (damage <= 0) return;

        if (source instanceof SuSyBulletDamageSource bullet) {
            // like for players, only the piece that was hit protects
            SimpleArmor armor = getSuSyArmor(target.getItemStackFromSlot(hitBodyPartOf(bullet)));
            if (armor == null) return;
            event.setAmount((float) (damage * penetrationFraction(armor, bullet.getPenetration())));
            return;
        }

        if (!isMelee(source)) return;

        // like Forge does for players, every piece contributes and the total absorption is clamped to 100%
        double absorbed = 0;
        boolean hasArmor = false;
        for (EntityEquipmentSlot slot : ARMOR_SLOTS) {
            SimpleArmor armor = getSuSyArmor(target.getItemStackFromSlot(slot));
            if (armor == null) continue;
            hasArmor = true;
            absorbed += 1 - penetrationFraction(armor, damage * PENETRATION_PER_MELEE_DAMAGE);
        }
        if (!hasArmor) return;
        event.setAmount((float) (damage * Math.max(0, 1 - absorbed)));
    }

    private static void wearFullyPenetratedArmor(LivingHurtEvent event, EntityLivingBase target, DamageSource source) {
        // For a fully penetrating hit the armor did not reduce anything, so the amount is still the full hit.
        // Partially absorbed hits are already paid for by damageArmor.
        double damage = event.getAmount();

        if (source instanceof SuSyBulletDamageSource bullet) {
            wearIfFullyPenetrated(target, hitBodyPartOf(bullet), bullet.getPenetration());
        } else if (isMelee(source)) {
            double penetration = damage * PENETRATION_PER_MELEE_DAMAGE;
            for (EntityEquipmentSlot slot : ARMOR_SLOTS) {
                wearIfFullyPenetrated(target, slot, penetration);
            }
        }
    }

    private static void wearIfFullyPenetrated(EntityLivingBase target, EntityEquipmentSlot slot, double penetration) {
        ItemStack stack = target.getItemStackFromSlot(slot);
        SimpleArmor armor = getSuSyArmor(stack);
        if (armor == null) return;
        if (penetrationFraction(armor, penetration) < 1.0) return;

        armor.changeDurability(stack, (int) (-BASE_DURABILITY_DAMAGE_FROM_FULL_PENETRATION * penetration / armor.getMaxPenetration()));
        if (stack.getCount() <= 0) {
            // Forge only clears the slot for damage absorbed in applyArmor, so it has to be done here
            target.setItemStackToSlot(slot, ItemStack.EMPTY);
        }
    }

    private static double penetrationFraction(SimpleArmor armor, double penetration) {
        return armor.damageFraction(penetration, armor.getMinPenetration(), armor.getMaxPenetration());
    }

    private static EntityEquipmentSlot hitBodyPartOf(SuSyBulletDamageSource bullet) {
        EntityEquipmentSlot hitBodyPart = bullet.getHitBodyPart();
        return hitBodyPart == null ? EntityEquipmentSlot.CHEST : hitBodyPart;
    }

    private static boolean isMelee(DamageSource source) {
        return "player".equals(source.getDamageType()) || "mob".equals(source.getDamageType());
    }

}

