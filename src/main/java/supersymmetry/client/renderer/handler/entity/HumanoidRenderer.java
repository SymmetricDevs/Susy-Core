package supersymmetry.client.renderer.handler.entity;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;

import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;
import supersymmetry.common.entities.humanoid.EntityHumanoid;

/**
 * GeckoLib renderer for {@link EntityHumanoid}.
 */
public class HumanoidRenderer extends GeoEntityRenderer<EntityHumanoid> {

    /** Base scale that maps the 32-unit reference model to vanilla player visual size. */
    public static final float BASE_SCALE = 0.9375F;

    /**
     * Creates a new renderer for humanoid NPCs.
     *
     * @param renderManager the render manager
     */
    public HumanoidRenderer(RenderManager renderManager) {
        super(renderManager, new HumanoidModel());
    }

    /**
     * Applies the shared humanoid base scale before the model is drawn.
     *
     * @param animatable   the rendered humanoid
     * @param ticks        the render ticks
     * @param red          the red color channel
     * @param green        the green color channel
     * @param blue         the blue color channel
     * @param partialTicks the partial tick time
     */
    @Override
    public void renderEarly(EntityHumanoid animatable, float ticks, float red, float green, float blue,
                            float partialTicks) {
        GlStateManager.scale(BASE_SCALE, BASE_SCALE, BASE_SCALE);
    }
}
