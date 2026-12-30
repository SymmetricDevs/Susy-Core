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
import net.minecraftforge.items.IItemHandlerModifiable;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.ItemDrawable;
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
import com.cleanroommc.modularui.value.sync.SyncHandlers;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.SlotGroup;

import supersymmetry.api.gui.SusyGuiTextures;
import supersymmetry.api.guns.attachment.AttachmentSlot;
import supersymmetry.api.guns.attachment.AttachmentStats;
import supersymmetry.api.metatileentity.Mui2Utils;
import supersymmetry.common.item.SuSyMetaItems;

/**
 * Interactive 3D gun attachment screen: a rotatable/zoomable 3D preview with projected slot nodes above the player's
 * inventory, quick-equip compatible attachment buttons on the right, and a dedicated popup window for effective stats.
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
    private static final int SLOT_SIZE = 18;
    private static final int COMPAT_COUNT = 8;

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
                    (slot, stack) -> changeable.contains(slot) && SlotInventory.accepts(slot, stack);
            SlotInventory handler = new SlotInventory(gunSupplier, gunValidator, changeable, filter);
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

            // bottom-right compatible attachments panel
            ParentWidget<?> compatiblePanel = buildCompatiblePanel(handler, viewport, actionSync, filter)
                    .pos(262, 137)
                    .size(76, 90);

            panel.child(viewportFrame);
            panel.child(inventoryBackground);
            panel.child(SlotGroupWidget.playerInventory(8, true).horizontalCenter());
            panel.child(compatiblePanel);
            return panel;
        }

        private ParentWidget<?> buildCompatiblePanel(SlotInventory handler, GunViewportWidget viewport,
                                                     AttachmentActionSyncHandler actionSync,
                                                     BiPredicate<AttachmentSlot, ItemStack> filter) {
            ParentWidget<?> container = new ParentWidget<>();

            container.child(IKey.lang(LANG_KEY + ".compatible").color(0xFFFFFFFF).shadow(true).asWidget()
                    .pos(0, 0));
            container.child(IKey.lang(() -> LANG_KEY + ".slot." + viewport.getSelectedSlot().getSerializedName())
                    .color(0xFFFFE040).shadow(true).asWidget()
                    .pos(0, 10));

            SlotGroup attachmentGroup = new SlotGroup("gun_attachments", 1, 100, true);
            syncManager.registerSlotGroup(attachmentGroup);

            for (AttachmentSlot slot : AttachmentSlot.values()) {
                ItemSlot slotWidget = new ItemSlot()
                        .slot(SyncHandlers.itemSlot(handler, slot.ordinal()).slotGroup(attachmentGroup)
                                .filter(stack -> filter.test(slot, stack)))
                        .size(SLOT_SIZE).pos(0, 22)
                        .setEnabledIf(w -> viewport.getSelectedSlot() == slot)
                        .addTooltipLine(IKey.lang(LANG_KEY + ".slot." + slot.getSerializedName()));
                container.child(slotWidget);
            }

            CompatPager pager = new CompatPager(player, filter);
            container.child(new ButtonWidget<>().size(12, 14).pos(22, 24)
                    .background(GuiTextures.BUTTON_CLEAN)
                    .hoverBackground(GuiTextures.MC_BUTTON_HOVERED)
                    .overlay(IKey.str("<"))
                    .setEnabledIf(w -> pager.pageCount(viewport.getSelectedSlot()) > 1)
                    .onMousePressed(b -> {
                        pager.prev(viewport.getSelectedSlot());
                        return true;
                    }));
            container.child(IKey.lang(LANG_KEY + ".page",
                    () -> new Object[] { pager.currentPage(viewport.getSelectedSlot()) + 1,
                            pager.pageCount(viewport.getSelectedSlot()) })
                    .color(0xFFFFFFFF).shadow(true).asWidget()
                    .pos(35, 27).size(22, 10).alignment(Alignment.Center)
                    .setEnabledIf(w -> pager.pageCount(viewport.getSelectedSlot()) > 1));
            container.child(new ButtonWidget<>().size(12, 14).pos(58, 24)
                    .background(GuiTextures.BUTTON_CLEAN)
                    .hoverBackground(GuiTextures.MC_BUTTON_HOVERED)
                    .overlay(IKey.str(">"))
                    .setEnabledIf(w -> pager.pageCount(viewport.getSelectedSlot()) > 1)
                    .onMousePressed(b -> {
                        pager.next(viewport.getSelectedSlot());
                        return true;
                    }));

            // 4x2 quick-equip grid of compatible attachments found in the player's inventory
            for (int i = 0; i < COMPAT_COUNT; i++) {
                int col = i % 4;
                int row = i / 4;
                container.child(new CompatAttachmentWidget(player, viewport::getSelectedSlot, i, pager, actionSync)
                        .pos(col * SLOT_SIZE, 44 + row * SLOT_SIZE)
                        .size(SLOT_SIZE, SLOT_SIZE));
            }
            return container;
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

        private AttachmentSlot selectedSlot;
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
            this.selectedSlot = initialSlot(changeable);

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

        private static AttachmentSlot initialSlot(Set<AttachmentSlot> changeable) {
            for (AttachmentSlot slot : AttachmentSlot.values()) {
                if (changeable.contains(slot)) {
                    return slot;
                }
            }
            return AttachmentSlot.TOP;
        }

        private AttachmentSlot getSelectedSlot() {
            return selectedSlot;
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
                        selectedSlot,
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
                selectedSlot = hit;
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

    private static final class CompatPager {

        private final EntityPlayer player;
        private final BiPredicate<AttachmentSlot, ItemStack> filter;
        private AttachmentSlot lastSlot;
        private int page;

        private AttachmentSlot cachedSlot;
        private int cachedTimesChanged = Integer.MIN_VALUE;
        private int cachedTick = Integer.MIN_VALUE;
        private ItemStack[] snapshotStacks = new ItemStack[0];
        private Item[] snapshotItems = new Item[0];
        private int[] snapshotMetas = new int[0];
        private boolean[] snapshotEmpty = new boolean[0];
        private int[] matchingIndices = new int[0];
        private int matchCount = 0;

        private CompatPager(EntityPlayer player, BiPredicate<AttachmentSlot, ItemStack> filter) {
            this.player = player;
            this.filter = filter;
        }

        private void ensureFresh(AttachmentSlot slot) {
            if (player == null || slot == null) {
                cachedSlot = slot;
                matchCount = 0;
                return;
            }
            int invSize = player.inventory.mainInventory.size();
            int timesChanged = player.inventory.getTimesChanged();
            int tick = player.ticksExisted;
            boolean slotChanged = slot != cachedSlot;
            if (!slotChanged && timesChanged == cachedTimesChanged && tick == cachedTick) {
                return;
            }

            if (snapshotStacks.length != invSize) {
                snapshotStacks = new ItemStack[invSize];
                snapshotItems = new Item[invSize];
                snapshotMetas = new int[invSize];
                snapshotEmpty = new boolean[invSize];
                matchingIndices = new int[invSize];
                slotChanged = true;
            }

            boolean inventoryChanged = slotChanged;
            for (int i = 0; i < invSize; i++) {
                ItemStack stack = player.inventory.mainInventory.get(i);
                boolean empty = stack.isEmpty();
                Item item = empty ? null : stack.getItem();
                int meta = empty ? 0 : stack.getMetadata();
                if (snapshotStacks[i] != stack || snapshotEmpty[i] != empty ||
                        snapshotItems[i] != item || snapshotMetas[i] != meta) {
                    snapshotStacks[i] = stack;
                    snapshotEmpty[i] = empty;
                    snapshotItems[i] = item;
                    snapshotMetas[i] = meta;
                    inventoryChanged = true;
                }
            }

            cachedSlot = slot;
            cachedTimesChanged = timesChanged;
            cachedTick = tick;

            if (!inventoryChanged) {
                return;
            }

            int count = 0;
            for (int i = 0; i < invSize; i++) {
                if (filter.test(slot, player.inventory.mainInventory.get(i))) {
                    matchingIndices[count++] = i;
                }
            }
            matchCount = count;
        }

        private int pageCount(AttachmentSlot slot) {
            ensureFresh(slot);
            return Math.max(1, (matchCount + COMPAT_COUNT - 1) / COMPAT_COUNT);
        }

        private int currentPage(AttachmentSlot slot) {
            if (slot != lastSlot) {
                lastSlot = slot;
                page = 0;
            }
            page = MathHelper.clamp(page, 0, pageCount(slot) - 1);
            return page;
        }

        private int inventoryIndexFor(AttachmentSlot slot, int compatIndex) {
            int idx = currentPage(slot) * COMPAT_COUNT + compatIndex;
            return idx >= 0 && idx < matchCount ? matchingIndices[idx] : -1;
        }

        private void prev(AttachmentSlot slot) {
            int cur = currentPage(slot);
            if (cur > 0) {
                page = cur - 1;
            }
        }

        private void next(AttachmentSlot slot) {
            int cur = currentPage(slot);
            if (cur < pageCount(slot) - 1) {
                page = cur + 1;
            }
        }
    }

    /** Quick-equip cell displaying a compatible attachment from the player's inventory. */
    private static final class CompatAttachmentWidget extends Widget<CompatAttachmentWidget> implements Interactable {

        private final EntityPlayer player;
        private final Supplier<AttachmentSlot> selectedSlot;
        private final int compatIndex;
        private final CompatPager pager;
        private final AttachmentActionSyncHandler actionSync;
        private final ItemDrawable itemDrawable = new ItemDrawable();

        private RichTooltip itemTooltip;
        private ItemStack lastTooltipStack = ItemStack.EMPTY;
        private boolean lastTooltipShift = false;

        private CompatAttachmentWidget(EntityPlayer player,
                                       Supplier<AttachmentSlot> selectedSlot, int compatIndex,
                                       CompatPager pager,
                                       AttachmentActionSyncHandler actionSync) {
            this.player = player;
            this.selectedSlot = selectedSlot;
            this.compatIndex = compatIndex;
            this.pager = pager;
            this.actionSync = actionSync;

            tooltip(t -> {
                this.itemTooltip = t;
                t.tooltipBuilder(tooltip -> {
                    int invIdx = findCompatibleInventoryIndex();
                    if (invIdx >= 0) {
                        tooltip.addFromItem(player.inventory.mainInventory.get(invIdx));
                    }
                });
            });
        }

        @Override
        @SuppressWarnings("deprecation")
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            super.draw(context, widgetTheme);
            SusyGuiTextures.SLOT.draw(context, 0, 0, SLOT_SIZE, SLOT_SIZE, widgetTheme.getTheme());
            int invIdx = findCompatibleInventoryIndex();
            ItemStack stack = invIdx >= 0 ? player.inventory.mainInventory.get(invIdx) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                itemDrawable.setItem(stack).draw(context, 1, 1, 16, 16, widgetTheme.getTheme());
                if (isHovering()) {
                    GuiDraw.drawRect(1, 1, 16, 16, 0x50FFFFFF);
                }
            }
            if (isHovering()) {
                boolean shift = Interactable.hasShiftDown();
                if (shift != lastTooltipShift || !ItemStack.areItemStacksEqual(stack, lastTooltipStack)) {
                    lastTooltipShift = shift;
                    lastTooltipStack = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
                    if (itemTooltip != null) {
                        itemTooltip.markDirty();
                    }
                }
            } else if (!lastTooltipStack.isEmpty()) {
                lastTooltipStack = ItemStack.EMPTY;
                if (itemTooltip != null) {
                    itemTooltip.markDirty();
                }
            }
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) {
                return Result.IGNORE;
            }
            int invIdx = findCompatibleInventoryIndex();
            if (invIdx < 0) {
                return Result.ACCEPT;
            }
            Interactable.playButtonClickSound();
            actionSync.equipFromInventory(selectedSlot.get(), invIdx);
            return Result.SUCCESS;
        }

        private int findCompatibleInventoryIndex() {
            return pager.inventoryIndexFor(selectedSlot.get(), compatIndex);
        }
    }

    /** Server-authoritative sync handler for node clicks and quick-equip inventory buttons. */
    private static final class AttachmentActionSyncHandler extends SyncHandler {

        private static final int ACTION_EQUIP_FROM_INV = 0;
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

        private void equipFromInventory(AttachmentSlot slot, int invIndex) {
            syncToServer(ACTION_EQUIP_FROM_INV, buf -> {
                buf.writeByte(slot.ordinal());
                buf.writeVarInt(invIndex);
            });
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
            if (!gunValidator.test(gun) || player == null) {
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

            if (id == ACTION_EQUIP_FROM_INV) {
                int invIndex = buf.readVarInt();
                if (invIndex < 0 || invIndex >= player.inventory.mainInventory.size()) {
                    return;
                }
                ItemStack candidate = player.inventory.mainInventory.get(invIndex);
                if (!filter.test(slot, candidate)) {
                    return;
                }
                ItemStack previous = swapSingle(gun, slot, candidate);
                if (previous != null) {
                    if (candidate.isEmpty()) {
                        player.inventory.mainInventory.set(invIndex, previous);
                    } else if (!player.inventory.addItemStackToInventory(previous)) {
                        player.dropItem(previous, false);
                    }
                }
            } else if (id == ACTION_CLICK_NODE) {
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
            } else {
                return;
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

    private static final class SlotInventory implements IItemHandlerModifiable {

        private final Supplier<ItemStack> gunSupplier;
        private final Predicate<ItemStack> gunValidator;
        private final Set<AttachmentSlot> changeable;
        private final BiPredicate<AttachmentSlot, ItemStack> filter;

        private SlotInventory(Supplier<ItemStack> gunSupplier, Predicate<ItemStack> gunValidator,
                              Set<AttachmentSlot> changeable, BiPredicate<AttachmentSlot, ItemStack> filter) {
            this.gunSupplier = gunSupplier;
            this.gunValidator = gunValidator;
            this.changeable = changeable;
            this.filter = filter;
        }

        @Override
        public int getSlots() {
            return AttachmentSlot.values().length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            ItemStack gun = gunSupplier.get();
            if (!gunValidator.test(gun)) return ItemStack.EMPTY;
            ItemStack mounted = SuSyAttachmentData.getAttachment(gun, slotAt(slot));
            return mounted == null ? ItemStack.EMPTY : mounted;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            ItemStack gun = gunSupplier.get();
            if (!gunValidator.test(gun) || stack.isEmpty() || !isItemValid(slot, stack) ||
                    !getStackInSlot(slot).isEmpty()) {
                return stack;
            }
            if (!simulate) {
                SuSyAttachmentData.putAttachment(gun, slotAt(slot), stack);
            }
            ItemStack remaining = stack.copy();
            remaining.shrink(1);
            return remaining;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack gun = gunSupplier.get();
            if (!gunValidator.test(gun) || amount <= 0 || !changeable.contains(slotAt(slot))) {
                return ItemStack.EMPTY;
            }
            ItemStack mounted = getStackInSlot(slot);
            if (mounted.isEmpty()) return ItemStack.EMPTY;
            if (!simulate) {
                SuSyAttachmentData.removeAttachment(gun, slotAt(slot));
            }
            return mounted;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return filter.test(slotAt(slot), stack);
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            ItemStack gun = gunSupplier.get();
            if (!gunValidator.test(gun)) return;
            AttachmentSlot attachmentSlot = slotAt(slot);
            if (!changeable.contains(attachmentSlot)) return;
            if (stack.isEmpty()) {
                SuSyAttachmentData.removeAttachment(gun, attachmentSlot);
            } else if (filter.test(attachmentSlot, stack)) {
                SuSyAttachmentData.putAttachment(gun, attachmentSlot, stack);
            }
        }

        private static boolean accepts(AttachmentSlot slot, ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            SuSyAttachmentBehaviour behavior = SuSyAttachmentBehaviour.getAttachmentBehaviour(stack);
            return behavior != null && behavior.fitsSlot(slot);
        }

        private static AttachmentSlot slotAt(int index) {
            return AttachmentSlot.values()[index];
        }
    }
}
