package supersymmetry.common.item.behavior;

import java.io.IOException;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketSetSlot;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.network.NetworkUtils;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;

import supersymmetry.api.guns.attachment.AttachmentSlot;
import supersymmetry.api.guns.attachment.AttachmentStats;
import supersymmetry.api.metatileentity.Mui2Utils;
import supersymmetry.common.item.SuSyMetaItems;

/**
 * Interactive 3D gun attachment screen: a rotatable/zoomable 3D preview with projected slot nodes above the player's
 * inventory and a dedicated popup window for effective stats.
 */
public final class SuSyAttachmentUI {

    private static final String LANG_KEY = "susy.gui.gun_attachments";
    private static final String STAT_SYNC_KEY = "gun_stat_";
    private static final String ACTION_SYNC_KEY = "gun_attachment_action";
    private static final String STATS_PANEL_KEY = "gun_stats_popup";

    private static final int ROOT_WIDTH = 340;
    private static final int ROOT_HEIGHT = 228;
    private static final int VIEWPORT_FRAME_W = 320;
    private static final int VIEWPORT_FRAME_H = 128;

    @FunctionalInterface
    public interface ViewportRenderer {

        void renderViewport(ItemStack gun, Set<AttachmentSlot> changeable, AttachmentSlot selectedSlot,
                            AttachmentSlot hoveredSlot, float yaw, float pitch, float zoom, float panX, float panY,
                            int width, int height, float partialTicks, Map<AttachmentSlot, float[]> outNodes);
    }

    private static ViewportRenderer viewportRenderer = (gun, changeable, selectedSlot, hoveredSlot, yaw, pitch, zoom,
                                                        panX, panY, width, height, partialTicks, outNodes) -> {};

    public static void setViewportRenderer(ViewportRenderer renderer) {
        viewportRenderer = Objects.requireNonNull(renderer, "renderer");
    }

    private SuSyAttachmentUI() {}

    public static Builder builder(Supplier<ItemStack> gunSupplier, EntityPlayer player,
                                  Function<Boolean, AttachmentStats> statsSupplier, PanelSyncManager syncManager) {
        return new Builder(gunSupplier, player, statsSupplier, syncManager);
    }

    /** Lets the caller decide which slots can be changed. */
    public static final class Builder {

        private final Supplier<ItemStack> gunSupplier;
        private final EntityPlayer player;
        private final Function<Boolean, AttachmentStats> statsSupplier;
        private final PanelSyncManager syncManager;
        private final Set<AttachmentSlot> changeable = EnumSet.allOf(AttachmentSlot.class);
        private BiPredicate<AttachmentSlot, ItemStack> attachmentFilter;
        private boolean previewBraced;

        private Builder(Supplier<ItemStack> gunSupplier, EntityPlayer player,
                        Function<Boolean, AttachmentStats> statsSupplier, PanelSyncManager syncManager) {
            this.gunSupplier = gunSupplier;
            this.player = player;
            this.statsSupplier = statsSupplier;
            this.syncManager = syncManager;
            this.previewBraced = player != null && SuSyGunBehavior.isBraced(player);
        }

        public Builder changeable(Collection<AttachmentSlot> slots) {
            changeable.clear();
            for (AttachmentSlot slot : slots) {
                changeable.add(Objects.requireNonNull(slot, "slot"));
            }
            return this;
        }

        public Builder attachmentFilter(BiPredicate<AttachmentSlot, ItemStack> filter) {
            this.attachmentFilter = filter;
            return this;
        }

        public ModularPanel build() {
            ItemStack initialGun = gunSupplier.get();
            Item expectedItem = initialGun != null && !initialGun.isEmpty() ? initialGun.getItem() : null;
            int expectedMeta = initialGun != null && !initialGun.isEmpty() ? initialGun.getMetadata() : 0;
            SuSyGunBehavior expectedBehavior = initialGun != null && !initialGun.isEmpty() ?
                    SuSyMetaItems.getGunBehaviour(initialGun) : null;
            Predicate<ItemStack> gunValidator = gun -> isValidGun(gun, expectedItem, expectedMeta, expectedBehavior);

            BiPredicate<AttachmentSlot, ItemStack> filter = attachmentFilter != null ?
                    (slot, stack) -> changeable.contains(slot) && attachmentFilter.test(slot, stack) :
                    (slot, stack) -> changeable.contains(slot) && acceptsAttachment(slot, stack);
            AttachmentActionSyncHandler actionSync = new AttachmentActionSyncHandler(gunSupplier, gunValidator, player,
                    changeable, filter);
            syncManager.syncValue(ACTION_SYNC_KEY, actionSync);

            PanelSyncHandler statsPopup = (PanelSyncHandler) syncManager.panel(STATS_PANEL_KEY,
                    (subSyncManager, syncHandler) -> buildStatsPopup(subSyncManager), true);

            GunViewportWidget viewport = new GunViewportWidget(gunSupplier, player, changeable, actionSync)
                    .pos(4, 4).size(VIEWPORT_FRAME_W - 8, VIEWPORT_FRAME_H - 8);

            ModularPanel panel = new ModularPanel("gun_attachments").size(ROOT_WIDTH, ROOT_HEIGHT)
                    .background(IDrawable.EMPTY);

            // top 3D viewport block with camera and stats controls in the top-right corner
            ParentWidget<?> viewportFrame = new ParentWidget<>()
                    .pos((ROOT_WIDTH - VIEWPORT_FRAME_W) / 2, 4)
                    .size(VIEWPORT_FRAME_W, VIEWPORT_FRAME_H)
                    .background(GuiTextures.MC_BACKGROUND)
                    .child(viewport)
                    .child(Flow.column().coverChildren().right(8).top(8).childPadding(3)
                            .child(new ButtonWidget<>().size(16)
                                    .background(GuiTextures.BUTTON_CLEAN)
                                    .hoverBackground(GuiTextures.MC_BUTTON_HOVERED)
                                    .overlay(GuiTextures.REVERSE.asIcon().size(12))
                                    .addTooltipLine(IKey.lang(LANG_KEY + ".reset_view"))
                                    .onMousePressed(b -> {
                                        viewport.resetView();
                                        return true;
                                    }))
                            .child(new ButtonWidget<>().size(16)
                                    .background(GuiTextures.BUTTON_CLEAN)
                                    .hoverBackground(GuiTextures.MC_BUTTON_HOVERED)
                                    .overlay(GuiTextures.GRAPH.asIcon().size(12))
                                    .addTooltipLine(IKey.lang(LANG_KEY + ".stats"))
                                    .onMousePressed(b -> {
                                        if (statsPopup.isPanelOpen()) {
                                            statsPopup.closePanel();
                                        } else {
                                            statsPopup.openPanel();
                                        }
                                        return true;
                                    })));

            // bottom-center player inventory with framed MC background
            ParentWidget<?> inventoryBackground = new ParentWidget<>()
                    .pos((ROOT_WIDTH - 176) / 2, 137)
                    .size(176, 90)
                    .background(GuiTextures.MC_BACKGROUND);

            panel.child(viewportFrame);
            panel.child(inventoryBackground);
            panel.child(SlotGroupWidget.playerInventory(8, true).horizontalCenter());
            return panel;
        }

        @SuppressWarnings("deprecation")
        private ModularPanel buildStatsPopup(PanelSyncManager subSyncManager) {
            BooleanSyncValue bracedSync = new BooleanSyncValue(() -> previewBraced, val -> previewBraced = val);
            subSyncManager.syncValue("gun_stats_braced", bracedSync);

            Flow column = Flow.column().coverChildren().left(8).top(8)
                    .crossAxisAlignment(Alignment.CrossAxis.START).childPadding(3);
            column.child(IKey.lang(LANG_KEY + ".stats").style(TextFormatting.BOLD).asWidget());
            column.child(Flow.row().coverChildren().childPadding(4)
                    .child(new ToggleButton().size(12)
                            .background(false, GuiTextures.CHECK_BOX_EMPTY)
                            .background(true, GuiTextures.CHECK_BOX_FULL)
                            .value(bracedSync))
                    .child(IKey.lang(LANG_KEY + ".braced_preview").asWidget().height(12)
                            .alignment(Alignment.CenterLeft)));
            column.child(statRow(subSyncManager, "damage", s -> format(s.getDamage()), bracedSync));
            column.child(statRow(subSyncManager, "spread", s -> format(s.getSpread()), bracedSync));
            column.child(statRow(subSyncManager, "recoil", s -> format(s.getRecoil()), bracedSync));
            column.child(statRow(subSyncManager, "aim_time", s -> format(s.getAimTime()), bracedSync));
            column.child(statRow(subSyncManager, "zoom", s -> format(s.getZoom()), bracedSync));
            column.child(statRow(subSyncManager, "magazine", s -> Integer.toString(s.getMagazineSize()), bracedSync));
            column.child(statRow(subSyncManager, "reload_time", s -> format(s.getEquipTime()), bracedSync));

            return Mui2Utils.createPopupPanel(STATS_PANEL_KEY, 174, 140).child(column);
        }

        private Flow statRow(PanelSyncManager subSyncManager, String stat, Function<AttachmentStats, String> value,
                             BooleanSyncValue bracedSync) {
            StringSyncValue syncValue = new StringSyncValue(
                    () -> value.apply(statsSupplier.apply(bracedSync.getBoolValue())));
            subSyncManager.syncValue(STAT_SYNC_KEY + stat, syncValue);
            return Flow.row().coverChildren().childPadding(4)
                    .child(IKey.lang(LANG_KEY + ".stat." + stat, () -> new Object[] { syncValue.getStringValue() })
                            .asWidget());
        }

        private static String format(double value) {
            return String.format(Locale.ROOT, "%.2f", value);
        }
    }

    /** Interactive 3D gun preview widget with orbit, pan, zoom, and projected slot nodes. */
    private static final class GunViewportWidget extends Widget<GunViewportWidget> implements Interactable {

        private static final float DEFAULT_YAW = -90f;
        private static final float DEFAULT_PITCH = 8f;
        private static final float DEFAULT_ZOOM = 1.0f;
        private static final float NODE_HIT_RADIUS_SQ = 9f * 9f;

        private final Supplier<ItemStack> gunSupplier;
        private final EntityPlayer player;
        private final Set<AttachmentSlot> changeable;
        private final AttachmentActionSyncHandler actionSync;
        private final Map<AttachmentSlot, float[]> projectedNodes = new EnumMap<>(AttachmentSlot.class);

        private float yaw = DEFAULT_YAW;
        private float pitch = DEFAULT_PITCH;
        private float zoom = DEFAULT_ZOOM;
        private float panX = 0f;
        private float panY = 0f;

        private boolean dragging = false;
        private int dragButton = 0;
        private int lastMouseX;
        private int lastMouseY;

        private RichTooltip nodeTooltip;
        private AttachmentSlot lastTooltipSlot;
        private ItemStack lastTooltipMounted = ItemStack.EMPTY;

        private GunViewportWidget(Supplier<ItemStack> gunSupplier, EntityPlayer player,
                                  Set<AttachmentSlot> changeable, AttachmentActionSyncHandler actionSync) {
            this.gunSupplier = gunSupplier;
            this.player = player;
            this.changeable = changeable;
            this.actionSync = actionSync;

            tooltip(t -> {
                this.nodeTooltip = t;
                t.tooltipBuilder(tooltip -> {
                    if (!isHovering() || lastTooltipSlot == null) return;
                    tooltip.addLine(IKey.lang(LANG_KEY + ".slot." + lastTooltipSlot.getSerializedName()));
                    if (!lastTooltipMounted.isEmpty()) {
                        tooltip.addLine(IKey.str(lastTooltipMounted.getDisplayName()).style(TextFormatting.AQUA));
                    }
                    tooltip.addLine(IKey.lang(LANG_KEY + ".node.hint").style(TextFormatting.GRAY));
                });
            });
        }

        private void resetView() {
            this.yaw = DEFAULT_YAW;
            this.pitch = DEFAULT_PITCH;
            this.zoom = DEFAULT_ZOOM;
            this.panX = 0f;
            this.panY = 0f;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            super.draw(context, widgetTheme);
            if (NetworkUtils.isClient()) {
                ItemStack gunStack = gunSupplier.get();
                AttachmentSlot hovered = isHovering() ? hitTestNode(context.getMouseX(), context.getMouseY()) : null;
                if (hovered != lastTooltipSlot) {
                    lastTooltipSlot = hovered;
                    lastTooltipMounted = getMountedForTooltip(gunStack, hovered);
                    if (nodeTooltip != null) {
                        nodeTooltip.markDirty();
                    }
                } else if (hovered != null) {
                    ItemStack mounted = getMountedForTooltip(gunStack, hovered);
                    if (!ItemStack.areItemStacksEqual(mounted, lastTooltipMounted)) {
                        lastTooltipMounted = mounted;
                        if (nodeTooltip != null) {
                            nodeTooltip.markDirty();
                        }
                    }
                }
                viewportRenderer.renderViewport(
                        gunStack,
                        changeable,
                        null,
                        hovered,
                        yaw,
                        pitch,
                        zoom,
                        panX,
                        panY,
                        getArea().width,
                        getArea().height,
                        context.getPartialTicks(),
                        projectedNodes);
            }
        }

        private static ItemStack getMountedForTooltip(ItemStack gunStack, AttachmentSlot slot) {
            if (slot == null || gunStack == null || gunStack.isEmpty()) {
                return ItemStack.EMPTY;
            }
            SuSyGunBehavior gunBehavior = SuSyMetaItems.getGunBehaviour(gunStack);
            ItemStack mounted = gunBehavior != null ? gunBehavior.getMountedAttachment(gunStack, slot) :
                    SuSyAttachmentData.getAttachment(gunStack, slot);
            return mounted == null ? ItemStack.EMPTY : mounted;
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            AttachmentSlot hit = hitTestNode(getContext().getMouseX(), getContext().getMouseY());
            if (hit != null) {
                Interactable.playButtonClickSound();
                if (mouseButton == 1 || Interactable.hasShiftDown()) {
                    actionSync.clickNodeWithCursor(hit, true);
                } else if (player != null && !player.inventory.getItemStack().isEmpty()) {
                    actionSync.clickNodeWithCursor(hit, false);
                }
                dragging = false;
                return Result.SUCCESS;
            }
            dragging = true;
            dragButton = mouseButton;
            lastMouseX = getContext().getAbsMouseX();
            lastMouseY = getContext().getAbsMouseY();
            return Result.SUCCESS;
        }

        @Override
        public boolean onMouseRelease(int mouseButton) {
            dragging = false;
            return true;
        }

        @Override
        public void onMouseDrag(int mouseButton, long timeSinceClick) {
            if (!dragging) {
                return;
            }
            int mx = getContext().getAbsMouseX();
            int my = getContext().getAbsMouseY();
            int dx = mx - lastMouseX;
            int dy = my - lastMouseY;
            lastMouseX = mx;
            lastMouseY = my;

            if (dragButton == 0) {
                yaw += dx * 0.85f;
                pitch = MathHelper.clamp(pitch + dy * 0.85f, -85f, 85f);
            } else {
                panX = MathHelper.clamp(panX + dx * 0.008f, -1.5f, 1.5f);
                panY = MathHelper.clamp(panY - dy * 0.008f, -1.0f, 1.0f);
            }
        }

        @Override
        public boolean onMouseScroll(UpOrDown direction, int amount) {
            float delta = direction.isUp() ? 0.15f : -0.15f;
            zoom = MathHelper.clamp(zoom + delta, 0.45f, 3.5f);
            return true;
        }

        private AttachmentSlot hitTestNode(int mouseX, int mouseY) {
            AttachmentSlot best = null;
            float bestDist = NODE_HIT_RADIUS_SQ;
            float bestDepth = Float.MAX_VALUE;
            for (Map.Entry<AttachmentSlot, float[]> entry : projectedNodes.entrySet()) {
                float[] coords = entry.getValue();
                float dx = mouseX - coords[0];
                float dy = mouseY - coords[1];
                float distSq = dx * dx + dy * dy;
                if (distSq <= bestDist && (distSq < bestDist - 4f || coords[2] < bestDepth)) {
                    best = entry.getKey();
                    bestDist = distSq;
                    bestDepth = coords[2];
                }
            }
            return best;
        }
    }

    /** Server-authoritative sync handler for node clicks in the 3D viewport. */
    private static final class AttachmentActionSyncHandler extends SyncHandler {

        private static final int ACTION_CLICK_NODE = 1;

        private final Supplier<ItemStack> gunSupplier;
        private final Predicate<ItemStack> gunValidator;
        private final EntityPlayer player;
        private final Set<AttachmentSlot> changeable;
        private final BiPredicate<AttachmentSlot, ItemStack> filter;

        private AttachmentActionSyncHandler(Supplier<ItemStack> gunSupplier, Predicate<ItemStack> gunValidator,
                                            EntityPlayer player, Set<AttachmentSlot> changeable,
                                            BiPredicate<AttachmentSlot, ItemStack> filter) {
            this.gunSupplier = gunSupplier;
            this.gunValidator = gunValidator;
            this.player = player;
            this.changeable = changeable;
            this.filter = filter;
        }

        private void clickNodeWithCursor(AttachmentSlot slot, boolean removeOnly) {
            syncToServer(ACTION_CLICK_NODE, buf -> {
                buf.writeByte(slot.ordinal());
                buf.writeBoolean(removeOnly);
            });
        }

        @Override
        public void readOnClient(int id, PacketBuffer buf) throws IOException {}

        @Override
        public void readOnServer(int id, PacketBuffer buf) throws IOException {
            ItemStack gun = gunSupplier.get();
            if (!gunValidator.test(gun) || player == null || id != ACTION_CLICK_NODE) {
                return;
            }
            int ordinal = buf.readUnsignedByte();
            AttachmentSlot[] slots = AttachmentSlot.values();
            if (ordinal >= slots.length) {
                return;
            }
            AttachmentSlot slot = slots[ordinal];
            if (!changeable.contains(slot)) {
                return;
            }

            boolean removeOnly = buf.readBoolean();
            ItemStack cursor = player.inventory.getItemStack();
            if (removeOnly) {
                ItemStack previous = SuSyAttachmentData.removeAttachment(gun, slot);
                if (previous != null && !player.inventory.addItemStackToInventory(previous)) {
                    player.dropItem(previous, false);
                }
            } else if (!cursor.isEmpty() && filter.test(slot, cursor)) {
                ItemStack previous = swapSingle(gun, slot, cursor);
                if (cursor.isEmpty()) {
                    player.inventory.setItemStack(previous == null ? ItemStack.EMPTY : previous);
                } else if (previous != null && !player.inventory.addItemStackToInventory(previous)) {
                    player.dropItem(previous, false);
                }
                if (player instanceof EntityPlayerMP mp) {
                    mp.connection.sendPacket(new SPacketSetSlot(-1, -1, player.inventory.getItemStack()));
                }
            }

            player.inventory.markDirty();
            if (player.openContainer != null) {
                player.openContainer.detectAndSendChanges();
            }
        }

        private static ItemStack swapSingle(ItemStack gun, AttachmentSlot slot, ItemStack sourceStack) {
            ItemStack toMount = sourceStack.splitStack(1);
            ItemStack previous = SuSyAttachmentData.removeAttachment(gun, slot);
            SuSyAttachmentData.putAttachment(gun, slot, toMount);
            return previous;
        }
    }

    private static boolean acceptsAttachment(AttachmentSlot slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        SuSyAttachmentBehaviour behavior = SuSyAttachmentBehaviour.getAttachmentBehaviour(stack);
        return behavior != null && behavior.fitsSlot(slot);
    }

    private static boolean isValidGun(ItemStack gun, Item expectedItem, int expectedMeta,
                                      SuSyGunBehavior expectedBehavior) {
        if (gun == null || gun.isEmpty()) {
            return false;
        }
        SuSyGunBehavior currentBehavior = SuSyMetaItems.getGunBehaviour(gun);
        if (currentBehavior == null) {
            return false;
        }
        if (expectedItem != null && (gun.getItem() != expectedItem || gun.getMetadata() != expectedMeta)) {
            return false;
        }
        return expectedBehavior == null || currentBehavior == expectedBehavior;
    }
}
