package supersymmetry.client.renderer.handler.entity;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;
import supersymmetry.common.entities.humanoid.EntityHumanoid;

/**
 * GeckoLib geometry, texture, and animation provider for {@link EntityHumanoid}.
 * The provider is shared by all humanoid entities. It resolves and caches the rig profile for the currently loaded
 * geometry and caches texture locations per synced texture variant.
 */
public class HumanoidModel extends AnimatedGeoModel<EntityHumanoid> {

    private static final ResourceLocation MODEL_RESOURCE = new ResourceLocation(Supersymmetry.MODID,
            "geo/npc/humanoid/humanoid.geo.json");
    private static final String TEXTURE_DIRECTORY = "textures/entities/npc/humanoid/";
    private static final ResourceLocation ANIMATION_RESOURCE = new ResourceLocation(Supersymmetry.MODID,
            "animations/npc/humanoid/humanoid.animation.json");
    private final Map<String, ResourceLocation> textureLocations = new HashMap<>();

    /** Model instance for which {@link #rigProfile} was resolved. */
    private GeoModel rigSourceModel;

    /** Resolved rig profile for {@link #rigSourceModel}. */
    private HumanoidRigProfile rigProfile;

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
     * Returns the texture resource location for the entity's synced texture variant.
     *
     * @param entity the rendered humanoid
     * @return the texture resource location
     */
    @Override
    public ResourceLocation getTextureLocation(EntityHumanoid entity) {
        return this.textureLocations.computeIfAbsent(entity.getTextureVariant(),
                variant -> new ResourceLocation(Supersymmetry.MODID, TEXTURE_DIRECTORY + variant + ".png"));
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

    /**
     * Loads the geometry and resolves the rig profile whenever the loaded model instance changes.
     *
     * @param location the geometry resource location
     * @return the loaded geometry
     */
    @Override
    public GeoModel getModel(ResourceLocation location) {
        GeoModel model = super.getModel(location);
        if (model != this.rigSourceModel) {
            this.rigSourceModel = model;
            this.rigProfile = HumanoidRigProfile.resolve(model);
            if (!this.rigProfile.isValid()) {
                SusyLog.logger.warn("Humanoid rig validation failed for {}: {}. Using fallback pose.", location,
                        this.rigProfile.getValidationError());
            }
        }
        return model;
    }

    /**
     * Returns the resolved rig profile, ensuring the current model has been loaded and validated.
     *
     * @param entity the rendered humanoid
     * @return the resolved rig profile
     */
    public HumanoidRigProfile getRigProfile(EntityHumanoid entity) {
        if (this.rigProfile == null || this.rigSourceModel == null) {
            this.getModel(this.getModelLocation(entity));
        }
        return this.rigProfile;
    }
}
