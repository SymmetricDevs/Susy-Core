package supersymmetry.client.renderer.handler.entity;

import net.minecraft.util.ResourceLocation;

import software.bernie.geckolib3.model.AnimatedGeoModel;
import supersymmetry.Supersymmetry;
import supersymmetry.common.entities.humanoid.EntityHumanoid;

/**
 * GeckoLib geometry, texture, and animation provider for {@link EntityHumanoid}.
 */
public class HumanoidModel extends AnimatedGeoModel<EntityHumanoid> {

    /** Resource location of the shared humanoid geometry. */
    private static final ResourceLocation MODEL_RESOURCE = new ResourceLocation(Supersymmetry.MODID,
            "geo/npc/humanoid/humanoid.geo.json");

    /** Resource location of the humanoid texture. */
    private static final ResourceLocation TEXTURE_RESOURCE = new ResourceLocation(Supersymmetry.MODID,
            "textures/entities/npc/humanoid/humanoid.png");

    /** Resource location of the humanoid animation file. */
    private static final ResourceLocation ANIMATION_RESOURCE = new ResourceLocation(Supersymmetry.MODID,
            "animations/npc/humanoid/humanoid.animation.json");

    /**
     * Returns the shared humanoid geometry resource location.
     *
     * @param entity the rendered humanoid
     * @return the geometry resource location
     */
    @Override
    public ResourceLocation getModelLocation(EntityHumanoid entity) {
        return MODEL_RESOURCE;
    }

    /**
     * Returns the humanoid texture resource location.
     *
     * @param entity the rendered humanoid
     * @return the texture resource location
     */
    @Override
    public ResourceLocation getTextureLocation(EntityHumanoid entity) {
        return TEXTURE_RESOURCE;
    }

    /**
     * Returns the humanoid animation file resource location.
     *
     * @param entity the rendered humanoid
     * @return the animation file resource location
     */
    @Override
    public ResourceLocation getAnimationFileLocation(EntityHumanoid entity) {
        return ANIMATION_RESOURCE;
    }
}
