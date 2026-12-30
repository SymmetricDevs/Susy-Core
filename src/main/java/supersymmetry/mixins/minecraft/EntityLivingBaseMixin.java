package supersymmetry.mixins.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import supersymmetry.common.event.GravityHandler;

@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseMixin {

    // In order: falling through air, then sinking in water and lava
    @ModifyExpressionValue(method = "travel",
                           at = { @At(value = "CONSTANT", args = "doubleValue=0.08D"),
                                   @At(value = "CONSTANT", args = "doubleValue=0.02D") },
                           require = 3)
    private double susy$scaleGravity(double gravity) {
        return gravity * GravityHandler.getGravityMultiplier(((Entity) (Object) this).world);
    }
}
