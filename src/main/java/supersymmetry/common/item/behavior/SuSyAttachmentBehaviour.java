package supersymmetry.common.item.behavior;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import lombok.Getter;
import supersymmetry.api.guns.attachment.AttachmentMountType;
import supersymmetry.api.guns.attachment.AttachmentSlot;
import supersymmetry.api.guns.attachment.AttachmentStats;

public class SuSyAttachmentBehaviour implements IItemBehaviour {

    private static final float[] EMPTY_ZOOM_LEVELS = new float[0];

    private final AttachmentSlot primarySlot;
    @Getter
    private final Set<AttachmentSlot> slots;
    @Getter
    private final AttachmentStats.Modifiers modifiers;
    // only counted while crouching, for mounts that have to be braced (a bipod)
    private final AttachmentStats.Modifiers deployedModifiers;
    @Getter
    private final ReticleType reticle;
    @Getter
    private final AttachmentMountType mountType;
    private final float[] zoomLevels;
    @Getter
    private final VisionMode visionMode;
    @Getter
    private final boolean laserEmitter;
    @Getter
    private final boolean underbarrelLauncher;
    @Getter
    private final boolean suppressed;
    /// in grams
    @Getter
    private final double mass;

    public SuSyAttachmentBehaviour(AttachmentSlot slot, AttachmentStats.Modifiers modifiers, double mass) {
        this(slot, modifiers, AttachmentStats.Modifiers.NONE, mass);
    }

    public SuSyAttachmentBehaviour(AttachmentSlot slot, AttachmentStats.Modifiers modifiers,
                                   AttachmentStats.Modifiers deployedModifiers, double mass) {
        this(EnumSet.of(Objects.requireNonNull(slot, "slot")), slot, modifiers, deployedModifiers, ReticleType.NONE,
                AttachmentMountType.defaultFor(slot), EMPTY_ZOOM_LEVELS, VisionMode.NONE, false, false, false, mass);
    }

    private SuSyAttachmentBehaviour(Set<AttachmentSlot> slots, AttachmentSlot primarySlot,
                                    AttachmentStats.Modifiers modifiers,
                                    AttachmentStats.Modifiers deployedModifiers, ReticleType reticle,
                                    AttachmentMountType mountType, float[] zoomLevels, VisionMode visionMode,
                                    boolean laserEmitter, boolean underbarrelLauncher, boolean suppressed,
                                    double mass) {
        if (slots == null || slots.isEmpty()) {
            throw new IllegalArgumentException("attachment needs at least one slot");
        }
        EnumSet<AttachmentSlot> copy = EnumSet.noneOf(AttachmentSlot.class);
        copy.addAll(slots);
        this.slots = Collections.unmodifiableSet(copy);
        this.primarySlot = Objects.requireNonNull(primarySlot, "primarySlot");
        this.modifiers = Objects.requireNonNull(modifiers, "modifiers");
        this.deployedModifiers = Objects.requireNonNull(deployedModifiers, "deployedModifiers");
        this.reticle = Objects.requireNonNull(reticle, "reticle");
        this.mountType = Objects.requireNonNull(mountType, "mountType");
        if (zoomLevels == null || zoomLevels.length == 0) {
            this.zoomLevels = EMPTY_ZOOM_LEVELS;
        } else {
            this.zoomLevels = new float[zoomLevels.length];
            for (int i = 0; i < zoomLevels.length; i++) {
                float level = zoomLevels[i];
                if (!Float.isFinite(level) || level < AttachmentStats.MIN_ZOOM) {
                    throw new IllegalArgumentException(
                            "zoom level must be finite and >= " + AttachmentStats.MIN_ZOOM + ", got " + level);
                }
                this.zoomLevels[i] = level;
            }
        }
        this.visionMode = Objects.requireNonNull(visionMode, "visionMode");
        this.laserEmitter = laserEmitter;
        this.underbarrelLauncher = underbarrelLauncher;
        this.suppressed = suppressed;
        this.mass = mass;
    }

    public static Builder builder(AttachmentSlot... slots) {
        return new Builder(slots);
    }

    public enum ReticleType {
        NONE,
        RED_DOT,
        HOLOGRAPHIC,
        OLD_SCOPE,
        SCOPE
    }

    public enum VisionMode {
        NONE,
        NIGHT_VISION,
        THERMAL
    }

    public AttachmentSlot getSlot() {
        return primarySlot;
    }

    public boolean fitsSlot(AttachmentSlot slot) {
        return slot != null && slots.contains(slot);
    }

    public boolean hasZoomLevels() {
        return zoomLevels.length > 0;
    }

    public boolean hasVariableZoom() {
        return zoomLevels.length > 1;
    }

    public int getZoomLevelCount() {
        return zoomLevels.length;
    }

    public float getZoomLevel(int index) {
        if (zoomLevels.length == 0) {
            return AttachmentStats.MIN_ZOOM;
        }
        int clamped = Math.max(0, Math.min(index, zoomLevels.length - 1));
        return zoomLevels[clamped];
    }

    public float getMinZoom() {
        return zoomLevels.length == 0 ? AttachmentStats.MIN_ZOOM : zoomLevels[0];
    }

    public float getMaxZoom() {
        return zoomLevels.length == 0 ? AttachmentStats.MIN_ZOOM : zoomLevels[zoomLevels.length - 1];
    }

    public AttachmentStats.Modifiers getModifiers(boolean crouching) {
        if (!crouching || deployedModifiers.isNone()) {
            return modifiers;
        }
        return modifiers.combined(deployedModifiers);
    }

    /** True when the attachment only works while crouching */
    public boolean hasDeployedModifiers() {
        return !deployedModifiers.isNone();
    }

    @Override
    public void addInformation(ItemStack stack, List<String> lines) {
        List<String> slotNames = new ArrayList<>(slots.size());
        for (AttachmentSlot s : AttachmentSlot.values()) {
            if (slots.contains(s)) {
                slotNames.add(I18n.format("susy.gui.gun_attachments.slot." + s.getSerializedName()));
            }
        }
        lines.add(I18n.format("susy.gun.attachment.tooltip.slot", String.join(", ", slotNames)));
        addMultipliers(lines, modifiers, !hasZoomLevels());
        if (hasZoomLevels()) {
            if (hasVariableZoom()) {
                lines.add(I18n.format("susy.gun.attachment.tooltip.zoom_variable",
                        formatZoom(getMinZoom()), formatZoom(getMaxZoom())));
            } else {
                lines.add(I18n.format("susy.gun.attachment.tooltip.zoom_fixed", formatZoom(getMinZoom())));
            }
        }
        if (visionMode == VisionMode.NIGHT_VISION) {
            lines.add(I18n.format("susy.gun.attachment.tooltip.vision.night_vision"));
        } else if (visionMode == VisionMode.THERMAL) {
            lines.add(I18n.format("susy.gun.attachment.tooltip.vision.thermal"));
        }
        if (laserEmitter) {
            lines.add(I18n.format("susy.gun.attachment.tooltip.laser"));
        }
        if (underbarrelLauncher) {
            lines.add(I18n.format("susy.gun.attachment.tooltip.underbarrel"));
        }
        if (suppressed) {
            lines.add(I18n.format("susy.gun.attachment.tooltip.suppressed"));
        }
        List<String> deployed = new ArrayList<>();
        addMultipliers(deployed, deployedModifiers, true);
        if (!deployed.isEmpty()) {
            lines.add(I18n.format("susy.gun.attachment.tooltip.deployed"));
            lines.addAll(deployed);
        }
    }

    private static String formatZoom(float zoom) {
        if (Math.abs(zoom - Math.round(zoom)) < 0.05f) {
            return Integer.toString(Math.round(zoom));
        }
        return String.format(Locale.ROOT, "%.1f", zoom);
    }

    private static void addMultipliers(List<String> lines, AttachmentStats.Modifiers modifiers, boolean includeZoom) {
        addMultiplier(lines, "damage", modifiers.getDamageMultiplier());
        addMultiplier(lines, "spread", modifiers.getSpreadMultiplier());
        addMultiplier(lines, "recoil", modifiers.getRecoilMultiplier());
        addMultiplier(lines, "aim_time", modifiers.getAimTimeMultiplier());
        if (includeZoom) {
            addMultiplier(lines, "zoom", modifiers.getZoomMultiplier());
        }
        addMultiplier(lines, "reload_time", modifiers.getEquipTimeMultiplier());
    }

    private static void addMultiplier(List<String> lines, String stat, float multiplier) {
        int percent = Math.round((multiplier - 1f) * 100f);
        if (percent == 0) {
            return;
        }
        lines.add(I18n.format("susy.gun.attachment.tooltip." + stat, percent));
    }

    @Nullable public static SuSyAttachmentBehaviour getAttachmentBehaviour(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof MetaItem metaItem)) {
            return null;
        }
        for (Object behaviour : metaItem.getBehaviours(stack)) {
            if (behaviour instanceof SuSyAttachmentBehaviour attachment) {
                return attachment;
            }
        }
        return null;
    }

    public static final class Builder {

        private final Set<AttachmentSlot> slots = EnumSet.noneOf(AttachmentSlot.class);
        private final AttachmentSlot primarySlot;
        private AttachmentStats.Modifiers modifiers = AttachmentStats.Modifiers.NONE;
        private AttachmentStats.Modifiers deployedModifiers = AttachmentStats.Modifiers.NONE;
        private ReticleType reticle = ReticleType.NONE;
        private AttachmentMountType mountType;
        private float[] zoomLevels = EMPTY_ZOOM_LEVELS;
        private VisionMode visionMode = VisionMode.NONE;
        private boolean laserEmitter;
        private boolean underbarrelLauncher;
        private boolean suppressed;
        private double mass = 0;

        private Builder(AttachmentSlot... slots) {
            if (slots == null || slots.length == 0) {
                throw new IllegalArgumentException("attachment needs at least one slot");
            }
            AttachmentSlot first = null;
            for (AttachmentSlot slot : slots) {
                Objects.requireNonNull(slot, "slot");
                if (first == null) {
                    first = slot;
                }
                this.slots.add(slot);
            }
            this.primarySlot = first;
            this.mountType = AttachmentMountType.defaultFor(first);
        }

        public Builder modifiers(AttachmentStats.Modifiers modifiers) {
            this.modifiers = Objects.requireNonNull(modifiers, "modifiers");
            return this;
        }

        public Builder modifiers(float damage, float spread, float recoil, float aimTime, float zoom) {
            return modifiers(new AttachmentStats.Modifiers(damage, spread, recoil, aimTime, zoom));
        }

        public Builder modifiers(float damage, float spread, float recoil, float aimTime, float zoom,
                                 float equipTime) {
            return modifiers(new AttachmentStats.Modifiers(damage, spread, recoil, aimTime, zoom, equipTime));
        }

        public Builder deployedModifiers(AttachmentStats.Modifiers deployedModifiers) {
            this.deployedModifiers = Objects.requireNonNull(deployedModifiers, "deployedModifiers");
            return this;
        }

        public Builder reticle(ReticleType reticle) {
            this.reticle = Objects.requireNonNull(reticle, "reticle");
            return this;
        }

        public Builder mountType(AttachmentMountType mountType) {
            this.mountType = Objects.requireNonNull(mountType, "mountType");
            return this;
        }

        public Builder zoomLevels(float... zoomLevels) {
            this.zoomLevels = zoomLevels == null ? EMPTY_ZOOM_LEVELS : zoomLevels.clone();
            return this;
        }

        public Builder visionMode(VisionMode visionMode) {
            this.visionMode = Objects.requireNonNull(visionMode, "visionMode");
            return this;
        }

        public Builder laserEmitter() {
            this.laserEmitter = true;
            return this;
        }

        public Builder underbarrelLauncher() {
            this.underbarrelLauncher = true;
            return this;
        }

        public Builder suppressed() {
            this.suppressed = true;
            return this;
        }

        public Builder setMass(double mass) {
            this.mass = mass;
            return this;
        }

        public SuSyAttachmentBehaviour build() {
            return new SuSyAttachmentBehaviour(slots, primarySlot, modifiers, deployedModifiers, reticle, mountType,
                    zoomLevels, visionMode, laserEmitter, underbarrelLauncher, suppressed, mass);
        }
    }
}
