package supersymmetry.common.metatileentities.multi.warfare;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import gregtech.api.GTValues;
import gregtech.api.capability.IEnergyContainer;
import gregtech.api.capability.impl.EnergyContainerList;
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
    private static final double DEFAULT_RADAR_RANGE = 10000.0D;
    private static final long SCAN_INTERVAL_TICKS = 10L;
    private static final long ENERGY_PER_TICK = GTValues.VA[GTValues.LV];

    private Ownership ownership = Ownership.NONE;
    private double radarRange = DEFAULT_RADAR_RANGE;
    private SensorProfile sensorProfile = buildProfile(radarRange);

    private IEnergyContainer energyContainer = new EnergyContainerList(new ArrayList<>());
    private @Nullable PlanetSimulation registeredSimulation;
    private boolean radarActive;
    private long nextScanTick = -1L;
    private long lastScanTick = -1L;

    private final RadarContactTracker contacts = new RadarContactTracker();

    public MetaTileEntityRadar(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    protected void updateFormedValid() {
        if (getWorld() == null || getWorld().isRemote) {
            return;
        }

        if (!consumePower()) {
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
                .aisle("       ", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("  CCC  ", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle(" CCCCC ", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle(" CCCCC ", "   C   ", "CCCCCCC", "   C   ", "CCCCCCC", "   C   ", "CCCCCCC")
                .aisle(" CCCCC ", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("  CSC  ", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
                .aisle("       ", "       ", "   C   ", "       ", "   C   ", "       ", "   C   ")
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
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.energyContainer = new EnergyContainerList(getAbilities(MultiblockAbility.INPUT_ENERGY));
        this.sensorProfile = buildProfile(radarRange);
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
        textList.add(new TextComponentTranslation("susy.machine.radar.range", radarRange));
        textList.add(new TextComponentTranslation("susy.machine.radar.contacts", contacts.getContactCount()));
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        Ownership.writeToNBT(ownership, data, TAG_OWNERSHIP);
        data.setDouble(TAG_RADAR_RANGE, radarRange);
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
        sensorProfile = buildProfile(radarRange);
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
     * Returns the persisted radar range in blocks.
     */
    public double getRadarRange() {
        return radarRange;
    }

    /**
     * Changes the radar range and rebuilds the cached sensor profile.
     */
    public void setRadarRange(double range) {
        if (!Double.isFinite(range) || range <= 0.0D) {
            throw new IllegalArgumentException("Radar range must be positive and finite");
        }
        if (Double.compare(radarRange, range) == 0) {
            return;
        }
        radarRange = range;
        sensorProfile = buildProfile(range);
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

    private static SensorProfile buildProfile(double range) {
        return SensorProfile.builder()
                .withChannel(DetectionChannelRegistry.RADAR, range)
                .build();
    }

    private boolean consumePower() {
        return energyContainer.getEnergyStored() >= ENERGY_PER_TICK &&
                energyContainer.removeEnergy(ENERGY_PER_TICK) == -ENERGY_PER_TICK;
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
