package supersymmetry.client.renderer.gun;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Map;
import java.util.Set;

import javax.vecmath.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;
import org.lwjgl.util.glu.Project;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.UITexture;

import dev.tianmi.sussypatches.api.mui2.factory.MetaItemGuiFactory;
import gregtech.client.utils.RenderBufferHelper;
import gregtech.client.utils.RenderUtil;
import supersymmetry.api.gui.SusyGuiTextures;
import supersymmetry.api.guns.attachment.AttachmentSlot;
import supersymmetry.api.metatileentity.Mui2Utils;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.item.behavior.SuSyAttachmentBehaviour;
import supersymmetry.common.item.behavior.SuSyAttachmentData;
import supersymmetry.common.item.behavior.SuSyAttachmentUI;
import supersymmetry.common.item.behavior.SuSyGunBehavior;

@SideOnly(Side.CLIENT)
public final class GunAttachmentViewportRenderer {

    private static final int BG_COLOR = 0xFF141414;
    private static final int BORDER_COLOR = 0xFF3A3A3A;
    private static final float NODE_MARGIN = 8f;

    private static final IntBuffer SAVED_VIEWPORT = BufferUtils.createIntBuffer(16);
    private static final FloatBuffer MODELVIEW_BUF = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer PROJECTION_BUF = BufferUtils.createFloatBuffer(16);
    private static final IntBuffer LOGICAL_VIEWPORT = BufferUtils.createIntBuffer(16);
    private static final FloatBuffer PROJECT_OUT = BufferUtils.createFloatBuffer(3);

    private static final AttachmentSlot[] ATTACHMENT_SLOTS = AttachmentSlot.values();
    private static final Vector3f CENTER_SCRATCH = new Vector3f();
    private static final Vector3f SIZE_SCRATCH = new Vector3f();
    private static final Vector3f ANCHOR_SCRATCH = new Vector3f();

    private static Item lastGunItem;
    private static int lastGunMeta;
    private static boolean lastHasGeo;
    private static int lastChangeableMask;
    private static float lastYaw;
    private static float lastPitch;
    private static float lastZoom;
    private static float lastPanX;
    private static float lastPanY;
    private static int lastWidth;
    private static int lastHeight;

    private GunAttachmentViewportRenderer() {}

    static void invalidateProjectionCache() {
        lastGunItem = null;
    }

    static void preloadUiResources(IResourceManager resourceManager, TextureManager textureManager) {
        // Touch ModularUI2 / SussyPatches / attachment UI classes so their static initializers run during loading
        Object ignoredFactory = MetaItemGuiFactory.INSTANCE;
        Class<?> ignoredUi = SuSyAttachmentUI.class;
        Class<?> ignoredUtils = Mui2Utils.class;
        if (ignoredFactory == null || ignoredUi == null || ignoredUtils == null) {
            return;
        }
        UITexture[] uiTextures = {
                GuiTextures.MC_BACKGROUND,
                GuiTextures.BUTTON_CLEAN,
                GuiTextures.MC_BUTTON_HOVERED,
                GuiTextures.REVERSE,
                GuiTextures.GRAPH,
                GuiTextures.CHECK_BOX_EMPTY,
                GuiTextures.CHECK_BOX_FULL,
                SusyGuiTextures.SLOT,
                SusyGuiTextures.BACKGROUND_POPUP
        };
        for (UITexture uiTexture : uiTextures) {
            if (uiTexture != null && uiTexture.location != null &&
                    uiResourceExists(resourceManager, uiTexture.location)) {
                textureManager.bindTexture(uiTexture.location);
            }
        }
    }

    private static boolean uiResourceExists(IResourceManager manager, ResourceLocation location) {
        try (IResource ignored = manager.getResource(location)) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static void renderViewport(ItemStack gun, Set<AttachmentSlot> changeable, AttachmentSlot selectedSlot,
                                      AttachmentSlot hoveredSlot, float yaw, float pitch, float zoom, float panX,
                                      float panY, int width, int height, float partialTicks,
                                      Map<AttachmentSlot, float[]> outNodes) {
        if (width <= 2 || height <= 2) {
            outNodes.clear();
            lastGunItem = null;
            return;
        }

        GuiDraw.drawRect(0, 0, width, height, BG_COLOR);
        GuiDraw.drawOutline(0, 0, width, height, BORDER_COLOR);

        Minecraft mc = Minecraft.getMinecraft();
        if (gun == null || gun.isEmpty()) {
            outNodes.clear();
            lastGunItem = null;
            return;
        }

        // transform widget-local (0,0) through the active ModularUI modelview matrix to get exact screen GUI coords
        MODELVIEW_BUF.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODELVIEW_BUF);
        int guiX = Math.round(MODELVIEW_BUF.get(12));
        int guiY = Math.round(MODELVIEW_BUF.get(13));

        ScaledResolution sr = new ScaledResolution(mc);
        double scaleX = (double) mc.displayWidth / sr.getScaledWidth_double();
        double scaleY = (double) mc.displayHeight / sr.getScaledHeight_double();

        int vpX = (int) Math.round(guiX * scaleX);
        int vpW = Math.max(1, (int) Math.round(width * scaleX));
        int vpH = Math.max(1, (int) Math.round(height * scaleY));
        int vpY = mc.displayHeight - (int) Math.round((guiY + height) * scaleY);

        SAVED_VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, SAVED_VIEWPORT);

        RenderUtil.useScissor(guiX, guiY, width, height, () -> RenderUtil.useLightMap(240f, 240f, () -> {
            GL11.glViewport(vpX, vpY, vpW, vpH);
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
            GlStateManager.disableBlend();
            GlStateManager.depthMask(true);
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.enableRescaleNormal();

            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            Project.gluPerspective(30f, (float) width / Math.max(1, height), 0.05f, 100f);

            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();

            RenderHelper.enableGUIStandardItemLighting();
            GlStateManager.color(1f, 1f, 1f, 1f);

            boolean hasGeo = GunItemStackRenderer.hasGeoModel(gun);
            GunItemStackRenderer.getViewportBounds(gun, CENTER_SCRATCH, SIZE_SCRATCH);
            float maxSpan = Math.max(SIZE_SCRATCH.z, Math.max(SIZE_SCRATCH.y * 1.5f, SIZE_SCRATCH.x));
            float cameraDistance = Math.max(1.8f, maxSpan * 1.85f);

            GlStateManager.translate(panX, panY, -cameraDistance / Math.max(0.2f, zoom));
            GlStateManager.rotate(pitch, 1f, 0f, 0f);
            GlStateManager.rotate(yaw, 0f, 1f, 0f);
            GlStateManager.translate(-CENTER_SCRATCH.x, -CENTER_SCRATCH.y, -CENTER_SCRATCH.z);

            int changeableMask = slotMask(changeable);
            boolean needsProject = outNodes.isEmpty() ||
                    gun.getItem() != lastGunItem ||
                    gun.getMetadata() != lastGunMeta ||
                    hasGeo != lastHasGeo ||
                    changeableMask != lastChangeableMask ||
                    yaw != lastYaw ||
                    pitch != lastPitch ||
                    zoom != lastZoom ||
                    panX != lastPanX ||
                    panY != lastPanY ||
                    width != lastWidth ||
                    height != lastHeight;
            if (needsProject) {
                projectAnchors(gun, changeable, width, height, outNodes);
                lastGunItem = gun.getItem();
                lastGunMeta = gun.getMetadata();
                lastHasGeo = hasGeo;
                lastChangeableMask = changeableMask;
                lastYaw = yaw;
                lastPitch = pitch;
                lastZoom = zoom;
                lastPanX = panX;
                lastPanY = panY;
                lastWidth = width;
                lastHeight = height;
            }

            if (hasGeo) {
                GunItemStackRenderer.renderInGuiViewport(gun, partialTicks);
            } else {
                IBakedModel baked = mc.getRenderItem().getItemModelWithOverrides(gun, null, mc.player);
                if (baked != null && !baked.isBuiltInRenderer()) {
                    GlStateManager.pushMatrix();
                    GlStateManager.rotate(90f, 0f, 1f, 0f);
                    GlStateManager.scale(1.1f, 1.1f, 1.1f);
                    GlStateManager.enableTexture2D();
                    mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
                    mc.getRenderItem().renderItem(gun, ItemCameraTransforms.TransformType.FIXED);
                    GlStateManager.popMatrix();
                } else {
                    renderFallbackGunSilhouette();
                }
                GunItemStackRenderer.renderFallbackAttachments(gun, partialTicks);
            }

            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);

            GL11.glViewport(SAVED_VIEWPORT.get(0), SAVED_VIEWPORT.get(1), SAVED_VIEWPORT.get(2),
                    SAVED_VIEWPORT.get(3));
        }));

        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableDepth();
        GlStateManager.disableRescaleNormal();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);

        drawSlotNodes(gun, outNodes, selectedSlot, hoveredSlot);
    }

    private static int slotMask(Set<AttachmentSlot> slots) {
        int mask = 0;
        for (AttachmentSlot slot : slots) {
            mask |= 1 << slot.ordinal();
        }
        return mask;
    }

    private static void projectAnchors(ItemStack gun, Set<AttachmentSlot> changeable, int width, int height,
                                       Map<AttachmentSlot, float[]> outNodes) {
        MODELVIEW_BUF.clear();
        PROJECTION_BUF.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODELVIEW_BUF);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION_BUF);
        LOGICAL_VIEWPORT.clear();
        LOGICAL_VIEWPORT.put(0).put(0).put(width).put(height).flip();

        for (AttachmentSlot slot : ATTACHMENT_SLOTS) {
            if (!changeable.contains(slot)) {
                outNodes.remove(slot);
                continue;
            }
            GunItemStackRenderer.getSlotAnchorModelSpace(gun, slot, ANCHOR_SCRATCH);
            PROJECT_OUT.clear();
            if (GLU.gluProject(ANCHOR_SCRATCH.x, ANCHOR_SCRATCH.y, ANCHOR_SCRATCH.z, MODELVIEW_BUF, PROJECTION_BUF,
                    LOGICAL_VIEWPORT, PROJECT_OUT)) {
                float wx = MathHelper.clamp(PROJECT_OUT.get(0), NODE_MARGIN, width - NODE_MARGIN);
                float wy = MathHelper.clamp(height - PROJECT_OUT.get(1), NODE_MARGIN, height - NODE_MARGIN);
                float[] coords = outNodes.computeIfAbsent(slot, k -> new float[3]);
                coords[0] = wx;
                coords[1] = wy;
                coords[2] = PROJECT_OUT.get(2);
            } else {
                outNodes.remove(slot);
            }
        }
    }

    private static void renderFallbackGunSilhouette() {
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.setTranslation(0.0D, 0.0D, 0.0D);
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        // stylized receiver, barrel, stock, and grip boxes along +Z when no GeoModel is registered
        RenderBufferHelper.renderCubeFace(buf, -0.05, -0.02, -0.18, 0.05, 0.14, 0.22, 0.28f, 0.30f, 0.33f, 1f, true);
        RenderBufferHelper.renderCubeFace(buf, -0.025, 0.04, 0.22, 0.025, 0.09, 0.45, 0.22f, 0.24f, 0.26f, 1f, true);
        RenderBufferHelper.renderCubeFace(buf, -0.04, -0.03, -0.44, 0.04, 0.10, -0.18, 0.24f, 0.20f, 0.17f, 1f, true);
        RenderBufferHelper.renderCubeFace(buf, -0.035, -0.18, -0.14, 0.035, -0.02, -0.06, 0.20f, 0.18f, 0.16f, 1f,
                true);
        tess.draw();

        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
    }

    private static void drawSlotNodes(ItemStack gun, Map<AttachmentSlot, float[]> nodes,
                                      AttachmentSlot selectedSlot, AttachmentSlot hoveredSlot) {
        if (nodes.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        ItemStack cursor = mc.player != null ? mc.player.inventory.getItemStack() : ItemStack.EMPTY;
        SuSyAttachmentBehaviour cursorAtt = SuSyAttachmentBehaviour.getAttachmentBehaviour(cursor);
        SuSyGunBehavior gunBehavior = SuSyMetaItems.getGunBehaviour(gun);

        for (Map.Entry<AttachmentSlot, float[]> entry : nodes.entrySet()) {
            AttachmentSlot slot = entry.getKey();
            float[] coords = entry.getValue();
            float nx = coords[0];
            float ny = coords[1];
            boolean selected = slot == selectedSlot;
            boolean hovered = slot == hoveredSlot;
            boolean cursorMatches = gunBehavior != null ? gunBehavior.supportsAttachment(slot, cursor) :
                    (cursorAtt != null && cursorAtt.fitsSlot(slot));
            boolean occupied = SuSyAttachmentData.hasAttachment(gun, slot) &&
                    (gunBehavior == null || gunBehavior.hasMountedAttachment(gun, slot));

            float radius = selected ? 6.0f : (hovered || cursorMatches ? 5.2f : 4.4f);
            int color = selected ? 0xFAFFE02E : (cursorMatches ? 0xFA59FF8F : (hovered ? 0xFA45F055 : 0xD840E650));

            GuiDraw.drawCircle(nx - (radius + 0.8f), ny - (radius + 0.8f), (radius + 0.8f) * 2f, 0x73000000, 20);
            drawRingOutline(nx, ny, radius, selected ? 1.8f : 1.5f, color);

            if (selected) {
                GuiDraw.drawRect(nx - 2.8f, ny - 0.5f, 5.6f, 1.0f, color);
                GuiDraw.drawRect(nx - 0.5f, ny - 2.8f, 1.0f, 5.6f, color);
            } else if (occupied) {
                GuiDraw.drawCircle(nx - 1.8f, ny - 1.8f, 3.6f, color, 12);
            }
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private static void drawRingOutline(float cx, float cy, float radius, float lineWidth, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        GL11.glLineWidth(lineWidth);

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.setTranslation(0.0D, 0.0D, 0.0D);
        buf.begin(GL11.GL_LINE_LOOP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < 24; i++) {
            double angle = (Math.PI * 2.0 * i) / 24;
            buf.pos(cx + (float) Math.cos(angle) * radius, cy + (float) Math.sin(angle) * radius, 0)
                    .color(r, g, b, a).endVertex();
        }
        tess.draw();

        GL11.glLineWidth(1.0f);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }
}
