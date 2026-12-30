package supersymmetry.mixins.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import supersymmetry.common.event.GravityHandler;

@Mixin(EntityArrow.class)
public abstract class EntityArrowMixin {

    @ModifyExpressionValue(method = "onUpdate",
                           at = @At(value = "CONSTANT", args = "doubleValue=0.05000000074505806D"))
    private double susy$scaleGravity(double gravity) {
        return gravity * GravityHandler.getGravityMultiplier(((Entity) (Object) this).world);
    }
}
