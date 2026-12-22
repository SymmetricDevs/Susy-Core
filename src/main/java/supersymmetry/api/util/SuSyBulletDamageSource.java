package supersymmetry.api.util;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.EntityDamageSource;

import lombok.Getter;
import supersymmetry.api.guns.SuSyAmmoType;

public class SuSyBulletDamageSource extends EntityDamageSource {

    @Getter
    private final double penetration;
    @Getter
    private final SuSyAmmoType ammoType;
    @Getter
    private final EntityEquipmentSlot hitBodyPart;

    public SuSyBulletDamageSource(String damageTypeIn, double penetration, SuSyAmmoType ammoType,
                                  EntityLivingBase attacker, EntityEquipmentSlot hitBodyPart) {
        super(damageTypeIn, attacker);
        this.setProjectile();
        this.hitBodyPart = hitBodyPart;
        this.penetration = penetration;
        this.ammoType = ammoType;
    }
}
