package supersymmetry.common.item.behavior;

import java.util.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;

import dev.tianmi.sussypatches.api.item.IMui2Factory;
import gregtech.api.gui.ModularUI;
import gregtech.api.items.gui.ItemUIFactory;
import gregtech.api.items.gui.PlayerInventoryHolder;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.items.metaitem.stats.IItemDurabilityManager;
import lombok.Getter;
import supersymmetry.api.guns.SuSyAmmoType;
import supersymmetry.api.guns.attachment.AttachmentMountType;
import supersymmetry.api.guns.attachment.AttachmentSlot;
import supersymmetry.api.guns.attachment.AttachmentStats;
import supersymmetry.api.input.SuSyKeyBind;
import supersymmetry.api.util.SuSyBulletDamageSource;
import supersymmetry.client.renderer.particles.SusyParticleFlame;
import supersymmetry.common.guns.GunClipLengths;
import supersymmetry.common.guns.bullettypes.ExplosiveBullet;
import supersymmetry.common.guns.bullettypes.IncendiaryBullet;
import supersymmetry.common.guns.bullettypes.TracerBullet;
import supersymmetry.common.item.SuSyMetaItems;

public class SuSyGunBehavior implements IItemBehaviour, IItemDurabilityManager, IMui2Factory, ItemUIFactory {

    @Getter
    private final double muzzleVelocity;
    @Getter
    private final double spread;
    @Getter
    private final float damage;
    @Getter
    private final int cooldownTicks;
    @Getter
    private final List<GunFireMode> fireModes;
    @Getter
    private final int burstCount;
    @Getter
    private final int burstIntervalTicks;
    @Getter
    private final int minMagazineSize;
    @Getter
    private final int maxMagazineSize;
    @Getter
    private final int reloadTicks;
    @Getter
    private final String caliber;
    @Getter
    private final GunReloadMode reloadMode;
    @Getter
    private final float recoilStrength;
    @Getter
    private double aimTime; // in ticks
    @Getter
    private final double penetration;
    @Getter
    private final Set<AttachmentSlot> attachmentSlots;
    @Getter
    private final Map<AttachmentSlot, Set<AttachmentMountType>> slotMountTypes;

    public static final String NBT_FIRE_MODE = "SuSyGunFireMode";
    public static final String NBT_AMMO = "SuSyGunAmmo";
    public static final String NBT_AMMO_TYPE = "SuSyGunAmmoType";
    public static final String NBT_CALIBER = "SuSyCaliber";
    public static final String NBT_MAGAZINE_SIZE = "SuSyMagazineSize";
    public static final String NBT_ZOOM_INDEX = "SuSyGunZoomIndex";

    public static final int STRIPPER_CLIP_SIZE = 5;
    public static final int UNDERBARREL_COOLDOWN_TICKS = 40;

    public static final float IRON_SIGHT_ZOOM = 1.2f;

    private static final boolean DEBUG_TRAJECTORY = false;

    public SuSyGunBehavior(double muzzleVelocity, double spread, float damage,
                           int cooldownTicks, List<GunFireMode> fireModes, int burstCount,
                           int burstIntervalTicks, int minMagazineSize, int maxMagazineSize, int reloadTicks,
                           String caliber,
                           GunReloadMode reloadMode, float recoilStrength, double aimTime, double penetration,
                           Set<AttachmentSlot> attachmentSlots,
                           Map<AttachmentSlot, Set<AttachmentMountType>> slotMountTypes) {
        if (fireModes == null || fireModes.isEmpty()) {
            throw new IllegalArgumentException("gun needs at least one fire mode");
        }
        List<GunFireMode> modes = new ArrayList<>();
        for (GunFireMode mode : fireModes) {
            Objects.requireNonNull(mode, "fireMode");
            if (modes.contains(mode)) {
                throw new IllegalArgumentException("duplicate fire mode " + mode);
            }
            modes.add(mode);
        }
        if (modes.contains(GunFireMode.BOLT_ACTION) && modes.size() > 1) {
            throw new IllegalArgumentException("BOLT_ACTION cannot be combined with other modes");
        }
        if (modes.contains(GunFireMode.BURST) != (burstCount > 1)) {
            throw new IllegalArgumentException(
                    "BURST needs burstCount > 1, guns without BURST need burstCount == 1 (got " +
                            modes + ", " + burstCount + ")");
        }
        if (reloadTicks < 0) {
            throw new IllegalArgumentException("reloadTicks must be >= 0");
        }
        if (penetration < 0) {
            throw new IllegalArgumentException("penetration must be >= 0");
        }

        this.muzzleVelocity = muzzleVelocity;
        this.spread = spread;
        this.damage = damage;
        this.cooldownTicks = Math.max(cooldownTicks, 0);
        this.fireModes = Collections.unmodifiableList(modes);
        this.burstCount = burstCount;
        this.burstIntervalTicks = Math.max(burstIntervalTicks, 1);
        this.minMagazineSize = Math.max(minMagazineSize, 0);
        this.maxMagazineSize = Math.max(maxMagazineSize, minMagazineSize);
        this.reloadTicks = reloadTicks;
        this.caliber = caliber;
        this.reloadMode = reloadMode;
        this.recoilStrength = recoilStrength;
        this.aimTime = aimTime;
        this.penetration = penetration;
        Set<AttachmentSlot> slots = EnumSet.noneOf(AttachmentSlot.class);
        slots.addAll(Objects.requireNonNull(attachmentSlots, "attachmentSlots"));
        this.attachmentSlots = Collections.unmodifiableSet(slots);
        Map<AttachmentSlot, Set<AttachmentMountType>> mounts = new EnumMap<>(AttachmentSlot.class);
        if (slotMountTypes != null) {
            for (Map.Entry<AttachmentSlot, Set<AttachmentMountType>> entry : slotMountTypes.entrySet()) {
                if (entry.getKey() != null && slots.contains(entry.getKey()) && entry.getValue() != null &&
                        !entry.getValue().isEmpty()) {
                    EnumSet<AttachmentMountType> copy = EnumSet.noneOf(AttachmentMountType.class);
                    copy.addAll(entry.getValue());
                    mounts.put(entry.getKey(), Collections.unmodifiableSet(copy));
                }
            }
        }
        this.slotMountTypes = Collections.unmodifiableMap(mounts);
    }

    public static void init() {}

    public static Builder gun(double muzzleVelocity, double spread, float damage, int cooldownTicks, String caliber) {
        return new Builder(muzzleVelocity, spread, damage, cooldownTicks, caliber);
    }

    public int getCooldownTicks(GunFireMode mode) {
        return mode == GunFireMode.BURST ? Math.max(cooldownTicks, burstDuration()) : cooldownTicks;
    }

    private int burstDuration() {
        return (burstCount - 1) * burstIntervalTicks + 1;
    }

    // stats
    public AttachmentStats getBaseStats() {
        return new AttachmentStats(damage, spread, recoilStrength, aimTime, IRON_SIGHT_ZOOM, maxMagazineSize,
                reloadTicks);
    }

    public int getBaseReloadTicks(ItemStack stack) {
        float clipLength = GunClipLengths.of(stack, GunClipLengths.RELOAD);
        return clipLength > 0f ? (int) Math.ceil(clipLength) : reloadTicks;
    }

    public boolean supportsAttachment(AttachmentSlot slot) {
        return attachmentSlots.contains(slot);
    }

    public Set<AttachmentMountType> getAllowedMountTypes(AttachmentSlot slot) {
        if (slot == null || !attachmentSlots.contains(slot)) {
            return Collections.emptySet();
        }
        Set<AttachmentMountType> allowed = slotMountTypes.get(slot);
        return allowed != null ? allowed : AttachmentMountType.defaultsFor(slot);
    }

    public boolean supportsAttachment(AttachmentSlot slot, ItemStack attachment) {
        if (slot == null || attachment == null || attachment.isEmpty() || !attachmentSlots.contains(slot)) {
            return false;
        }
        SuSyAttachmentBehaviour behavior = SuSyAttachmentBehaviour.getAttachmentBehaviour(attachment);
        if (behavior == null || !behavior.fitsSlot(slot)) {
            return false;
        }
        return getAllowedMountTypes(slot).contains(behavior.getMountType());
    }

    @Nullable public ItemStack getMountedAttachment(ItemStack gun, AttachmentSlot slot) {
        if (gun == null || gun.isEmpty()) {
            return null;
        }
        ItemStack att = SuSyAttachmentData.getAttachment(gun, slot);
        return att != null && supportsAttachment(slot, att) ? att : null;
    }

    @Nullable private SuSyAttachmentBehaviour getMountedBehaviour(ItemStack gun, AttachmentSlot slot) {
        ItemStack att = getMountedAttachment(gun, slot);
        return att == null ? null : SuSyAttachmentBehaviour.getAttachmentBehaviour(att);
    }

    public boolean hasMountedAttachment(ItemStack gun, AttachmentSlot slot) {
        return getMountedAttachment(gun, slot) != null;
    }

    public boolean ejectUnsupportedAttachments(EntityPlayer player, ItemStack gun) {
        if (player == null || player.world.isRemote || gun == null || gun.isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (AttachmentSlot slot : AttachmentSlot.values()) {
            ItemStack mounted = SuSyAttachmentData.getAttachment(gun, slot);
            if (mounted != null && !supportsAttachment(slot, mounted)) {
                ItemStack removed = SuSyAttachmentData.removeAttachment(gun, slot);
                if (removed != null) {
                    changed = true;
                    if (!player.inventory.addItemStackToInventory(removed)) {
                        player.dropItem(removed, false);
                    }
                }
            }
        }
        if (changed) {
            player.inventory.markDirty();
            if (player.openContainer != null) {
                player.openContainer.detectAndSendChanges();
            }
        }
        return changed;
    }

    public AttachmentStats getStats(ItemStack stack) {
        return getStats(stack, false);
    }

    public AttachmentStats getStats(ItemStack stack, boolean crouching) {
        AttachmentStats stats = getBaseStats().apply(SuSyAttachmentData.getModifiers(stack, crouching, this));
        SuSyAttachmentBehaviour optic = getMountedBehaviour(stack, AttachmentSlot.TOP);
        if (optic != null && optic.hasZoomLevels()) {
            return stats.withZoom(optic.getZoomLevel(getZoomIndex(stack)));
        }
        return stats;
    }

    public boolean hasVariableZoom(ItemStack gun) {
        SuSyAttachmentBehaviour optic = getMountedBehaviour(gun, AttachmentSlot.TOP);
        return optic != null && optic.hasVariableZoom();
    }

    public int getZoomIndex(ItemStack gun) {
        SuSyAttachmentBehaviour optic = getMountedBehaviour(gun, AttachmentSlot.TOP);
        if (optic == null || !optic.hasZoomLevels()) {
            return 0;
        }
        NBTTagCompound tag = gun.getTagCompound();
        int idx = tag != null && tag.hasKey(NBT_ZOOM_INDEX) ? tag.getInteger(NBT_ZOOM_INDEX) : 0;
        return MathHelper.clamp(idx, 0, optic.getZoomLevelCount() - 1);
    }

    public float cycleZoom(EntityPlayer player, ItemStack gun, int delta, boolean wrap) {
        SuSyAttachmentBehaviour optic = getMountedBehaviour(gun, AttachmentSlot.TOP);
        if (optic == null || !optic.hasVariableZoom()) {
            return -1f;
        }
        int count = optic.getZoomLevelCount();
        int current = getZoomIndex(gun);
        int next = wrap ? Math.floorMod(current + delta, count) : MathHelper.clamp(current + delta, 0, count - 1);
        float zoom = optic.getZoomLevel(next);
        if (next != current) {
            getOrCreateTag(gun).setInteger(NBT_ZOOM_INDEX, next);
            if (player != null) {
                player.sendStatusMessage(new TextComponentTranslation("susy.gun.zoom_level",
                        String.format(Locale.ROOT, "%.1f", zoom)), true);
            }
        }
        return zoom;
    }

    public boolean hasLaserEmitter(ItemStack gun) {
        if (gun == null || gun.isEmpty()) {
            return false;
        }
        for (AttachmentSlot slot : AttachmentSlot.values()) {
            SuSyAttachmentBehaviour behavior = getMountedBehaviour(gun, slot);
            if (behavior != null && behavior.isLaserEmitter()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasGrenadeLauncher(ItemStack gun) {
        SuSyAttachmentBehaviour behavior = getMountedBehaviour(gun, AttachmentSlot.UNDERSIDE);
        return behavior != null && behavior.isUnderbarrelLauncher();
    }

    public boolean isSuppressed(ItemStack gun) {
        SuSyAttachmentBehaviour behavior = getMountedBehaviour(gun, AttachmentSlot.MUZZLE);
        return behavior != null && behavior.isSuppressed();
    }

    public SuSyAttachmentBehaviour.VisionMode getOpticVisionMode(ItemStack gun) {
        SuSyAttachmentBehaviour optic = getMountedBehaviour(gun, AttachmentSlot.TOP);
        return optic != null ? optic.getVisionMode() : SuSyAttachmentBehaviour.VisionMode.NONE;
    }

    /** Vanilla hitbox heights are 1.8 standing and 1.65 sneaking; a crawling player stays below this */
    private static final double CRAWLING_BOX_HEIGHT = 1.5;
    /** Vanilla eye heights are 1.62 standing and 1.54 sneaking; a crawling player looks out from lower */
    private static final float CRAWLING_EYE_HEIGHT = 1.0f;

    public static boolean isBraced(EntityPlayer player) {
        if (player.isSneaking()) return true;
        double boxHeight = player.getEntityBoundingBox().maxY - player.getEntityBoundingBox().minY;
        return boxHeight < CRAWLING_BOX_HEIGHT || player.getEyeHeight() < CRAWLING_EYE_HEIGHT;
    }

    // magazine

    public int getAmmo(ItemStack stack) {
        if (maxMagazineSize <= 0) return Integer.MAX_VALUE;
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(NBT_AMMO)) return 0;
        return tag.getInteger(NBT_AMMO);
    }

    public boolean isFull(ItemStack stack) {
        if (!stack.hasTagCompound()) return false;
        NBTTagCompound tag = stack.getTagCompound();
        if (!tag.hasKey(NBT_AMMO) || !tag.hasKey(NBT_MAGAZINE_SIZE)) return false;
        return tag.getInteger(NBT_MAGAZINE_SIZE) <= 0 || getAmmo(stack) >= tag.getInteger(NBT_MAGAZINE_SIZE);
    }

    public boolean consumeRound(ItemStack stack) {
        if (maxMagazineSize <= 0) return true;
        int ammo = getAmmo(stack);
        if (ammo <= 0) return false;
        getOrCreateTag(stack).setInteger(NBT_AMMO, ammo - 1);
        return true;
    }

    public void reload(EntityPlayer player, ItemStack gun, ItemStack magazine) {
        if (!magazine.hasTagCompound()) return;
        NBTTagCompound magTag = magazine.getTagCompound();
        SuSyGunBehavior gunBehavior = SuSyMetaItems.getGunBehaviour(gun);
        if (!(gunBehavior.getReloadMode() == GunReloadMode.INTEGRAL_MAGAZINE ||
                gunBehavior.getReloadMode() == GunReloadMode.STRIPPER_CLIP)) {
            if (!magTag.hasKey(NBT_AMMO) || !magTag.hasKey(NBT_AMMO_TYPE) || !magTag.hasKey(NBT_CALIBER)) return;
            if (GunMagazineBehavior.getMagBehavior(magazine) == null) return;
            GunMagazineBehavior magBehavior = GunMagazineBehavior.getMagBehavior(magazine);
            int ammo = magTag.getInteger(NBT_AMMO);
            String caliber = magTag.getString(NBT_CALIBER);
            if (SuSyMetaItems.getGunBehaviour(gun) == null) return;
            if (!SuSyMetaItems.getGunBehaviour(gun).getCaliber().equals(caliber)) return;
            unload(player, gun);
            String ammoType = magTag.getString(NBT_AMMO_TYPE);
            NBTTagCompound gunTag = getOrCreateTag(gun);
            gunTag.setInteger(NBT_AMMO, ammo);
            gunTag.setString(NBT_AMMO_TYPE, ammoType);
            gunTag.setInteger(NBT_MAGAZINE_SIZE, magBehavior.getMaxCapacity());
            magazine.shrink(1);
        } else if (gunBehavior.getReloadMode() == GunReloadMode.STRIPPER_CLIP) {
            if (!magTag.hasKey(NBT_CALIBER)) return;
            if (!magTag.getString(NBT_CALIBER).equals(gunBehavior.getCaliber())) return;
            unload(player, gun);
            NBTTagCompound gunTag = getOrCreateTag(gun);
            gunTag.setInteger(NBT_AMMO, STRIPPER_CLIP_SIZE);
            gunTag.setString(NBT_AMMO_TYPE, FULL_METAL_JACKET.name);
            gunTag.setInteger(NBT_MAGAZINE_SIZE, gunBehavior.getMaxMagazineSize());
            magazine.shrink(1);
        } else {
            if (!magTag.hasKey(NBT_CALIBER)) return;
            if (!magTag.getString(NBT_CALIBER).equals(gunBehavior.getCaliber())) return;
            String ammoType = FULL_METAL_JACKET.name;
            if (magTag.hasKey(NBT_AMMO_TYPE)) {
                ammoType = magTag.getString(NBT_AMMO_TYPE);
            }
            NBTTagCompound gunTag = getOrCreateTag(gun);
            if (gunTag.hasKey(NBT_AMMO_TYPE)) {
                if (!gunTag.getString(NBT_AMMO_TYPE).equals(ammoType)) return;
            }

            int currentAmmo = gunBehavior.getAmmo(gun);
            int ammo = magazine.getCount() + currentAmmo;
            if (ammo > gunBehavior.getMaxMagazineSize()) ammo = gunBehavior.getMaxMagazineSize();
            gunTag.setInteger(NBT_AMMO, ammo);
            gunTag.setString(NBT_AMMO_TYPE, ammoType);
            gunTag.setInteger(NBT_MAGAZINE_SIZE, gunBehavior.getMaxMagazineSize());
            magazine.shrink(gunBehavior.getMaxMagazineSize() - currentAmmo);
        }
    }

    public void unload(EntityPlayer player, ItemStack gun) {
        if (!gun.hasTagCompound()) return;
        NBTTagCompound gunTag = gun.getTagCompound();
        SuSyGunBehavior gunBehavior = SuSyMetaItems.getGunBehaviour(gun);
        if (gunBehavior == null) return;
        if (gunBehavior.getReloadMode() != GunReloadMode.INTEGRAL_MAGAZINE &&
                gunBehavior.getReloadMode() != GunReloadMode.STRIPPER_CLIP) {
            if (!gunTag.hasKey(NBT_AMMO) || !gunTag.hasKey(NBT_AMMO_TYPE) || !gunTag.hasKey(NBT_MAGAZINE_SIZE)) return;
            String caliber = gunBehavior.getCaliber();
            int ammo = gunTag.getInteger(NBT_AMMO);
            String ammoType = gunTag.getString(NBT_AMMO_TYPE);
            int magSize = gunTag.getInteger(NBT_MAGAZINE_SIZE);
            if (gunBehavior.getReloadMode() != GunReloadMode.BELT || ammo > 0) {
                ItemStack mag = GunMagazineBehavior.getMagFromSize(magSize);
                if (mag == null) return;
                NBTTagCompound magTag = getOrCreateTag(mag);
                if (ammo > 0) {
                    magTag.setString(NBT_CALIBER, caliber);
                    magTag.setString(NBT_AMMO_TYPE, ammoType);
                }
                magTag.setInteger(NBT_AMMO, ammo);

                if (!player.inventory.addItemStackToInventory(mag)) {
                    EntityItem dropped = new EntityItem(player.world, player.posX, player.posY, player.posZ, mag);
                    player.world.spawnEntity(dropped);
                }
            }
            gunTag.removeTag(NBT_AMMO_TYPE);
            gunTag.removeTag(NBT_AMMO);
            gunTag.removeTag(NBT_MAGAZINE_SIZE);
        } else {
            if (!gunTag.hasKey(NBT_AMMO)) return;
            String caliber = gunBehavior.getCaliber();
            int ammo = gunTag.getInteger(NBT_AMMO);
            if (ammo == 0) return;
            ItemStack bullet = GunMagazineBehavior.getBulletFromCaliber(caliber, ammo);
            if (bullet == null) return;
            if (!player.inventory.addItemStackToInventory(bullet)) {
                EntityItem dropped = new EntityItem(player.world, player.posX, player.posY, player.posZ, bullet);
                player.world.spawnEntity(dropped);
            }
            gunTag.removeTag(NBT_AMMO_TYPE);
            gunTag.removeTag(NBT_AMMO);
            gunTag.removeTag(NBT_MAGAZINE_SIZE);
        }
    }

    public static NBTTagCompound getOrCreateTag(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        return tag;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack itemStack) {
        NBTTagCompound tag = itemStack.getTagCompound();
        if (tag == null) return 0;
        if (!tag.hasKey(NBT_AMMO) || !tag.hasKey(NBT_MAGAZINE_SIZE)) return 0;
        if (tag.getInteger(NBT_MAGAZINE_SIZE) <= 0) return 0;
        return (double) tag.getInteger(NBT_AMMO) / tag.getInteger(NBT_MAGAZINE_SIZE);
    }

    @Override
    public boolean showEmptyBar(ItemStack itemStack) {
        return false;
    }

    /// Simulates penetration falloff with distance
    public static double getPenetrationFromDistance(double penetration, double distance) {
        if (penetration <= 0) return 0;
        // the numbers are purely arbitrary, selected to give something that feels right
        // starts going wacky above ~210 penetration
        double base = 1 + 1.3 / penetration;
        double exponent1 = 0.0145 * penetration * penetration - 0.09 * penetration - 6.2;
        double exponent2 = distance / (1.1 + 0.6 * Math.pow(penetration, 0.5263));
        return Math.max(-Math.pow(base, exponent1 + exponent2) + Math.pow(base, exponent1) + penetration, 0);
    }

    /// Fires a single bullet from the specified position
    public void fire(World world, EntityLivingBase shooter, Vec3d firePos, double yaw, double pitch,
                     SuSyAmmoType ammoType,
                     float damage) {
        if (world.isRemote) return;
        Vec3d currentPos = firePos;
        Vec3d oldPos = currentPos;
        yaw = yaw % 360;

        double bulletCheckSpeed = 1.0; // distance between checked spots

        // projections of the total speed onto the X, Y and Z axes
        double motionY = MathHelper.sin((float) (-pitch * 0.0174532922)) * bulletCheckSpeed;
        double motionX = -MathHelper.sin((float) (yaw * 0.0174532922)) *
                MathHelper.cos((float) (-pitch * 0.0174532922)) * bulletCheckSpeed;
        double motionZ = MathHelper.cos((float) (yaw * 0.0174532922)) *
                MathHelper.cos((float) (-pitch * 0.0174532922)) * bulletCheckSpeed;
        int i = 0;
        // total number of iterations is limited
        while (i < 2000) {
            currentPos = new Vec3d(currentPos.x + motionX, currentPos.y + motionY, currentPos.z + motionZ);
            motionX *= (1 - muzzleVelocity * 0.000001); // air resistance (tm)
            motionY -= 2 * (bulletCheckSpeed / muzzleVelocity); // gravity dropoff (tm)
            motionZ *= (1 - muzzleVelocity * 0.000001);
            boolean onBlockHitDone = false;
            if (DEBUG_TRAJECTORY) {
                spawnWorkingParticles(world, currentPos); // debug, spawns particles in checked spots
            }
            if (i > 3) {
                ammoType.spawnParticles(world, oldPos, currentPos, i / 10);
            }
            // check if we hit any blocks
            RayTraceResult rayTraceResult = world.rayTraceBlocks(oldPos, currentPos, false, true, false);
            List<EntityLivingBase> potentialHitEntities = world.getEntitiesWithinAABB(EntityLivingBase.class,
                    new AxisAlignedBB(oldPos, currentPos)); // check for entities that could have been hit in the BB
                                                            // between old and new pos
            if (!potentialHitEntities.isEmpty()) {
                for (EntityLivingBase potentialHitEntity : potentialHitEntities) {
                    if (potentialHitEntity != shooter || i > 1) { // prevent hitting yourself initially
                        RayTraceResult entityRTR = potentialHitEntity.getEntityBoundingBox().calculateIntercept(oldPos,
                                currentPos);
                        // this is used to check if the entity was actually hit and find the exact hit position
                        if (entityRTR != null) {
                            // check for obstructing blocks to prevent shooting through walls
                            RayTraceResult finalRTR = world.rayTraceBlocks(oldPos, entityRTR.hitVec);
                            if (finalRTR == null) {
                                ammoType.onEntityHit(world, potentialHitEntity, entityRTR.hitVec);
                                double penetration = getPenetrationFromDistance(
                                        this.getPenetration() * ammoType.penetrationMultiplier, i);
                                EntityEquipmentSlot hitBodyPart = getHitBodyPart(potentialHitEntity, entityRTR.hitVec);
                                float hitDamage = damage * (float) ammoType.damageMultiplier *
                                        damageMultiplierFromBodypart(hitBodyPart);
                                // TODO distance falloff for damage
                                potentialHitEntity.attackEntityFrom(new SuSyBulletDamageSource("bullet",
                                        penetration, ammoType, shooter, hitBodyPart), hitDamage);
                            } else {
                                onBlockHitDone = true;
                                ammoType.onBlockHit(world, finalRTR, finalRTR.getBlockPos());
                                break;
                            }
                        }
                    }
                }
            }

            if (rayTraceResult != null && !onBlockHitDone) {
                ammoType.onBlockHit(world, rayTraceResult, rayTraceResult.getBlockPos().offset(rayTraceResult.sideHit));
                break;
            }
            oldPos = currentPos;
            i++;
        }
    }

    public static Vec3d fireOrigin(EntityPlayer player, EnumHand hand, boolean aim) {
        return fireOrigin(player, hand, aim ? 1.0f : 0.0f, player.posX, player.posY, player.posZ, player.rotationYaw);
    }

    public static Vec3d fireOrigin(EntityPlayer player, EnumHand hand, boolean aim,
                                   double baseX, double baseY, double baseZ, float yawDegrees) {
        return fireOrigin(player, hand, aim ? 1.0f : 0.0f, baseX, baseY, baseZ, yawDegrees);
    }

    public static Vec3d fireOrigin(EntityPlayer player, EnumHand hand, float aimProgress,
                                   double baseX, double baseY, double baseZ, float yawDegrees) {
        return fireOrigin(player.getPrimaryHand(), hand, aimProgress, baseX, baseY, baseZ, player.getEyeHeight(),
                yawDegrees);
    }

    static Vec3d fireOrigin(EnumHandSide primaryHand, EnumHand hand, float aimProgress,
                            double baseX, double baseY, double baseZ, double eyeHeight, float yawDegrees) {
        float clampedAim = MathHelper.clamp(aimProgress, 0.0f, 1.0f);
        double offsetScale = 1.0D - clampedAim;
        double handXOffset = 0.0;
        double handZOffset = 0.0;

        if (offsetScale > 0.0D) {
            double yawRad = (yawDegrees % 360.0) * 0.0174532922;
            handXOffset = -0.35 * offsetScale * MathHelper.cos((float) yawRad);
            handZOffset = -0.35 * offsetScale * MathHelper.sin((float) yawRad);

            if (primaryHand == EnumHandSide.LEFT) {
                handXOffset *= -1;
                handZOffset *= -1;
            }
            if (hand == EnumHand.OFF_HAND) {
                handXOffset *= -1;
                handZOffset *= -1;
            }
        }

        return new Vec3d(baseX + handXOffset, baseY + eyeHeight, baseZ + handZOffset);
    }

    public void shootOnce(EntityPlayer player, EnumHand hand, ItemStack stack, boolean aim) {
        SuSyAmmoType ammoType = getCurrentAmmoType(stack);
        if (ammoType == null)
            ammoType = FULL_METAL_JACKET;
        AttachmentStats stats = getStats(stack, isBraced(player));
        Vec3d origin = fireOrigin(player, hand, aim);

        Random random = player.getRNG();
        double currentSpeed = Math.sqrt(Math.pow(player.posX - player.prevPosX, 2) +
                Math.pow(player.posY - player.prevPosY, 2) + Math.pow(player.posZ - player.prevPosZ, 2));
        double spreadModifier = 100 * currentSpeed;

        if (aim) {
            spreadModifier -= 0.5;
        } else if (player.isSneaking()) {
            spreadModifier -= 0.15;
        }

        if (player.isSprinting()) {
            spreadModifier += 1;
        }

        for (int i = 0; i < ammoType.numPellets; i++) {
            double yawOffset = Math.clamp(random.nextGaussian(), -2, 2) * stats.getSpread() / 2 *
                    Math.max(0.1, 1 + spreadModifier);
            double pitchOffset = Math.clamp(random.nextGaussian(), -2, 2) * stats.getSpread() / 2 *
                    Math.max(0.1, 1 + spreadModifier);

            fire(player.getEntityWorld(), player,
                    origin,
                    player.rotationYaw + yawOffset, player.rotationPitch + pitchOffset, ammoType,
                    stats.getDamage());
        }
    }

    public EntityEquipmentSlot getHitBodyPart(EntityLivingBase entity, Vec3d hitVec) {
        double height = Math.max(0.0001, entity.getEntityBoundingBox().maxY - entity.getEntityBoundingBox().minY);
        double relativePos = (hitVec.y - entity.getEntityBoundingBox().minY) / height;
        if (relativePos >= 0.85) return EntityEquipmentSlot.HEAD;
        if (relativePos >= 0.55) return EntityEquipmentSlot.CHEST;
        if (relativePos >= 0.25) return EntityEquipmentSlot.LEGS;
        return EntityEquipmentSlot.FEET;
    }

    public static float damageMultiplierFromBodypart(EntityEquipmentSlot part) {
        return switch (part) {
            case HEAD -> 1.5f;
            case LEGS -> 0.9f;
            case FEET -> 0.8f;
            default -> 1f;
        };
    }

    public boolean fireUnderbarrel(EntityPlayer player, EnumHand hand, ItemStack stack, boolean aim) {
        if (player == null || player.world.isRemote || !hasGrenadeLauncher(stack)) {
            return false;
        }
        if (!player.capabilities.isCreativeMode) {
            boolean consumed = false;
            for (int i = 0; i < player.inventory.mainInventory.size(); i++) {
                ItemStack invStack = player.inventory.mainInventory.get(i);
                if (!invStack.isEmpty() && SuSyMetaItems.GRENADE_40MM.isItemEqual(invStack)) {
                    invStack.shrink(1);
                    player.inventory.markDirty();
                    consumed = true;
                    break;
                }
            }
            if (!consumed) {
                player.sendStatusMessage(new TextComponentTranslation("susy.gun.underbarrel.no_ammo"), true);
                return false;
            }
        }
        fire(player.getEntityWorld(), player, fireOrigin(player, hand, aim),
                player.rotationYaw, player.rotationPitch, GRENADE_40MM_AMMO, 14f);
        return true;
    }

    public SuSyAmmoType getCurrentAmmoType(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey(NBT_AMMO_TYPE)) {
            String name = tag.getString(NBT_AMMO_TYPE);
            for (SuSyAmmoType type : ammoTypes) {
                if (name.equals(type.name.toLowerCase(Locale.ROOT))) {
                    return type;
                }
            }
        }
        return null;
    }

    // fire modes

    public GunFireMode getSelectedMode(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey(NBT_FIRE_MODE)) {
            int index = tag.getInteger(NBT_FIRE_MODE);
            if (index >= 0 && index < fireModes.size()) {
                return fireModes.get(index);
            }
        }
        return fireModes.get(0);
    }

    public void cycleMode(EntityPlayer player, ItemStack stack) {
        if (fireModes.size() <= 1) return;
        NBTTagCompound tag = getOrCreateTag(stack);
        int current = tag.getInteger(NBT_FIRE_MODE);
        int next = (current + 1) % fireModes.size();
        tag.setInteger(NBT_FIRE_MODE, next);
        player.sendMessage(new TextComponentTranslation(
                "susy.gun.fire_mode." + fireModes.get(next).name().toLowerCase(Locale.ROOT)));
    }

    // item behavior

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        return ActionResult.newResult(EnumActionResult.PASS, player.getHeldItem(hand));
    }

    @Override
    public ModularPanel buildUI(PlayerInventoryGuiData guiData, PanelSyncManager syncManager, UISettings settings) {
        ejectUnsupportedAttachments(guiData.getPlayer(), guiData.getUsedItemStack());
        // the stats follow the slots: the supplier is read again whenever the screen refreshes them
        return SuSyAttachmentUI.builder(guiData::getUsedItemStack, guiData.getPlayer(),
                crouching -> getStats(guiData.getUsedItemStack(), crouching), syncManager)
                .changeable(attachmentSlots)
                .attachmentFilter(this::supportsAttachment)
                .build();
    }

    @Override
    public ModularUI createUI(PlayerInventoryHolder holder, EntityPlayer entityPlayer) {
        return null;
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        lines.add(I18n.format("susy.gun.tooltip.damage",
                String.format(Locale.ROOT, "%.2f", getStats(itemStack).getDamage())));
        lines.add(I18n.format("susy.gun.tooltip.caliber", I18n.format("susy.caliber." + caliber)));
        if (itemStack.hasTagCompound()) {
            NBTTagCompound tag = itemStack.getTagCompound();
            if (!tag.hasKey(NBT_AMMO) || tag.getInteger(NBT_AMMO) <= 0) {
                lines.add(I18n.format("susy.gun.tooltip.empty"));
            } else {
                if (tag.hasKey(NBT_MAGAZINE_SIZE)) {
                    lines.add(I18n.format(tag.getInteger(NBT_AMMO) + "/" + tag.getInteger(NBT_MAGAZINE_SIZE)));
                }
                if (tag.hasKey(NBT_AMMO_TYPE)) {
                    lines.add(I18n.format("susy.gun.tooltip.bullet_type",
                            I18n.format("susy.ammo_type." + tag.getString(NBT_AMMO_TYPE))));
                }
            }
        }
        List<String> mounted = new ArrayList<>();
        for (AttachmentSlot slot : AttachmentSlot.values()) {
            ItemStack att = getMountedAttachment(itemStack, slot);
            if (att != null) {
                mounted.add("  " + I18n.format("susy.gui.gun_attachments.slot." + slot.getSerializedName()) +
                        ": " + att.getDisplayName());
            }
        }
        if (!mounted.isEmpty()) {
            lines.add(I18n.format("susy.gun.tooltip.attachments.header"));
            lines.addAll(mounted);
        }
        lines.add(I18n.format("susy.gun.fire_mode." + getSelectedMode(itemStack).name().toLowerCase(Locale.ROOT)));
        if (fireModes.size() > 1) {
            lines.add(I18n.format("susy.gun.tooltip.switch_mode",
                    SuSyKeyBind.CYCLE_FIRE_MODE.toMinecraft().getDisplayName()));
        }
        if (!attachmentSlots.isEmpty()) {
            lines.add(I18n.format("susy.gun.tooltip.attachments",
                    SuSyKeyBind.OPEN_ATTACHMENTS.toMinecraft().getDisplayName()));
        }
        if (hasVariableZoom(itemStack)) {
            lines.add(I18n.format("susy.gun.tooltip.cycle_zoom",
                    SuSyKeyBind.CYCLE_ZOOM.toMinecraft().getDisplayName()));
        }
        if (hasGrenadeLauncher(itemStack)) {
            lines.add(I18n.format("susy.gun.tooltip.underbarrel",
                    SuSyKeyBind.FIRE_UNDERBARREL.toMinecraft().getDisplayName()));
        }
    }

    public static final class Builder {

        private final double muzzleVelocity;
        private final double spread;
        private final float damage;
        private final int cooldownTicks;
        private int burstCount = 1;
        private int burstIntervalTicks = 1;
        private int minMagazineSize = 0;
        private int maxMagazineSize = 0;
        private int reloadTicks = 0;
        private final String caliber;
        private float recoilStrength = 0;
        private final List<GunFireMode> modes = new ArrayList<>();
        private GunReloadMode reloadMode = GunReloadMode.MAGAZINE;
        private double aimTime = 0;
        private double penetration = 0;
        private final Set<AttachmentSlot> attachmentSlots = EnumSet.allOf(AttachmentSlot.class);
        private final Map<AttachmentSlot, Set<AttachmentMountType>> slotMountTypes = new EnumMap<>(
                AttachmentSlot.class);

        private Builder(double muzzleVelocity, double spread, float damage, int cooldownTicks, String caliber) {
            this.muzzleVelocity = muzzleVelocity;
            this.spread = spread;
            this.damage = damage;
            this.cooldownTicks = cooldownTicks;
            this.caliber = caliber;
        }

        public Builder burst(int count, int intervalTicks) {
            this.burstCount = count;
            this.burstIntervalTicks = intervalTicks;
            return this;
        }

        public Builder modes(GunFireMode... fireModes) {
            this.modes.clear();
            Collections.addAll(this.modes, fireModes);
            return this;
        }

        public Builder magazine(int minSize, int maxSize, int reloadTicks) {
            this.minMagazineSize = minSize;
            this.maxMagazineSize = maxSize;
            this.reloadTicks = reloadTicks;
            return this;
        }

        public Builder setReloadMode(GunReloadMode mode) {
            this.reloadMode = mode;
            return this;
        }

        public Builder setRecoil(float recoil) {
            this.recoilStrength = recoil;
            return this;
        }

        public Builder aimTime(double aimTime) {
            this.aimTime = aimTime;
            return this;
        }

        public Builder setPenetration(double penetration) {
            this.penetration = penetration;
            return this;
        }

        // attachment
        public Builder attachments(AttachmentSlot... slots) {
            this.attachmentSlots.clear();
            this.slotMountTypes.clear();
            for (AttachmentSlot slot : slots) {
                this.attachmentSlots.add(Objects.requireNonNull(slot, "slot"));
            }
            return this;
        }

        public Builder mount(AttachmentSlot slot, AttachmentMountType... types) {
            Objects.requireNonNull(slot, "slot");
            if (types == null || types.length == 0) {
                throw new IllegalArgumentException("mount types must not be empty");
            }
            this.attachmentSlots.add(slot);
            EnumSet<AttachmentMountType> allowed = EnumSet.noneOf(AttachmentMountType.class);
            for (AttachmentMountType type : types) {
                allowed.add(Objects.requireNonNull(type, "mountType"));
            }
            this.slotMountTypes.put(slot, allowed);
            return this;
        }

        public SuSyGunBehavior build() {
            List<GunFireMode> resolvedModes = new ArrayList<>(modes);
            if (resolvedModes.isEmpty()) {
                resolvedModes.add(burstCount > 1 ? GunFireMode.BURST : GunFireMode.SEMI_AUTO);
            }
            return new SuSyGunBehavior(muzzleVelocity, spread, damage, cooldownTicks, resolvedModes,
                    burstCount, burstIntervalTicks, minMagazineSize, maxMagazineSize, reloadTicks, caliber, reloadMode,
                    recoilStrength, aimTime, penetration, attachmentSlots, slotMountTypes);
        }
    }

    @SideOnly(Side.CLIENT)
    public void spawnWorkingParticles(World world, Vec3d pos) { // temp debug, will be removed
        SusyParticleFlame spark = new SusyParticleFlame(world,
                pos.x, pos.y, pos.z,
                0, 0, 0);
        Minecraft.getMinecraft().effectRenderer.addEffect(spark);
    }

    public enum GunReloadMode {
        MAGAZINE,
        INTEGRAL_MAGAZINE,
        BELT,
        STRIPPER_CLIP

    }

    public static final SuSyAmmoType FULL_METAL_JACKET = new SuSyAmmoType(1.0, 1.0, 0.5, 1, "full_metal_jacket");
    public static final SuSyAmmoType HOLLOW_POINT = new SuSyAmmoType(1.1, 1.0, 1.0, 1, "hollow_point");
    public static final SuSyAmmoType ARMOR_PIERCING = new SuSyAmmoType(1.0, 3.0, 0.3, 1, "armor_piercing");
    public static final SuSyAmmoType SABOT = new SuSyAmmoType(0.1, 10.0, 0.95, 1, "sabot");
    public static final SuSyAmmoType BUCKSHOT = new SuSyAmmoType(0.5, 0.2, 1.0, 9, "buckshot");
    public static final SuSyAmmoType RED_TRACER = new TracerBullet(1.0, 1.0, 0.5, 1, 0.1f, 0.1f, "red_tracer");
    public static final SuSyAmmoType GREEN_TRACER = new TracerBullet(1.0, 1.0, 0.5, 0.1f, 1, 0.1f, "green_tracer");
    public static final SuSyAmmoType BLUE_TRACER = new TracerBullet(1.0, 1.0, 0.5, 0.1f, 0.1f, 1, "blue_tracer");
    public static final SuSyAmmoType INCENDIARY = new IncendiaryBullet(1.5, 0.9, "incendiary");
    public static final SuSyAmmoType ARMOR_PIERCING_INCENDIARY = new IncendiaryBullet(1.5, 2.5,
            "armor_piercing_incendiary");
    public static final SuSyAmmoType ARMOR_PIERCING_EXPLOSIVE = new ExplosiveBullet(1.0, 2.5,
            "armor_piercing_explosive");
    public static final SuSyAmmoType GRENADE_40MM_AMMO = new ExplosiveBullet(1.0, 1.0, 3, "grenade_40mm");

    public static final List<SuSyAmmoType> ammoTypes = new ArrayList<>(java.util.Arrays.asList(
            FULL_METAL_JACKET, // gray
            HOLLOW_POINT, // white
            ARMOR_PIERCING, // black
            SABOT, // purple
            BUCKSHOT, // aqua
            RED_TRACER, // pink
            GREEN_TRACER, // green
            BLUE_TRACER, // blue
            INCENDIARY, // yellow
            ARMOR_PIERCING_INCENDIARY, // orange
            ARMOR_PIERCING_EXPLOSIVE // red
    ));

    /// generic umbrella for all pre-metal cartridge firearms
    public static final String CALIBER_PAPER_CARTRIDGE = "paper_cartridge";

    /// .45 ACP (black powder)
    public static final String CALIBER_11x24_BP = "11x24mm_bp";
    /// .50-70 Government (black powder)
    public static final String CALIBER_13x45_BP = "13x45mmR_bp";
    /// 12-gauge shotgun (black powder)
    public static final String CALIBER_18_SHOTGUN_BP = "18mm_shotgun_bp";

    /// .45 ACP
    public static final String CALIBER_11x24 = "11x24mm";
    /// 7.62x51mm NATO, .308 Winchester, .30-06 Springfield, 7.62x54mmR, 7.92x57mm, etc
    public static final String CALIBER_7_5x55 = "7.5x55mm";
    /// 12-gauge shotgun
    public static final String CALIBER_18_SHOTGUN = "18mm_shotgun";

    /// FN 5.7x28
    public static final String CALIBER_5_7x30 = "5.7x30mm";
    /// 5.56x45mm NATO, 5.45x39mm
    public static final String CALIBER_5_5x45 = "5.5x45mm";
    /// .338 Lapua/Norma Magnum
    public static final String CALIBER_8_6x70 = "8.6x70mm";

    /// .50 AE
    public static final String CALIBER_13x30 = "13x30mm";
    /// .50 BMG
    public static final String CALIBER_13x100 = "13x100mm";

    /// .277 Fury
    public static final String CALIBER_6_8x50 = "6.8x50mm";

    public static final List<String> calibers = new ArrayList<>(Arrays.asList(
            CALIBER_PAPER_CARTRIDGE,
            CALIBER_11x24_BP,
            CALIBER_13x45_BP,
            CALIBER_18_SHOTGUN_BP,
            CALIBER_11x24,
            CALIBER_7_5x55,
            CALIBER_18_SHOTGUN,
            CALIBER_5_7x30,
            CALIBER_5_5x45,
            CALIBER_8_6x70,
            CALIBER_13x30,
            CALIBER_13x100,
            CALIBER_6_8x50));
}
