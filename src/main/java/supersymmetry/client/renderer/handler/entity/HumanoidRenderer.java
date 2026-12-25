package supersymmetry.client.renderer.handler.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;
import supersymmetry.SusyConfig;
import supersymmetry.common.entities.humanoid.EntityHumanoid;
import supersymmetry.common.entities.humanoid.HumanoidBoneMask;
import supersymmetry.common.entities.humanoid.HumanoidDeathPool;

/**
 * GeckoLib renderer for {@link EntityHumanoid}.
 * Applies the shared base scale multiplied by the entity's per-entity scale and selects the pose layer after GeckoLib
 * animations have run. Vanilla death rotation is suppressed while an authored death clip is active so the authored
 * fall is not tilted twice. Death texture effects are drawn by reusing the already-posed geometry in an extra blended
 * overlay pass.
 */
public class HumanoidRenderer extends GeoEntityRenderer<EntityHumanoid> {

    /** Base scale that maps the 32-unit reference model to vanilla player visual size. */
    public static final float BASE_SCALE = 0.9375F;

    /** Shared humanoid model provider used to access the resolved rig profile. */
    private final HumanoidModel humanoidModel;

    /** Procedural locomotion pose solver used by HYBRID rendering. */
    private final HumanoidLocomotionPose locomotionPose = new HumanoidLocomotionPose();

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
     * Refreshes the per-entity client animation state and suppresses vanilla death tilt when an authored death clip
     * is active. The yaw rotation is kept identical to the base renderer's behavior.
     *
     * @param entityLiving the rendered humanoid
     * @param ageInTicks   the entity age in ticks
     * @param rotationYaw  the interpolated body yaw
     * @param partialTicks the render partial tick time
     */
    @Override
    protected void applyRotations(EntityHumanoid entityLiving, float ageInTicks, float rotationYaw,
                                  float partialTicks) {
        HumanoidAnimationState state = HumanoidAnimationState.get(entityLiving);
        state.updateFromEntity(entityLiving);
        if (state.isDeathActive() && state.hasDeathClip(entityLiving.getDeathPool())) {
            if (!entityLiving.isPlayerSleeping()) {
                GlStateManager.rotate(180.0F - rotationYaw, 0.0F, 1.0F, 0.0F);
            }
            return;
        }
        super.applyRotations(entityLiving, ageInTicks, rotationYaw, partialTicks);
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
     * Bones owned by the active authored death or action clip are excluded from the pose layer so authored
     * transforms are preserved. HYBRID mode uses the procedural locomotion layer unless it is disabled, in which case
     * the vanilla-style fallback pose is used.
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
        HumanoidAnimationState state = HumanoidAnimationState.get(animatable);
        state.updateFromEntity(animatable);
        HumanoidDeathPool deathPool = rig.getDeathPool();
        HumanoidBoneMask ownedMask = state.getOwnedBoneMask(deathPool);
        if (!rig.isValid()) {
            HumanoidFallbackPose.apply(rig, animatable, partialTicks, ownedMask);
            return;
        }
        switch (SusyConfig.humanoidAnimationMode) {
            case FALLBACK:
                HumanoidFallbackPose.apply(rig, animatable, partialTicks, ownedMask);
                break;
            case HYBRID:
                if (SusyConfig.humanoidProceduralLocomotion) {
                    this.locomotionPose.apply(rig, animatable, partialTicks, ownedMask);
                } else {
                    HumanoidFallbackPose.apply(rig, animatable, partialTicks, ownedMask);
                }
                break;
            case AUTHORED_ONLY:
            default:
                break;
        }
    }

    /**
     * Renders the humanoid pose, adding a texture effect overlay pass when one is active.
     * When a death texture effect is active, the pose and scale are resolved once and the same GeckoLib geometry is
     * drawn with the base texture at {@code baseWeight} and the effect texture at {@code effectWeight}. Without an
     * active effect this delegates to the normal single-pass GeckoLib rendering.
     *
     * @param model        the loaded humanoid geometry
     * @param animatable   the rendered humanoid
     * @param partialTicks the render partial tick time
     * @param red          the red color channel
     * @param green        the green color channel
     * @param blue         the blue color channel
     * @param alpha        the alpha channel
     */
    @Override
    public void render(GeoModel model, EntityHumanoid animatable, float partialTicks, float red, float green,
                       float blue, float alpha) {
        HumanoidTextureEffectState effectState = HumanoidTextureEffectState.get(animatable);
        effectState.updateFromEntity(animatable);
        HumanoidTextureEffectPreset effect = effectState.getActivePreset();
        if (effect == null || alpha <= 0.0F) {
            super.render(model, animatable, partialTicks, red, green, blue, alpha);
            return;
        }
        float elapsedTicks = Math.max(0.0F, animatable.deathTime + partialTicks);
        float effectWeight = effect.computeAlpha(elapsedTicks);
        if (effectWeight <= 0.0F) {
            super.render(model, animatable, partialTicks, red, green, blue, alpha);
            return;
        }
        float baseWeight = effect.getMode() == HumanoidTextureEffectMode.CROSSFADE ? 1.0F - effectWeight : 1.0F;

        GlStateManager.disableCull();
        GlStateManager.enableRescaleNormal();
        renderEarly(animatable, partialTicks, red, green, blue, alpha);
        renderLate(animatable, partialTicks, red, green, blue, alpha);
        try {
            renderEffectPasses(model, animatable, red, green, blue, alpha, effect, baseWeight, effectWeight);
            renderAfter(animatable, partialTicks, red, green, blue, alpha);
        } finally {
            GlStateManager.disableRescaleNormal();
            GlStateManager.enableCull();
        }
    }

    /**
     * Draws the base and effect passes of the already-posed model while isolating and restoring GL state.
     *
     * @param model        the loaded humanoid geometry
     * @param animatable   the rendered humanoid
     * @param red          the red color channel
     * @param green        the green color channel
     * @param blue         the blue color channel
     * @param alpha        the alpha channel
     * @param effect       the active texture effect preset
     * @param baseWeight   the base pass alpha multiplier
     * @param effectWeight the effect pass alpha multiplier
     */
    private void renderEffectPasses(GeoModel model, EntityHumanoid animatable, float red, float green, float blue,
                                    float alpha, HumanoidTextureEffectPreset effect, float baseWeight,
                                    float effectWeight) {
        boolean blendEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        int blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        boolean alphaTestEnabled = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean depthEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean polygonOffsetEnabled = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL);
        try {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            GlStateManager.disableAlpha();
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);

            if (baseWeight > 0.0F) {
                Minecraft.getMinecraft().renderEngine.bindTexture(this.getEntityTexture(animatable));
                drawModelPass(model, red, green, blue, alpha * baseWeight);
            }

            Minecraft.getMinecraft().renderEngine.bindTexture(effect.getTexture());
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(-1.0F, -1.0F);
            drawModelPass(model, red, green, blue, alpha * effectWeight);
        } finally {
            GlStateManager.doPolygonOffset(0.0F, 0.0F);
            if (polygonOffsetEnabled) {
                GlStateManager.enablePolygonOffset();
            } else {
                GlStateManager.disablePolygonOffset();
            }
            GlStateManager.depthMask(depthMask);
            GlStateManager.depthFunc(depthFunc);
            if (depthEnabled) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }
            if (alphaTestEnabled) {
                GlStateManager.enableAlpha();
            } else {
                GlStateManager.disableAlpha();
            }
            GlStateManager.tryBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            if (blendEnabled) {
                GlStateManager.enableBlend();
            } else {
                GlStateManager.disableBlend();
            }
            Minecraft.getMinecraft().renderEngine.bindTexture(this.getEntityTexture(animatable));
        }
    }

    /**
     * Draws all top-level bones of the posed model as one tessellated pass.
     *
     * @param model the loaded humanoid geometry
     * @param red   the red color channel
     * @param green the green color channel
     * @param blue  the blue color channel
     * @param alpha the alpha channel
     */
    private void drawModelPass(GeoModel model, float red, float green, float blue, float alpha) {
        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        builder.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        for (GeoBone group : model.topLevelBones) {
            renderRecursively(builder, group, red, green, blue, alpha);
        }
        Tessellator.getInstance().draw();
    }
}
