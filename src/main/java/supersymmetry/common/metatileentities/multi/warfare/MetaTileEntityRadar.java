package supersymmetry.common.metatileentities.multi.warfare;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.Constants;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import gregtech.api.GTValues;
import gregtech.api.capability.IEnergyContainer;
import gregtech.api.capability.impl.EnergyContainerList;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.SlotWidget;
import gregtech.api.items.metaitem.MetaItem.MetaValueItem;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.pattern.PatternMatchContext;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.items.MetaItems;
import supersymmetry.api.items.PartItemStackHandler;
import supersymmetry.api.warfare.machines.ISensor;
import supersymmetry.api.warfare.ownership.IOwnedMachine;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.api.warfare.sensors.ContactTracker;
import supersymmetry.api.warfare.sensors.Detection;
import supersymmetry.api.warfare.sensors.DetectionChannelRegistry;
import supersymmetry.api.warfare.sensors.SensorContact;
import supersymmetry.api.warfare.sensors.SensorProfile;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.api.warfare.simulation.PlanetSimulation;
import supersymmetry.client.renderer.textures.SusyTextures;
import supersymmetry.common.warfare.simulations.Simulations;

/**
 * Server-side radar sensor multiblock.
 * <p>
 * The radar registers with the dimension's {@link PlanetSimulation} while formed and powered,
 * scans on its own cadence and keeps a transient server-side contact picture. Detection geometry
 * and channel rules stay in the simulation; this machine only provides its position/profile,
 * lifecycle and consumes returned detections. Contacts and sensor registration are never
 * serialized.
 */
public class MetaTileEntityRadar extends MultiblockWithDisplayBase implements IOwnedMachine, ISensor {

    private static final String TAG_OWNERSHIP = "Ownership";
    private static final String TAG_RADAR_RANGE = "RadarRange";
    private static final String TAG_EMITTER_INVENTORY = "EmitterInventory";
    private static final String TAG_SENSOR_INVENTORY = "SensorInventory";
    private static final double DEFAULT_RADAR_RANGE = 10000.0D;
    private static final long SCAN_INTERVAL_TICKS = 20L;
    private static final int SEA_LEVEL = 64;
    private static final int MAX_ALTITUDE = 256;
    /** Placeholder balance value; effective radar sensitivity is this times 4^sensorTier. */
    private static final float BASE_RADAR_SENSITIVITY = 1.0F;

    private Ownership ownership = Ownership.NONE;
    private double radarRange = DEFAULT_RADAR_RANGE;
    private int emitterTier;
    private int sensorTier;
    private double heightRangeMultiplier;
    private double emitterRangeMultiplier;
    private double effectiveRadarRange;
    private float radarSensitivity;
    private SensorProfile sensorProfile = SensorProfile.empty();
    private int profileY = Integer.MIN_VALUE;

    private IEnergyContainer energyContainer = new EnergyContainerList(new ArrayList<>());
    private @Nullable PlanetSimulation registeredSimulation;
    private boolean radarActive;
    private long nextScanTick = -1L;
    private long lastScanTick = -1L;

    private final PartItemStackHandler emitterInventory;
    private final PartItemStackHandler sensorInventory;
    private final RadarContactTracker contacts = new RadarContactTracker();

    public MetaTileEntityRadar(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
        this.emitterInventory = new PartItemStackHandler(this, 1, 1,
                MetaTileEntityRadar::isEmitterItem, this::onPartInventoryChanged);
        this.sensorInventory = new PartItemStackHandler(this, 1, 1,
                MetaTileEntityRadar::isSensorItem, this::onPartInventoryChanged);
        refreshSensorProfile();
    }

    @Override
    protected void updateFormedValid() {
        if (getWorld() == null || getWorld().isRemote) {
            return;
        }
        if (getPos() != null && getPos().getY() != profileY) {
            refreshSensorProfile();
        }
        if (sensorProfile.isEmpty() || !canAffordScan()) {
            deactivateRadar();
            return;
        }

        PlanetSimulation simulation = Simulations.get(getWorld());
        if (simulation == null) {
            deactivateRadar();
            return;
        }

        if (!radarActive || registeredSimulation != simulation) {
            activateRadar(simulation);
        }

        long now = GlobalClock.getTime();
        if (now < nextScanTick) {
            return;
        }

        if (!consumeScanPower()) {
            deactivateRadar();
            return;
        }
        List<Detection> detections = simulation.scanSensor(this);
        contacts.update(detections);
        lastScanTick = now;
        nextScanTick += SCAN_INTERVAL_TICKS;
        if (nextScanTick <= now) {
            nextScanTick = computeNextScanTick(now);
        }
    }

    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("AAAAAAA", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("AACCCAA", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("ACCCCCA", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("ACCCCCA", "   C   ", "CCCCCCC", "   C   ", "CCCCCCC", "   C   ", "CCCCCCC")
                .aisle("ACCCCCA", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("AACSCAA", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("AAAAAAA", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .where('C', states(getCasingState())
                        .or(abilities(MultiblockAbility.INPUT_ENERGY)
                                .setMinGlobalLimited(1)
                                .setMaxGlobalLimited(2)
                                .setPreviewCount(1)))
                .where('S', selfPredicate())
                .where(' ', air())
                .where('A', any())
                .build();
    }

    private static IBlockState getCasingState() {
        return MetaBlocks.METAL_CASING.getState(BlockMetalCasing.MetalCasingType.STEEL_SOLID);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return Textures.SOLID_STEEL_CASING;
    }

    @NonNull @Override
    protected ICubeRenderer getFrontOverlay() {
        return SusyTextures.ALD_OVERLAY;
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityRadar(metaTileEntityId);
    }

    @Override
    protected ModularUI.Builder createUITemplate(EntityPlayer entityPlayer) {
        ModularUI.Builder builder = super.createUITemplate(entityPlayer);
        builder.widget(new SlotWidget(
                this.emitterInventory,
                0,
                170, 50,
                true, true).setBackgroundTexture(GuiTextures.SLOT)
                .setTooltipText("susy.machine.radar.slot.emitter"));
        builder.widget(new SlotWidget(
                this.sensorInventory,
                0,
                170, 70,
                true, true).setBackgroundTexture(GuiTextures.SLOT)
                .setTooltipText("susy.machine.radar.slot.sensor"));
        return builder;
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.energyContainer = new EnergyContainerList(getAbilities(MultiblockAbility.INPUT_ENERGY));
        refreshSensorProfile();
    }

    @Override
    public void invalidateStructure() {
        deactivateRadar();
        super.invalidateStructure();
        this.energyContainer = new EnergyContainerList(new ArrayList<>());
    }

    @Override
    public void invalidate() {
        deactivateRadar();
        super.invalidate();
    }

    @Override
    public void onRemoval() {
        deactivateRadar();
        super.onRemoval();
    }

    @Override
    public void onUnload() {
        deactivateRadar();
        super.onUnload();
    }

    @Override
    public boolean hasMaintenanceMechanics() {
        return false;
    }

    @Override
    protected void addDisplayText(List<ITextComponent> textList) {
        super.addDisplayText(textList);
        ITextComponent status = new TextComponentTranslation(isRadarActive() ?
                "susy.machine.radar.status.active" : "susy.machine.radar.status.inactive");
        textList.add(new TextComponentTranslation("susy.machine.radar.status", status));
        textList.add(new TextComponentTranslation("susy.machine.radar.range",
                formatNumber(effectiveRadarRange), formatNumber(radarRange)));
        textList.add(new TextComponentTranslation("susy.machine.radar.emitter",
                formatTier(emitterTier)));
        textList.add(new TextComponentTranslation("susy.machine.radar.sensor",
                formatTier(sensorTier)));
        textList.add(new TextComponentTranslation("susy.machine.radar.sensitivity",
                formatNumber(radarSensitivity)));
        textList.add(new TextComponentTranslation("susy.machine.radar.energy",
                getScanEnergyCost()));
        textList.add(new TextComponentTranslation("susy.machine.radar.contacts", contacts.getContactCount()));
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        Ownership.writeToNBT(ownership, data, TAG_OWNERSHIP);
        data.setDouble(TAG_RADAR_RANGE, radarRange);
        data.setTag(TAG_EMITTER_INVENTORY, this.emitterInventory.serializeNBT());
        data.setTag(TAG_SENSOR_INVENTORY, this.sensorInventory.serializeNBT());
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        ownership = Ownership.readFromNBT(data, TAG_OWNERSHIP);
        if (data.hasKey(TAG_RADAR_RANGE)) {
            double savedRange = data.getDouble(TAG_RADAR_RANGE);
            if (Double.isFinite(savedRange) && savedRange > 0.0D) {
                radarRange = savedRange;
            }
        }
        if (data.hasKey(TAG_EMITTER_INVENTORY, Constants.NBT.TAG_COMPOUND)) {
            this.emitterInventory.deserializeNBT(data.getCompoundTag(TAG_EMITTER_INVENTORY));
        }
        if (data.hasKey(TAG_SENSOR_INVENTORY, Constants.NBT.TAG_COMPOUND)) {
            this.sensorInventory.deserializeNBT(data.getCompoundTag(TAG_SENSOR_INVENTORY));
        }
        refreshSensorProfile();
    }

    @Override
    public void clearMachineInventory(NonNullList<ItemStack> itemBuffer) {
        super.clearMachineInventory(itemBuffer);
        clearInventory(itemBuffer, this.emitterInventory);
        clearInventory(itemBuffer, this.sensorInventory);
    }

    @Override
    public Vec3d getSensorPosition() {
        return new Vec3d(getPos().getX() + 0.5D, getPos().getY() + 0.5D, getPos().getZ() + 0.5D);
    }

    @Override
    public SensorProfile getSensorProfile() {
        return sensorProfile;
    }

    @Override
    public long getScanIntervalTicks() {
        return SCAN_INTERVAL_TICKS;
    }

    @Override
    public long getNextScanTick() {
        return nextScanTick;
    }

    @Override
    public boolean isSensorValid() {
        return radarActive && registeredSimulation != null && isStructureFormed() && isValid();
    }

    @Override
    public Ownership getOwnership() {
        return ownership;
    }

    @Override
    public void setOwnership(@Nullable Ownership ownership) {
        Ownership next = ownership == null ? Ownership.NONE : ownership;
        if (!this.ownership.equals(next)) {
            this.ownership = next;
            markDirty();
        }
    }

    /**
     * Returns whether the radar is currently formed, powered and registered for scanning.
     */
    public boolean isRadarActive() {
        return radarActive;
    }

    /**
     * Returns the persisted base radar range in blocks before height and emitter scaling.
     */
    public double getRadarRange() {
        return radarRange;
    }

    /**
     * Returns the effective radar range after applying height and emitter multipliers.
     */
    public double getEffectiveRadarRange() {
        return effectiveRadarRange;
    }

    /**
     * Returns the installed GregTech emitter tier, or {@code 0} when no emitter is installed.
     */
    public int getEmitterTier() {
        return emitterTier;
    }

    /**
     * Returns the installed GregTech sensor tier, or {@code 0} when no sensor is installed.
     */
    public int getSensorTier() {
        return sensorTier;
    }

    /**
     * Returns the height-based range multiplier for the controller's current Y level.
     */
    public double getHeightRangeMultiplier() {
        return heightRangeMultiplier;
    }

    /**
     * Returns the emitter tier range multiplier ({@code 4^(tier/4)}).
     */
    public double getEmitterRangeMultiplier() {
        return emitterRangeMultiplier;
    }

    /**
     * Returns the effective radar sensitivity ({@code BASE_RADAR_SENSITIVITY * 4^sensorTier}).
     */
    public float getRadarSensitivity() {
        return radarSensitivity;
    }

    /**
     * Returns the energy consumed by one scan at the installed emitter tier.
     */
    public long getScanEnergyCost() {
        return emitterTier > 0 ? GTValues.VA[emitterTier] : 0L;
    }

    /**
     * Changes the persisted base radar range and rebuilds the cached sensor profile.
     */
    public void setRadarRange(double range) {
        if (!Double.isFinite(range) || range <= 0.0D) {
            throw new IllegalArgumentException("Radar range must be positive and finite");
        }
        if (Double.compare(radarRange, range) == 0) {
            return;
        }
        radarRange = range;
        refreshSensorProfile();
        markDirty();
    }

    /**
     * Returns the global tick of the most recent completed scan, or {@code -1} when the radar has
     * not scanned since it was activated.
     */
    public long getLastScanTick() {
        return lastScanTick;
    }

    /**
     * Returns a snapshot of the current contacts from the latest scan.
     */
    public Collection<RadarContact> getContacts() {
        return contacts.getContacts();
    }

    /**
     * Returns contacts that were present on the previous scan but are missing from the latest one.
     */
    public Collection<RadarContact> getLostContacts() {
        return contacts.getLostContacts();
    }

    private void refreshSensorProfile() {
        int posY = getPos() == null ? Integer.MIN_VALUE : getPos().getY();
        this.emitterTier = getEmitterTier(this.emitterInventory.getStackInSlot(0));
        this.sensorTier = getSensorTier(this.sensorInventory.getStackInSlot(0));
        this.heightRangeMultiplier = computeHeightRangeMultiplier(posY);
        this.emitterRangeMultiplier = computeEmitterRangeMultiplier(this.emitterTier);
        double effectiveRange = radarRange * this.heightRangeMultiplier * this.emitterRangeMultiplier;
        this.effectiveRadarRange = Double.isFinite(effectiveRange) && effectiveRange > 0.0D ?
                effectiveRange : 0.0D;
        this.radarSensitivity = computeRadarSensitivity(this.sensorTier);
        this.sensorProfile = buildProfile(this.effectiveRadarRange, this.radarSensitivity);
        this.profileY = posY;
    }

    private void onPartInventoryChanged() {
        refreshSensorProfile();
        if (sensorProfile.isEmpty()) {
            deactivateRadar();
        }
    }

    private static double computeHeightRangeMultiplier(int y) {
        if (y < SEA_LEVEL) {
            return 0.0D;
        }
        return Math.sqrt((y - (SEA_LEVEL - 1)) / (double) (MAX_ALTITUDE - (SEA_LEVEL - 1)));
    }

    private static double computeEmitterRangeMultiplier(int tier) {
        if (tier <= 0) {
            return 0.0D;
        }
        return Math.pow(4.0D, tier * 0.25D);
    }

    private static float computeRadarSensitivity(int tier) {
        if (tier <= 0) {
            return 0.0F;
        }
        return BASE_RADAR_SENSITIVITY * (float) Math.pow(4.0D, tier);
    }

    private static SensorProfile buildProfile(double range, float sensitivity) {
        if (!(range > 0.0D) || !Double.isFinite(range) ||
                !(sensitivity > 0.0F) || !Float.isFinite(sensitivity)) {
            return SensorProfile.empty();
        }
        return SensorProfile.builder()
                .withChannel(DetectionChannelRegistry.RADAR, range, sensitivity)
                .build();
    }

    private boolean canAffordScan() {
        long cost = getScanEnergyCost();
        return cost > 0L && energyContainer.getEnergyStored() >= cost;
    }

    private boolean consumeScanPower() {
        long cost = getScanEnergyCost();
        if (cost <= 0L || energyContainer.getEnergyStored() < cost) {
            return false;
        }
        return energyContainer.removeEnergy(cost) == -cost;
    }

    private static boolean isEmitterItem(ItemStack stack) {
        return getEmitterTier(stack) > 0;
    }

    private static boolean isSensorItem(ItemStack stack) {
        return getSensorTier(stack) > 0;
    }

    private static int getEmitterTier(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        for (int tier = GTValues.LV; tier <= GTValues.OpV; tier++) {
            MetaValueItem item = getEmitterItem(tier);
            if (item != null && item.isItemEqual(stack)) {
                return tier;
            }
        }
        return 0;
    }

    private static int getSensorTier(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        for (int tier = GTValues.LV; tier <= GTValues.OpV; tier++) {
            MetaValueItem item = getSensorItem(tier);
            if (item != null && item.isItemEqual(stack)) {
                return tier;
            }
        }
        return 0;
    }

    private static @Nullable MetaValueItem getEmitterItem(int tier) {
        return switch (tier) {
            case GTValues.LV -> MetaItems.EMITTER_LV;
            case GTValues.MV -> MetaItems.EMITTER_MV;
            case GTValues.HV -> MetaItems.EMITTER_HV;
            case GTValues.EV -> MetaItems.EMITTER_EV;
            case GTValues.IV -> MetaItems.EMITTER_IV;
            case GTValues.LuV -> MetaItems.EMITTER_LuV;
            case GTValues.ZPM -> MetaItems.EMITTER_ZPM;
            case GTValues.UV -> MetaItems.EMITTER_UV;
            case GTValues.UHV -> MetaItems.EMITTER_UHV;
            case GTValues.UEV -> MetaItems.EMITTER_UEV;
            case GTValues.UIV -> MetaItems.EMITTER_UIV;
            case GTValues.UXV -> MetaItems.EMITTER_UXV;
            case GTValues.OpV -> MetaItems.EMITTER_OpV;
            default -> null;
        };
    }

    private static @Nullable MetaValueItem getSensorItem(int tier) {
        return switch (tier) {
            case GTValues.LV -> MetaItems.SENSOR_LV;
            case GTValues.MV -> MetaItems.SENSOR_MV;
            case GTValues.HV -> MetaItems.SENSOR_HV;
            case GTValues.EV -> MetaItems.SENSOR_EV;
            case GTValues.IV -> MetaItems.SENSOR_IV;
            case GTValues.LuV -> MetaItems.SENSOR_LuV;
            case GTValues.ZPM -> MetaItems.SENSOR_ZPM;
            case GTValues.UV -> MetaItems.SENSOR_UV;
            case GTValues.UHV -> MetaItems.SENSOR_UHV;
            case GTValues.UEV -> MetaItems.SENSOR_UEV;
            case GTValues.UIV -> MetaItems.SENSOR_UIV;
            case GTValues.UXV -> MetaItems.SENSOR_UXV;
            case GTValues.OpV -> MetaItems.SENSOR_OpV;
            default -> null;
        };
    }

    private static String formatNumber(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String formatTier(int tier) {
        return tier > 0 && tier < GTValues.VN.length ? GTValues.VN[tier] : "none";
    }

    private void activateRadar(PlanetSimulation simulation) {
        unregisterSensor();
        registeredSimulation = simulation;
        simulation.addSensor(this);
        radarActive = true;
        lastScanTick = -1L;
        nextScanTick = computeNextScanTick(GlobalClock.getTime());
        contacts.clear();
    }

    private void deactivateRadar() {
        boolean hadState = radarActive || registeredSimulation != null || !contacts.isEmpty();
        unregisterSensor();
        radarActive = false;
        nextScanTick = -1L;
        lastScanTick = -1L;
        if (hadState) {
            contacts.clear();
        }
    }

    private void unregisterSensor() {
        if (registeredSimulation != null) {
            registeredSimulation.removeSensor(this);
            registeredSimulation = null;
        }
    }

    private long computeNextScanTick(long now) {
        long phase = Math.floorMod((long) getPos().hashCode(), SCAN_INTERVAL_TICKS);
        long remainder = Math.floorMod(now, SCAN_INTERVAL_TICKS);
        long delay = Math.floorMod(phase - remainder, SCAN_INTERVAL_TICKS);
        if (delay == 0L) {
            delay = SCAN_INTERVAL_TICKS;
        }
        return now + delay;
    }

    private static final class RadarContactTracker extends ContactTracker<RadarContact> {

        @Override
        protected RadarContact createContact(Detection detection, SensorContact.Status status) {
            return new RadarContact(detection, status);
        }
    }

    /**
     * Immutable server-side snapshot of one radar contact.
     */
    public static final class RadarContact extends SensorContact<RadarContact> {

        private RadarContact(Detection detection, Status status) {
            super(detection, status);
        }

        private RadarContact(RadarContact source, Status status) {
            super(source, status);
        }

        @Override
        protected RadarContact withStatus(Status nextStatus) {
            return new RadarContact(this, nextStatus);
        }
    }
}
