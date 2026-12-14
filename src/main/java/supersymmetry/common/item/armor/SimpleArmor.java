package supersymmetry.common.item.armor;

import lombok.Getter;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.ISpecialArmor;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import supersymmetry.api.items.IGeoMetaArmor;
import supersymmetry.api.util.SuSyBulletDamageSource;
import supersymmetry.client.renderer.handler.GeoMetaArmorRenderer;

import java.util.Collections;
import java.util.List;

import static supersymmetry.api.util.SuSyUtility.susyId;

public class SimpleArmor extends SuSyArmorLogic implements IGeoMetaArmor {

    private final String name;

    @Getter
    private final double minPenetration;
    @Getter
    private final double maxPenetration;

    private final double relativeAbsorption;

    private AnimationFactory factory;

    public SimpleArmor(EntityEquipmentSlot slot, int maxDurability, String name, double minPenetration,
                       double maxPenetration, double relativeAbsorption) {
        super(slot, maxDurability, name);
        this.name = name;
        this.minPenetration = minPenetration;
        this.maxPenetration = maxPenetration;
        this.relativeAbsorption = relativeAbsorption;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return textureRL().toString();
    }

    @Nullable @SideOnly(Side.CLIENT)
    @Override
    public ModelBiped getArmorModel(EntityLivingBase entityLiving, ItemStack itemStack, EntityEquipmentSlot armorSlot,
                                    ModelBiped defaultModel) {
        return GeoMetaArmorRenderer.INSTANCE.setCurrentItem(entityLiving, itemStack, armorSlot)
                .applyEntityStats(defaultModel).applySlot(armorSlot);
    }

    @Override
    public List<ResourceLocation> getTextureLocations() {
        return Collections.emptyList();
    }

    @Override
    public void registerControllers(AnimationData data) {
        /* Do nothing */
    }

    @Override
    public AnimationFactory getFactory() {
        if (this.factory == null) {
            this.factory = new AnimationFactory(this);
        }
        return this.factory;
    }

    @Override
    public String getGeoName() {
        return name + "_armor";
    }

    // No animation needed
    @Override
    public ResourceLocation animationRL() {
        return susyId("animations/dummy.animation.json");
    }

    @Override
    public ISpecialArmor.ArmorProperties getProperties(EntityLivingBase player, @NotNull ItemStack armor,
                                                       DamageSource source, double damage,
                                                       EntityEquipmentSlot equipmentSlot) {

        ISpecialArmor.ArmorProperties prop = new ISpecialArmor.ArmorProperties(0, 0.0, 0);
        if (source.isUnblockable()) return prop;
        prop.Armor = getAbsorption(armor) * relativeAbsorption * 20;
        if (source instanceof SuSyBulletDamageSource bullet) {
            EntityEquipmentSlot hitBodyPart = bullet.getHitBodyPart();
            if (hitBodyPart == null) hitBodyPart = EntityEquipmentSlot.CHEST;
            if (equipmentSlot != hitBodyPart) return new ISpecialArmor.ArmorProperties(0, 0.0, 0);
            prop.AbsorbRatio = 1 - damageFraction(bullet.getPenetration(), getMinPenetration(), getMaxPenetration());
            prop.Armor = 0;
            prop.AbsorbMax = (int) Math.ceil(damage);
        } else if ("player".equals(source.getDamageType()) || "mob".equals(source.getDamageType())) {
            prop.AbsorbRatio = 1 - damageFraction(damage * PENETRATION_PER_MELEE_DAMAGE,
                    getMinPenetration(), getMaxPenetration());
            prop.Armor = 0;
            prop.AbsorbMax = (int) Math.ceil(damage);
        }

        return prop;
    }

    public double damageFraction(double penetration, double minPenetration, double maxPenetration) {
        if (minPenetration >= maxPenetration) {
            return penetration >= maxPenetration ? 1 : 0;
        }
        return Math.clamp((penetration - minPenetration) / (maxPenetration - minPenetration), 0, 1);
    }

    public void addInformation(ItemStack stack, List<String> strings) {
        strings.add(I18n.format("supersymmetry.min_penetration", this.minPenetration));
        strings.add(I18n.format("supersymmetry.max_penetration", this.maxPenetration));

        int armor = (int) Math.round(20.0F * this.getAbsorption(this.SLOT) * this.relativeAbsorption);
        if (armor > 0)
            strings.add(I18n.format("attribute.modifier.plus.0", armor, I18n.format("attribute.name.generic.armor")));
    }

    @Override
    public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot) {
        return (int) Math.round(20.0F * this.getAbsorption(armor) * relativeAbsorption);
    }

    protected float getAbsorption(ItemStack itemStack) {
        return getAbsorption(getEquipmentSlot(itemStack));
    }

    protected float getAbsorption(EntityEquipmentSlot slot) {
        return switch (slot) {
            case HEAD, FEET -> 0.15F;
            case CHEST -> 0.4F;
            case LEGS -> 0.3F;
            default -> 0.0F;
        };
    }

}
