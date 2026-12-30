package supersymmetry.mixins.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityThrowable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import supersymmetry.common.event.GravityHandler;

@Mixin(EntityThrowable.class)
public abstract class EntityThrowableMixin {

    @ModifyExpressionValue(method = "onUpdate",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/entity/projectile/EntityThrowable;getGravityVelocity()F"))
    private float susy$scaleGravity(float gravity) {
        return (float) (gravity * GravityHandler.getGravityMultiplier(((Entity) (Object) this).world));
    }
}
