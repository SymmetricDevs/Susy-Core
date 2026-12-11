package supersymmetry.client.renderer.gun;

import static supersymmetry.common.item.behavior.SuSyGunBehavior.IRON_SIGHT_ZOOM;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import javax.vecmath.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import org.lwjgl.opengl.GL11;

import gregtech.api.GregTechAPI;
import gregtech.client.utils.RenderUtil;
import supersymmetry.Supersymmetry;
import supersymmetry.api.guns.attachment.AttachmentStats;
import supersymmetry.api.input.SuSyKeyBind;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.item.behavior.SuSyGunBehavior;
import supersymmetry.common.network.CPacketGunInput;

@Mod.EventBusSubscriber(modid = Supersymmetry.MODID, value = Side.CLIENT)
public final class GunClientHandler {

    private static InputState lastState = null;

    private static float aimProgress = 0f;
    private static float lastAimProgress = 0f;
    private static float aimZoom = IRON_SIGHT_ZOOM;
    // below this the projection breaks
    private static final float MIN_FOV = 1f;
    private static final double MAX_LASER_RANGE = 64.0D;
    private static final double MAX_LASER_VIEW_DIST_SQ = (MAX_LASER_RANGE * 2.0D) * (MAX_LASER_RANGE * 2.0D);

    private static final GunAnimationPlayer animation = new GunAnimationPlayer();
    private static final Map<UUID, CachedLaserHit> remoteLaserCache = new HashMap<>();

    private static int pendingZoomDelta = 0;

    // the gun that was held on the previous tick, so a switch can start the draw animation immediately
    private static EnumHand lastGunHand;
    private static int lastGunSlot = Integer.MIN_VALUE;
    private static Item lastGunItem;
    private static int lastGunMeta;

    private GunClientHandler() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;

        if (player == null || mc.world == null) {
            lastState = null;
            resetAim();
            animation.reset();
            forgetHeldGun();
            remoteLaserCache.clear();
            pendingZoomDelta = 0;
            return;
        }

        updateRemoteLaserCache(mc);

        boolean unloadPressed = SuSyKeyBind.UNLOAD_GUN.isPressed();
        boolean reloadPressed = SuSyKeyBind.RELOAD_GUN.isPressed();
        boolean cyclePressed = SuSyKeyBind.CYCLE_FIRE_MODE.isPressed();
        boolean attachmentsPressed = SuSyKeyBind.OPEN_ATTACHMENTS.isPressed();
        boolean zoomCyclePressed = SuSyKeyBind.CYCLE_ZOOM.isPressed();
        boolean underbarrelPressed = SuSyKeyBind.FIRE_UNDERBARREL.isPressed();

        EnumHand hand = findGunHand(player);

        if (hand == null) {
            releaseIfNeeded();
            resetAim();
            animation.reset();
            forgetHeldGun();
            pendingZoomDelta = 0;
            return;
        }

        startEquipIfSwitched(player, hand);

        boolean inputAllowed = mc.currentScreen == null;
        boolean trigger = inputAllowed && mc.gameSettings.keyBindAttack.isKeyDown();
        // the gun is unusable while it is being drawn, and it cannot be aimed either
        boolean equipping = animation.isPlaying(GunAnimation.GunAnimationNames.EQUIP);
        boolean reloading = animation.isPlaying(GunAnimation.GunAnimationNames.RELOAD);
        // right click aims, and the gun takes its aim time to get all the way to the sight view node
        boolean aim = inputAllowed && !equipping && !reloading &&
                (mc.gameSettings.keyBindUseItem.isKeyDown() || SuSyKeyBind.AIM.isKeyDown());
        boolean unload = inputAllowed && unloadPressed;
        boolean reload = inputAllowed && reloadPressed;
        boolean cycleMode = inputAllowed && cyclePressed;
        boolean openAttachments = inputAllowed && attachmentsPressed;
        boolean fireUnderbarrel = inputAllowed && !equipping && !reloading && underbarrelPressed;
        int zoomDelta = CPacketGunInput.ZOOM_NONE;
        if (inputAllowed && !equipping) {
            if (pendingZoomDelta != 0) {
                zoomDelta = pendingZoomDelta > 0 ? CPacketGunInput.ZOOM_IN : CPacketGunInput.ZOOM_OUT;
            } else if (zoomCyclePressed) {
                zoomDelta = CPacketGunInput.ZOOM_CYCLE;
            }
        }
        pendingZoomDelta = 0;
        if (openAttachments) {
            trigger = false;
            aim = false;
            fireUnderbarrel = false;
            zoomDelta = CPacketGunInput.ZOOM_NONE;
        }

        InputState current = new InputState(trigger, aim, unload, hand);
        boolean pulse = reload || cycleMode || unload || openAttachments || fireUnderbarrel ||
                zoomDelta != CPacketGunInput.ZOOM_NONE;

        if (pulse || !current.equals(lastState)) {
            GregTechAPI.networkHandler.sendToServer(new CPacketGunInput(
                    trigger, aim, reload, cycleMode, unload, hand, openAttachments, zoomDelta, fireUnderbarrel));
            lastState = current;
        }

        ItemStack heldGun = player.getHeldItem(hand);
        updateAim(player, heldGun, aim);
        animation.update(heldGun);
    }

    private static void updateAim(EntityPlayerSP player, ItemStack stack, boolean aiming) {
        lastAimProgress = aimProgress;

        SuSyGunBehavior gun = SuSyMetaItems.getGunBehaviour(stack);
        AttachmentStats stats = gun == null ? null : gun.getStats(stack, SuSyGunBehavior.isBraced(player));
        double aimTicks = stats == null ? 0 : stats.getAimTime();
        aimZoom = stats == null ? IRON_SIGHT_ZOOM : stats.getZoom();
        float step = aimTicks > 0 ? (float) (1.0 / aimTicks) : 1f;

        if (aiming) {
            aimProgress = Math.min(1f, aimProgress + step);
        } else {
            aimProgress = Math.max(0f, aimProgress - step);
        }
    }

    private static void resetAim() {
        aimProgress = 0f;
        lastAimProgress = 0f;
        aimZoom = IRON_SIGHT_ZOOM;
    }

    // start the equip animation as soon as the client sees the switch (if it was triggered by the server,
    // there would be a 1-2 tick delay where the default model would be visible)
    private static void startEquipIfSwitched(EntityPlayerSP player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        int slot = hand == EnumHand.MAIN_HAND ? player.inventory.currentItem : -1;
        boolean sameGun = lastGunHand == hand && lastGunSlot == slot &&
                lastGunItem == stack.getItem() && lastGunMeta == stack.getMetadata();
        if (sameGun) {
            return;
        }

        lastGunHand = hand;
        lastGunSlot = slot;
        lastGunItem = stack.getItem();
        lastGunMeta = stack.getMetadata();

        if (GunItemStackRenderer.animationLength(stack, GunAnimation.GunAnimationNames.EQUIP) > 0f) {
            playAnimation(GunAnimation.GunAnimationNames.EQUIP);
        }
    }

    private static void forgetHeldGun() {
        lastGunHand = null;
        lastGunSlot = Integer.MIN_VALUE;
        lastGunItem = null;
        lastGunMeta = 0;
    }

    // magazineSize is used to determine which magazine to insert
    public static void playAnimation(String name, int magazineSize) {
        if (GunAnimation.GunAnimationNames.EQUIP.equals(name) && animation.isPlaying(name)) {
            return;
        }
        animation.play(name, magazineSize);
        if (GunAnimation.GunAnimationNames.EQUIP.equals(name)) {
            // the gun has just been drawn: drop the aim immediately instead of sliding back out of the sights
            resetAim();
        }
    }

    public static void playAnimation(String name) {
        playAnimation(name, 0);
    }

    public static void stopAnimation(String name) {
        animation.stop(name);
    }

    public static void onGunFired() {
        playAnimation(GunAnimation.GunAnimationNames.FIRE);
    }

    private static float renderAimProgress(float partialTicks) {
        return MathHelper.clamp(lastAimProgress + (aimProgress - lastAimProgress) * partialTicks, 0f, 1f);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderSpecificHandEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null)
            return;

        ItemStack stack = event.getItemStack();

        if (event.getHand() == EnumHand.OFF_HAND) {
            // both arms are already drawn above when the offhand is empty, so vanilla's pass must not draw one too
            if (stack.isEmpty() && SuSyMetaItems.getGunBehaviour(mc.player.getHeldItemMainhand()) != null)
                event.setCanceled(true);
            return;
        }

        if (SuSyMetaItems.getGunBehaviour(stack) == null || mc.player.isInvisible())
            return;

        // without the view bones the gun cannot be placed from the model, so let vanilla draw it
        if (!GunItemStackRenderer.hasViewNodes(stack))
            return;

        // the gun places itself from its view node bones, which vanilla's hand transforms would fight with
        event.setCanceled(true);

        EnumHandSide primary = mc.player.getPrimaryHand();
        float partialTicks = event.getPartialTicks();
        float aim = renderAimProgress(partialTicks);
        String clip = animation.getClip();
        float clipTicks = animation.renderTicks(partialTicks);

        GunItemStackRenderer.renderFirstPerson(stack, primary, partialTicks, aim, clip, clipTicks,
                animation.pendingMagazine());

        // The vanilla arm chain is replaced by the ones the model holds, so both arms are drawn with the gun.
        renderArm(mc, event, primary, aim, clip, clipTicks);
        if (mc.player.getHeldItemOffhand().isEmpty()) {
            renderArm(mc, event, primary.opposite(), aim, clip, clipTicks);
        }
    }

    // draw the arm exactly where it is in blockbench relative to the gun
    private static void renderArm(Minecraft mc, RenderSpecificHandEvent event,
                                  EnumHandSide side, float aim, String clip, float clipTicks) {
        Matrix4f transform = GunItemStackRenderer.firstPersonArmTransform(event.getItemStack(), side, aim, clip,
                clipTicks);
        if (transform == null)
            return;

        // renderArmFirstPerson applies its own transforms without pushing, so the matrix has to be restored here or
        // the next arm would inherit this one's transforms
        GlStateManager.pushMatrix();
        GunItemStackRenderer.multMatrix(transform);
        mc.getItemRenderer().renderArmFirstPerson(0f, 0f, side);
        GlStateManager.popMatrix();
    }

    @SubscribeEvent
    public static void onMouseInput(MouseEvent event) {
        if (event.getDwheel() == 0) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.player == null || aimProgress <= 0f) {
            return;
        }
        EnumHand hand = findGunHand(mc.player);
        if (hand == null) {
            return;
        }
        ItemStack stack = mc.player.getHeldItem(hand);
        SuSyGunBehavior gun = SuSyMetaItems.getGunBehaviour(stack);
        if (gun != null && gun.hasVariableZoom(stack)) {
            pendingZoomDelta += event.getDwheel() > 0 ? 1 : -1;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGameOverlayEvent.Pre event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.CROSSHAIRS)
            return;

        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player == null)
            return;
        EnumHand hand = findGunHand(player);
        if (hand == null)
            return;

        if (aimProgress > 0f || hasLaserSight(player.getHeldItem(hand))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (isGun(stack)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        ItemStack stack = event.getItemStack();
        if (isGun(stack)) {
            event.getEntityPlayer().resetCooldown();
        }
    }

    @SubscribeEvent
    public static void onFOVModifier(EntityViewRenderEvent.FOVModifier event) {
        float progress = renderAimProgress((float) event.getRenderPartialTicks());
        float zoom = 1f + (aimZoom - 1f) * progress;
        event.setFOV((float) Math.max(event.getFOV() / zoom, MIN_FOV));
    }

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) {
            return;
        }

        Entity viewer = mc.getRenderViewEntity() != null ? mc.getRenderViewEntity() : mc.player;
        float pt = event.getPartialTicks();
        Vec3d cam = interpolatedPosition(viewer, 0.0D, pt);

        if (!mc.player.isDead && !mc.player.isSpectator() && !mc.player.isInvisible() &&
                mc.player.getDistanceSq(viewer) <= MAX_LASER_VIEW_DIST_SQ &&
                !animation.isPlaying(GunAnimation.GunAnimationNames.EQUIP) &&
                !animation.isPlaying(GunAnimation.GunAnimationNames.RELOAD)) {
            EnumHand hand = findGunHand(mc.player);
            if (hand != null && hasLaserSight(mc.player.getHeldItem(hand))) {
                boolean localAiming = lastState != null && lastState.aim;
                Vec3d base = interpolatedPosition(mc.player, 0.0D, pt);
                float yaw = mc.player.prevRotationYaw + (mc.player.rotationYaw - mc.player.prevRotationYaw) * pt;
                Vec3d start = SuSyGunBehavior.fireOrigin(mc.player, hand, localAiming, base.x, base.y, base.z, yaw);
                Vec3d look = mc.player.getLook(pt);
                RayTraceResult hit = traceLaserHit(mc.world, mc.player, start, look);
                if (hit != null && hit.hitVec != null) {
                    renderLaserDot(mc, hit, look, start.distanceTo(hit.hitVec), cam);
                }
            }
        }

        for (CachedLaserHit cached : remoteLaserCache.values()) {
            renderLaserDot(mc, cached.hit, cached.look, cached.dist, cam);
        }
    }

    private static void updateRemoteLaserCache(Minecraft mc) {
        remoteLaserCache.clear();
        Entity viewer = mc.getRenderViewEntity() != null ? mc.getRenderViewEntity() : mc.player;
        if (viewer == null || mc.world == null) {
            return;
        }

        for (EntityPlayer other : mc.world.playerEntities) {
            if (other == null || other == mc.player || other.isDead || other.isSpectator() || other.isInvisible()) {
                continue;
            }
            if (other.getDistanceSq(viewer) > MAX_LASER_VIEW_DIST_SQ) {
                continue;
            }
            EnumHand otherHand = findGunHand(other);
            if (otherHand == null || !hasLaserSight(other.getHeldItem(otherHand))) {
                continue;
            }

            Vec3d start = SuSyGunBehavior.fireOrigin(other, otherHand, false);
            Vec3d look = other.getLook(1.0F);
            RayTraceResult hit = traceLaserHit(mc.world, other, start, look);
            if (hit != null && hit.hitVec != null) {
                remoteLaserCache.put(other.getUniqueID(),
                        new CachedLaserHit(hit, look, start.distanceTo(hit.hitVec)));
            }
        }
    }

    // matches GridOverlayRenderer / RenderGlobalMixin tick interpolation
    private static Vec3d interpolatedPosition(Entity entity, double yOffset, float partialTicks) {
        return new Vec3d(
                entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks,
                entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks + yOffset,
                entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks);
    }

    private static boolean hasLaserSight(ItemStack gunStack) {
        SuSyGunBehavior gun = SuSyMetaItems.getGunBehaviour(gunStack);
        return gun != null && gun.hasLaserEmitter(gunStack);
    }

    private static RayTraceResult traceLaserHit(World world, EntityPlayer shooter, Vec3d start, Vec3d look) {
        Vec3d end = start.add(look.x * MAX_LASER_RANGE, look.y * MAX_LASER_RANGE, look.z * MAX_LASER_RANGE);
        RayTraceResult blockHit = world.rayTraceBlocks(start, end, false, true, false);
        RayTraceResult bestHit = (blockHit != null && blockHit.typeOfHit == RayTraceResult.Type.BLOCK) ? blockHit :
                null;
        Vec3d hitEnd = bestHit != null ? bestHit.hitVec : end;
        double closestDistSq = bestHit != null ? start.squareDistanceTo(hitEnd) : MAX_LASER_RANGE * MAX_LASER_RANGE;

        Entity riding = shooter.getRidingEntity();
        AxisAlignedBB searchBox = new AxisAlignedBB(start, hitEnd).grow(1.0D);
        List<Entity> candidates = world.getEntitiesInAABBexcluding(shooter, searchBox,
                e -> e != null && e != riding && e.canBeCollidedWith() &&
                        !(e instanceof EntityPlayer ep && ep.isSpectator()));

        for (Entity entity : candidates) {
            AxisAlignedBB aabb = entity.getEntityBoundingBox().grow(entity.getCollisionBorderSize());
            if (aabb.contains(start)) {
                return new RayTraceResult(entity, start);
            }
            RayTraceResult intercept = aabb.calculateIntercept(start, hitEnd);
            if (intercept != null) {
                double distSq = start.squareDistanceTo(intercept.hitVec);
                if (distSq < closestDistSq) {
                    closestDistSq = distSq;
                    bestHit = new RayTraceResult(entity, intercept.hitVec);
                }
            }
        }
        return bestHit;
    }

    private static void renderLaserDot(Minecraft mc, RayTraceResult hit, Vec3d look, double dist, Vec3d cam) {
        boolean blockHit = hit.typeOfHit == RayTraceResult.Type.BLOCK && hit.sideHit != null;
        // slight offset along the surface normal or back along the ray keeps the quad off the surface
        double hx = blockHit ? hit.hitVec.x + hit.sideHit.getXOffset() * 0.003D : hit.hitVec.x - look.x * 0.02D;
        double hy = blockHit ? hit.hitVec.y + hit.sideHit.getYOffset() * 0.003D : hit.hitVec.y - look.y * 0.02D;
        double hz = blockHit ? hit.hitVec.z + hit.sideHit.getZOffset() * 0.003D : hit.hitVec.z - look.z * 0.02D;

        RenderUtil.useLightMap(240f, 240f, () -> {
            GlStateManager.pushMatrix();
            GlStateManager.translate(hx - cam.x, hy - cam.y, hz - cam.z);

            if (blockHit) {
                switch (hit.sideHit) {
                    case NORTH -> GlStateManager.rotate(180f, 0f, 1f, 0f);
                    case EAST -> GlStateManager.rotate(90f, 0f, 1f, 0f);
                    case WEST -> GlStateManager.rotate(-90f, 0f, 1f, 0f);
                    case UP -> GlStateManager.rotate(-90f, 1f, 0f, 0f);
                    case DOWN -> GlStateManager.rotate(90f, 1f, 0f, 0f);
                    case SOUTH -> {}
                }
            } else {
                RenderManager rm = mc.getRenderManager();
                GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
                GlStateManager.rotate(
                        (rm.options != null && rm.options.thirdPersonView == 2 ? -1.0F : 1.0F) * rm.playerViewX,
                        1.0F, 0.0F, 0.0F);
            }

            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(-2.0F, -10.0F);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

            float scale = 1.0f + (float) Math.min(dist, MAX_LASER_RANGE) * 0.03f;
            float outer = 0.038f * scale;
            float core = 0.016f * scale;

            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.setTranslation(0.0D, 0.0D, 0.0D);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            drawCenteredQuad(buffer, outer, 0.15f, 1.0f, 0.25f, 0.42f);
            drawCenteredQuad(buffer, core, 0.75f, 1.0f, 0.80f, 0.95f);
            tessellator.draw();

            GlStateManager.doPolygonOffset(0.0F, 0.0F);
            GlStateManager.disablePolygonOffset();
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
        });
    }

    private static void drawCenteredQuad(BufferBuilder buf, float half, float r, float g, float b, float a) {
        buf.pos(-half, -half, 0.0D).color(r, g, b, a).endVertex();
        buf.pos(half, -half, 0.0D).color(r, g, b, a).endVertex();
        buf.pos(half, half, 0.0D).color(r, g, b, a).endVertex();
        buf.pos(-half, half, 0.0D).color(r, g, b, a).endVertex();
    }

    private static void releaseIfNeeded() {
        if (lastState == null)
            return;
        GregTechAPI.networkHandler.sendToServer(
                new CPacketGunInput(false, false, false, false, false, lastState.hand, false));
        lastState = null;
    }

    public static boolean isHoldingGun(EntityPlayer player) {
        return player != null &&
                (isGun(player.getHeldItem(EnumHand.MAIN_HAND)) || isGun(player.getHeldItem(EnumHand.OFF_HAND)));
    }

    private static EnumHand findGunHand(EntityPlayer player) {
        if (isGun(player.getHeldItem(EnumHand.MAIN_HAND)))
            return EnumHand.MAIN_HAND;
        if (isGun(player.getHeldItem(EnumHand.OFF_HAND)))
            return EnumHand.OFF_HAND;
        return null;
    }

    public static boolean isGun(ItemStack stack) {
        return stack != null && !stack.isEmpty() && SuSyMetaItems.getGunBehaviour(stack) != null;
    }

    private static final class InputState {

        private final boolean trigger;
        private final boolean aim;
        private final boolean unload;
        private final EnumHand hand;

        private InputState(boolean trigger, boolean aim, boolean unload, EnumHand hand) {
            this.trigger = trigger;
            this.aim = aim;
            this.hand = hand;
            this.unload = unload;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o)
                return true;
            if (!(o instanceof InputState other))
                return false;

            return trigger == other.trigger && aim == other.aim && hand == other.hand && unload == other.unload;
        }

        @Override
        public int hashCode() {
            return Objects.hash(trigger, aim, unload, hand);
        }
    }

    private static final class CachedLaserHit {

        private final RayTraceResult hit;
        private final Vec3d look;
        private final double dist;

        private CachedLaserHit(RayTraceResult hit, Vec3d look, double dist) {
            this.hit = hit;
            this.look = look;
            this.dist = dist;
        }
    }
}
