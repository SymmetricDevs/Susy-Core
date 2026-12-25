package supersymmetry.client.renderer.handler.entity;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;

import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;
import supersymmetry.SusyConfig;
import supersymmetry.common.entities.humanoid.EntityHumanoid;

/**
 * GeckoLib renderer for {@link EntityHumanoid}.
 * Applies the shared base scale multiplied by the entity's per-entity scale and selects the pose layer after GeckoLib
 * animations have run.
 */
public class HumanoidRenderer extends GeoEntityRenderer<EntityHumanoid> {

    /** Base scale that maps the 32-unit reference model to vanilla player visual size. */
    public static final float BASE_SCALE = 0.9375F;

    /** Shared humanoid model provider used to access the resolved rig profile. */
    private final HumanoidModel humanoidModel;

    /**
     * Creates a new renderer for humanoid NPCs.
     *
     * @param renderManager the render manager
     */
    public HumanoidRenderer(RenderManager renderManager) {
        super(renderManager, new HumanoidModel());
        this.humanoidModel = (HumanoidModel) this.modelProvider;
    }

    /**
     * Applies the shared base scale multiplied by the entity's render scale before the model is drawn.
     *
     * @param animatable   the rendered humanoid
     * @param partialTicks the render partial tick time
     * @param red          the red color channel
     * @param green        the green color channel
     * @param blue         the blue color channel
     * @param alpha        the alpha channel
     */
    @Override
    public void renderEarly(EntityHumanoid animatable, float partialTicks, float red, float green, float blue,
                            float alpha) {
        float scale = BASE_SCALE * animatable.getEntityScale();
        GlStateManager.scale(scale, scale, scale);
    }

    /**
     * Applies the selected humanoid pose after GeckoLib animations have been evaluated.
     *
     * @param animatable   the rendered humanoid
     * @param partialTicks the render partial tick time
     * @param red          the red color channel
     * @param green        the green color channel
     * @param blue         the blue color channel
     * @param alpha        the alpha channel
     */
    @Override
    public void renderLate(EntityHumanoid animatable, float partialTicks, float red, float green, float blue,
                           float alpha) {
        HumanoidRigProfile rig = this.humanoidModel.getRigProfile(animatable);
        if (!rig.isValid()) {
            HumanoidFallbackPose.apply(rig, animatable, partialTicks);
            return;
        }
        switch (SusyConfig.humanoidAnimationMode) {
            case FALLBACK:
                HumanoidFallbackPose.apply(rig, animatable, partialTicks);
                break;
            case HYBRID:
                // Procedural locomotion is implemented in a later step; keep the fallback pose active in the meantime.
                HumanoidFallbackPose.apply(rig, animatable, partialTicks);
                break;
            case AUTHORED_ONLY:
            default:
                break;
        }
    }
}
