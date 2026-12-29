package supersymmetry.common.metatileentities.multi.warfare;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.Random;
import java.util.function.DoubleConsumer;
import java.util.regex.Pattern;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import gregtech.api.GTValues;
import gregtech.api.capability.impl.ItemHandlerList;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.TextFieldWidget2;
import gregtech.api.gui.widgets.ToggleButtonWidget;
import gregtech.api.items.itemhandlers.GTItemStackHandler;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.pattern.PatternMatchContext;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.material.Material;
import gregtech.api.unification.stack.UnificationEntry;
import gregtech.api.util.RelativeDirection;
import gregtech.api.util.world.DummyWorld;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.metatileentities.MetaTileEntities;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import supersymmetry.SuSyValues;
import supersymmetry.api.capability.SuSyDataCodes;
import supersymmetry.api.metatileentity.IAimable;
import supersymmetry.api.metatileentity.IAnimatableMTE;
import supersymmetry.api.metatileentity.multiblock.SuSyPredicates;
import supersymmetry.api.sound.SoundProfiles;
import supersymmetry.api.unification.material.properties.DensityProperty;
import supersymmetry.api.unification.material.properties.ExplosiveProperty;
import supersymmetry.api.unification.material.properties.SuSyMaterialProperties;
import supersymmetry.api.unification.ore.SusyOrePrefix;
import supersymmetry.api.util.BallisticsMathHelper;
import supersymmetry.api.util.SusyUnits;
import supersymmetry.api.warfare.machines.ArtilleryState;
import supersymmetry.api.warfare.ownership.IOwnedMachine;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadProfile;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.api.warfare.simulation.PlanetSimulation;
import supersymmetry.api.warfare.simulation.SimulatedArtilleryShell;
import supersymmetry.api.warfare.simulation.trajectory.RayCastingHelper;
import supersymmetry.client.renderer.particles.SusyParticleSmokeLarge;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.sound.SoundPropagation;
import supersymmetry.common.warfare.ammunition.ShellItemData;
import supersymmetry.common.warfare.payload.PayloadDerivationEngine;
import supersymmetry.common.warfare.simulations.Simulations;
import supersymmetry.common.world.PlanetoidHandler;

public class MetaTileEntityArtillery extends MultiblockWithDisplayBase implements IAnimatableMTE, IAimable,
                                     IOwnedMachine {

    private static final String TAG_OWNERSHIP = "Ownership";

    // Propellant charge geometry: each charge is a 380 mm diameter, 380 mm tall cylinder
    private static final double PROPELLANT_CHARGE_DIAMETER_METRES = 0.380D;
    private static final double PROPELLANT_CHARGE_HEIGHT_METRES = 0.380D;
    private static final double PROPELLANT_CHARGE_VOLUME_CUBIC_METRES = Math.PI / 4.0D *
            PROPELLANT_CHARGE_DIAMETER_METRES * PROPELLANT_CHARGE_DIAMETER_METRES *
            PROPELLANT_CHARGE_HEIGHT_METRES;

    private static final int MIN_PROPELLANT_CHARGE_COUNT = 1;
    private static final int MAX_PROPELLANT_CHARGE_COUNT = 3;
    private static final int DEFAULT_PROPELLANT_CHARGE_COUNT = MAX_PROPELLANT_CHARGE_COUNT;
    private static final double MIN_MUZZLE_VELOCITY = 100.0D;

    // Muzzle velocity in m/s, derived from the loaded shell and propellant
    private double muzzleVelocity = 0.0D;
    private final ArrayList<ItemStack> cachedMuzzleVelocityInputs = new ArrayList<>();
    private int cachedMuzzleVelocityChargeCount = -1;

    // Number of propellant charge items consumed per shot, configurable in the UI
    private int propellantChargeCount = DEFAULT_PROPELLANT_CHARGE_COUNT;

    // Pitch limits in degrees
    private static final float MIN_PITCH = 0.0F;
    private static final float MAX_PITCH = 85.0F;
    private static final double PITCH_EPSILON = 1.0E-3D;

    // Allowed characters for the target coordinate text fields. Negative and decimal coordinates are valid
    private static final Pattern COORDINATE_PATTERN = Pattern.compile("-?[0-9]*(\\.[0-9]*)?");

    // Current angles
    private float turretYaw = 0.0F;
    private float turretPitch = 0.0F;

    // Previous angles
    private float previousTurretYaw = 0.0F;
    private float previousTurretPitch = 0.0F;

    // Target angles, derived from the target coordinates
    private float targetYaw = 0.0F;
    private float targetPitch = 0.0F;

    // Target coordinates in world space
    private double targetX = 0.0D;
    private double targetY = 0.0D;
    private double targetZ = 0.0D;

    // Whether the high (above 45°) or low (below 45°) ballistic solution is used
    private boolean highAngle = false;

    // Movement speed, degrees per tick
    private float yawSpeed = 1.0F;
    private float pitchSpeed = 1.0F;

    // Firing animation synchronization
    private int fireTicks = 0;

    private boolean isDeployed = false;

    // Duration of the firing animation, in ticks
    private static final int fireDuration = 40;
    // Duration of the deployment animation, in ticks
    private static final int deployDuration = 100;

    private int deployTicks = 0;

    private ArtilleryState state = ArtilleryState.IDLE;

    private Ownership ownership = Ownership.NONE;

    @SideOnly(Side.CLIENT)
    private BlockPos lightPos;
    @SideOnly(Side.CLIENT)
    private Vec3i transformation;

    @SideOnly(Side.CLIENT)
    private AnimationFactory factory;
    @Nullable private Collection<BlockPos> hiddenBlocks;
    private AxisAlignedBB renderBounding;

    protected IItemHandlerModifiable inputInventory;

    public MetaTileEntityArtillery(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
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

    private boolean addShellToSimulation() {
        if (muzzleVelocity < MIN_MUZZLE_VELOCITY) {
            return false;
        }
        PlanetSimulation sim = Simulations.get(getWorld());
        if (sim == null) {
            return false;
        }

        int shellSlot = findShellSlot();
        if (shellSlot < 0) {
            return false;
        }
        ItemStack shellStack = inputInventory.getStackInSlot(shellSlot);
        Payload payload;
        try {
            payload = ShellItemData.readPayload(shellStack);
        } catch (RuntimeException e) {
            return false;
        }
        Material casingMaterial = ShellItemData.getCasingMaterial(shellStack);

        // Aiming is deliberately solved from the fixed pivot rather than the moving muzzle tip, so
        // the trajectory starts there too and stays consistent with the turret angles.
        Vec3d launchPos = getMuzzlePivot();
        Vec3d targetPos = getTargetPos();
        double gravity = getGravity();

        double flightSeconds = getFlightTime(launchPos, targetPos, gravity);
        if (flightSeconds <= 0) {
            // No ballistic solution for this target, so do not register a shell that can never land.
            return false;
        }

        if (!RayCastingHelper.isFirstSegmentClear(getWorld(), launchPos.add(getMuzzleDirection().scale(3)),
                getMuzzleDirection(), 64.0D)) {
            return false;
        }

        long startTime = GlobalClock.getTime();
        long flightTicks = Math.max(1L, Math.round(flightSeconds * 20.0));

        SimulatedArtilleryShell shell = new SimulatedArtilleryShell(
                getOwnership(),
                launchPos,
                getMuzzleDirection().scale(muzzleVelocity),
                targetPos,
                gravity,
                startTime,
                startTime + flightTicks);
        shell.setPayload(payload);
        shell.setCasingMaterial(casingMaterial);

        // Spawns the shell and schedules its impact event. The helper registers the object first so
        // the event always references the assigned ID
        sim.spawn(shell, flightTicks);
        return true;
    }

    @Override
    public void update() {
        super.update();
        if (getWorld().isRemote && isStructureFormed() && !(getWorld() instanceof DummyWorld)) {
            if (state == ArtilleryState.FIRING) {
                if (fireTicks == 0) {
                    Vec3d muzzlePos = getMuzzlePos();
                    Vec3d muzzleDir = getMuzzleDirection();
                    spawnFiringParticles(muzzlePos, muzzleDir);
                }
                for (EntityPlayer player : getWorld().playerEntities) {
                    if (player != null) {
                        double distSq = getDistanceSq(player);
                        if (distSq < 1024) {
                            double distFalloff = 1 - (distSq / 1024);
                            player.rotationPitch = (float) (player.rotationPitch + 1.5f *
                                    (player.getRNG().nextFloat() - 0.5f) *
                                    Math.max(0.f, (float) (fireDuration - fireTicks) / fireDuration) * distFalloff);
                            player.rotationYaw = (float) (player.rotationYaw + 1.5f *
                                    (player.getRNG().nextFloat() - 0.5f) *
                                    Math.max(0.f, (float) (fireDuration - fireTicks) / fireDuration) * distFalloff);
                        }
                    }
                }
                fireTicks++;
            }
        }
    }

    public IItemHandlerModifiable getInputInventory() {
        return inputInventory;
    }

    protected void initializeAbilities() {
        this.inputInventory = new ItemHandlerList(getAbilities(MultiblockAbility.IMPORT_ITEMS));
    }

    private void resetTileAbilities() {
        this.inputInventory = new GTItemStackHandler(this, 0);
    }

    @Override
    protected void updateFormedValid() {
        updateMuzzleVelocity();

        if (state == ArtilleryState.DEPLOYING) {
            deployTicks++;
            if (deployTicks >= deployDuration) {
                isDeployed = true;
                setArtilleryState(ArtilleryState.IDLE);
            }
        }

        if (isDeployed) {
            if (state == ArtilleryState.IDLE) {
                if (needsToAim()) {
                    setArtilleryState(ArtilleryState.AIMING);
                } else if (shouldFire()) {
                    setArtilleryState(ArtilleryState.FIRING);
                }
            }

            if (state == ArtilleryState.AIMING) {
                previousTurretYaw = turretYaw;
                previousTurretPitch = turretPitch;
                turretYaw = approachAngle(turretYaw, targetYaw, yawSpeed);
                turretPitch = approach(turretPitch, targetPitch, pitchSpeed);
                turretPitch = Math.clamp(turretPitch, MIN_PITCH, MAX_PITCH);
                writeCustomData(SuSyDataCodes.UPDATE_AIM, buf -> {
                    buf.writeFloat(turretYaw);
                    buf.writeFloat(turretPitch);
                });
            }

            if (state == ArtilleryState.AIMING && !needsToAim()) {
                setArtilleryState(ArtilleryState.IDLE);
            }

            if (state == ArtilleryState.FIRING) {
                fireTicks++;
                if (fireTicks >= fireDuration) {
                    setArtilleryState(ArtilleryState.IDLE);
                    fireTicks = 0;
                }
            }
        }
    }

    @Override
    public boolean hasMaintenanceMechanics() {
        return false;
    }

    public double getDistanceSq(Entity entity) {
        return (this.getPos().getX() - entity.posX) * (this.getPos().getX() - entity.posX) +
                (this.getPos().getY() - entity.posY) * (this.getPos().getY() - entity.posY) +
                (this.getPos().getZ() - entity.posZ) * (this.getPos().getZ() - entity.posZ);
    }

    public boolean needsToAim() {
        return Math.abs(wrapAngle(targetYaw - turretYaw)) >= 0.1F || Math.abs(targetPitch - turretPitch) >= 0.1F;
    }

    public boolean hasRedstoneInput() {
        return this.getInputRedstoneSignal(this.getFrontFacing(), false) > 0 ||
                this.getInputRedstoneSignal(EnumFacing.DOWN, false) > 0;
    }

    public boolean shouldFire() {
        return !this.needsToAim() && this.hasRedstoneInput() &&
                muzzleVelocity >= MIN_MUZZLE_VELOCITY &&
                findShellSlot() >= 0 && findPropellantSlot() >= 0;
    }

    public double getMuzzleVelocity() {
        return muzzleVelocity;
    }

    public int getPropellantChargeCount() {
        return propellantChargeCount;
    }

    private void updateMuzzleVelocity() {
        World world = getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        if (!muzzleVelocityInputsChanged()) {
            return;
        }
        double newVelocity = computeMuzzleVelocity();
        cacheMuzzleVelocityInputs();
        if (Double.compare(newVelocity, muzzleVelocity) == 0) {
            return;
        }
        muzzleVelocity = newVelocity;
        writeCustomData(SuSyDataCodes.UPDATE_ARTILLERY_MUZZLE_VELOCITY, buf -> buf.writeDouble(muzzleVelocity));
        updateTargetAngles();
    }

    private boolean muzzleVelocityInputsChanged() {
        if (propellantChargeCount != cachedMuzzleVelocityChargeCount) {
            return true;
        }
        int slots = inputInventory == null ? 0 : inputInventory.getSlots();
        if (cachedMuzzleVelocityInputs.size() != slots) {
            return true;
        }
        for (int slot = 0; slot < slots; slot++) {
            if (!ItemStack.areItemStacksEqual(inputInventory.getStackInSlot(slot),
                    cachedMuzzleVelocityInputs.get(slot))) {
                return true;
            }
        }
        return false;
    }

    private void cacheMuzzleVelocityInputs() {
        cachedMuzzleVelocityChargeCount = propellantChargeCount;
        cachedMuzzleVelocityInputs.clear();
        if (inputInventory == null) {
            return;
        }
        for (int slot = 0; slot < inputInventory.getSlots(); slot++) {
            cachedMuzzleVelocityInputs.add(inputInventory.getStackInSlot(slot).copy());
        }
    }

    private double computeMuzzleVelocity() {
        int shellSlot = findShellSlot();
        int propellantSlot = findPropellantSlot();
        if (shellSlot < 0 || propellantSlot < 0) {
            return 0.0D;
        }
        ItemStack shellStack = inputInventory.getStackInSlot(shellSlot);
        ItemStack propellantStack = inputInventory.getStackInSlot(propellantSlot);
        try {
            double shellMassKilograms = getShellMassKilograms(shellStack);
            if (!Double.isFinite(shellMassKilograms) || shellMassKilograms <= 0.0D) {
                return 0.0D;
            }
            UnificationEntry entry = OreDictUnifier.getUnificationEntry(propellantStack);
            if (entry == null || entry.material == null) {
                return 0.0D;
            }
            ExplosiveProperty explosive = SuSyMaterialProperties.getExplosive(entry.material);
            DensityProperty density = SuSyMaterialProperties.getDensity(entry.material);
            if (explosive == null || !explosive.canMakePropellant() || density == null) {
                return 0.0D;
            }
            double energyDensity = explosive.getEnergyDensity();
            double densityValue = density.getDensity();
            if (!Double.isFinite(energyDensity) || energyDensity <= 0.0D ||
                    !Double.isFinite(densityValue) || densityValue <= 0.0D) {
                return 0.0D;
            }
            double massPerChargeKilograms = SusyUnits.massKilograms(densityValue,
                    PROPELLANT_CHARGE_VOLUME_CUBIC_METRES);
            double totalEnergyJoules = massPerChargeKilograms * propellantChargeCount * energyDensity;
            double velocity = Math.sqrt(2.0D * totalEnergyJoules / shellMassKilograms);
            return Double.isFinite(velocity) && velocity > 0.0D ? velocity : 0.0D;
        } catch (RuntimeException e) {
            return 0.0D;
        }
    }

    private static double getShellMassKilograms(ItemStack shellStack) {
        Payload payload = ShellItemData.readPayload(shellStack);
        PayloadProfile profile = PayloadDerivationEngine.derive(payload);
        double mass = profile.getTotalMassKilograms();
        PayloadEnvelope envelope = profile.getEnvelope();
        Material casingMaterial = ShellItemData.getCasingMaterial(shellStack);
        if (envelope != null && casingMaterial != null) {
            try {
                mass += ShellItemData.getCasingMassKilograms(envelope, casingMaterial);
            } catch (IllegalStateException ignored) {
                // Ignore an unusable casing material and fall back to the payload mass.
            }
        }
        return mass;
    }

    private void setPropellantChargeCount(String value) {
        if (value.isEmpty()) {
            return;
        }
        int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return;
        }
        int clamped = Math.clamp(parsed, MIN_PROPELLANT_CHARGE_COUNT, MAX_PROPELLANT_CHARGE_COUNT);
        if (clamped == propellantChargeCount) {
            return;
        }
        propellantChargeCount = clamped;
        World world = getWorld();
        if (world != null && !world.isRemote) {
            writeCustomData(SuSyDataCodes.UPDATE_ARTILLERY_PROPELLANT_CHARGES,
                    buf -> buf.writeVarInt(propellantChargeCount));
            updateMuzzleVelocity();
        }
    }

    private int findShellSlot() {
        if (inputInventory == null) {
            return -1;
        }
        for (int slot = 0; slot < inputInventory.getSlots(); slot++) {
            if (isValidShell(inputInventory.getStackInSlot(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean isValidShell(ItemStack stack) {
        if (stack.isEmpty() || !SuSyMetaItems.ARTILLERY_SHELL_380MM.getStackForm().isItemEqual(stack)) {
            return false;
        }
        if (ShellItemData.getPayloadTag(stack) == null) {
            return false;
        }
        try {
            ShellItemData.readPayload(stack);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private int findPropellantSlot() {
        if (inputInventory == null) {
            return -1;
        }
        for (int slot = 0; slot < inputInventory.getSlots(); slot++) {
            if (isValidPropellant(inputInventory.getStackInSlot(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private boolean isValidPropellant(ItemStack stack) {
        if (stack.getCount() < propellantChargeCount) {
            return false;
        }
        UnificationEntry entry = OreDictUnifier.getUnificationEntry(stack);
        if (entry == null || entry.orePrefix != SusyOrePrefix.chargeExplosive || entry.material == null) {
            return false;
        }
        ExplosiveProperty explosive = SuSyMaterialProperties.getExplosive(entry.material);
        return explosive != null && explosive.canMakePropellant();
    }

    private void consumeFiringSupplies() {
        int shellSlot = findShellSlot();
        int propellantSlot = findPropellantSlot();
        if (shellSlot < 0 || propellantSlot < 0) {
            return;
        }
        inputInventory.extractItem(shellSlot, 1, false);
        inputInventory.extractItem(propellantSlot, propellantChargeCount, false);
    }

    @Override
    public boolean isAimingEnabled() {
        return isDeployed;
    }

    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("VVV", "FFF", "CCC", "CCC", "   ")
                .aisle("IVI", "FVF", "CCC", "CCC", "   ")
                .aisle("VSV", "FFF", "CCC", "CCC", "   ")
                .where('C', SuSyPredicates.hiddenStates(getCasingState()))
                .where('V', states(getCasingState()))
                .where('I', metaTileEntities(MetaTileEntities.ITEM_IMPORT_BUS[GTValues.ULV]))
                .where('S', selfPredicate())
                .where('F', any())
                .where(' ', air())
                .build();
    }

    private static IBlockState getCasingState() {
        return MetaBlocks.METAL_CASING.getState(BlockMetalCasing.MetalCasingType.STEEL_SOLID);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return Textures.SOLID_STEEL_CASING;
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityArtillery(metaTileEntityId);
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        if (this.renderBounding == null) {
            EnumFacing front = getFrontFacing();
            // The left side of the controller, not from the player's perspective
            EnumFacing left = RelativeDirection.LEFT.getRelativeFacing(front, getUpwardsFacing(), isFlipped());
            EnumFacing up = RelativeDirection.UP.getRelativeFacing(front, getUpwardsFacing(), isFlipped());

            BlockPos pos = getPos();

            var v1 = pos.offset(left.getOpposite(), 10).offset(up.getOpposite());
            var v2 = pos.offset(left, 10).offset(up, 38).offset(front.getOpposite(), 17);
            this.renderBounding = new AxisAlignedBB(v1, v2);
        }
        return renderBounding;
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.initializeAbilities();
        this.hiddenBlocks = context.getOrDefault("Hidden", new ArrayList<>());
        World world = getWorld();

        // This will only be called on a server side world
        // so actually no need to check !world.isRemote
        if (world != null) {
            disableBlockRendering(true);
            if (!isDeployed) {
                deployTicks = 0;
                setArtilleryState(ArtilleryState.DEPLOYING);
            } else {
                setArtilleryState(ArtilleryState.IDLE);
            }
        }
    }

    @Override
    public void invalidateStructure() {
        super.invalidateStructure();
        this.resetTileAbilities();
        disableBlockRendering(false);
        this.state = ArtilleryState.IDLE;
    }

    @Override
    @Nullable public Collection<BlockPos> getHiddenBlocks() {
        return hiddenBlocks;
    }

    private static float wrapAngle(float angle) {
        angle %= 360.0F;
        if (angle >= 180.0F) angle -= 360.0F;
        if (angle < -180.0F) angle += 360.0F;
        return angle;
    }

    private static float approachAngle(float current, float target, float speed) {
        float difference = wrapAngle(target - current);
        if (Math.abs(difference) <= speed) {
            return target;
        }
        return current + Math.signum(difference) * speed;
    }

    private static float approach(float current, float target, float speed) {
        float difference = target - current;
        if (Math.abs(difference) <= speed) {
            return target;
        }
        return current + Math.signum(difference) * speed;
    }

    @Override
    protected boolean canMachineConnectRedstone(EnumFacing side) {
        return side == this.getFrontFacing() || side == EnumFacing.DOWN;
    }

    public Vec3d getMuzzleDirection() {
        double yaw = Math.toRadians(
                getFrontFacing().getHorizontalAngle() + 180.0 - turretYaw);
        double pitch = Math.toRadians(turretPitch);

        double x = Math.sin(yaw) * Math.cos(pitch);
        double y = Math.sin(pitch);
        double z = -Math.cos(yaw) * Math.cos(pitch);

        return new Vec3d(x, y, z).normalize();
    }

    public Vec3d getMuzzlePos() {
        return getMuzzlePivot().add(getMuzzleDirection().scale(8.0));
    }

    /**
     * The pivot the barrel rotates around. Aiming is solved from here instead of from the muzzle
     * tip so that the result does not depend on the current turret angles.
     */
    public Vec3d getMuzzlePivot() {
        BlockPos pos = getPos().offset(getFrontFacing().getOpposite(), 1).offset(EnumFacing.UP, 2);

        return new Vec3d(
                pos.getX() + 0.5,
                pos.getY() + 0.8,
                pos.getZ() + 0.5);
    }

    public Vec3d getTargetPos() {
        return new Vec3d(
                targetX,
                targetY,
                targetZ);
    }

    /**
     * Recomputes {@link #targetYaw} and {@link #targetPitch} from the target coordinates, using the
     * same yaw/pitch convention as {@link #getMuzzleDirection()}. The high or low trajectory is
     * selected through {@link BallisticsMathHelper#flightTime}.
     */
    private void updateTargetAngles() {
        World world = getWorld();
        if (world == null || world.isRemote) {
            return;
        }

        Vec3d pivot = getMuzzlePivot();
        double dx = targetX - pivot.x;
        double dy = targetY - pivot.y;
        double dz = targetZ - pivot.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        // Inverse of the conversion performed in getMuzzleDirection().
        double worldYaw = Math.toDegrees(Math.atan2(dx, -dz));
        targetYaw = wrapAngle((float) (getFrontFacing().getHorizontalAngle() + 180.0 - worldYaw));

        double gravity = getGravity();
        Vec3d targetPos = getTargetPos();
        double time = BallisticsMathHelper.flightTime(pivot, targetPos, muzzleVelocity, gravity, !highAngle);
        if (time <= 0) {
            // Out of range (or no gravity): at least point the barrel at the target.
            targetPitch = (float) Math.clamp(Math.toDegrees(Math.atan2(dy, horizontal)), (double) MIN_PITCH,
                    (double) MAX_PITCH);
            return;
        }

        targetPitch = (float) Math.clamp(BallisticsMathHelper.launchPitch(pivot, targetPos, gravity, time),
                (double) MIN_PITCH, (double) MAX_PITCH);
    }

    private double getGravity() {
        World world = getWorld();
        PlanetoidHandler planet = world == null ? null : PlanetoidHandler.get(world.provider.getDimension());
        return (planet == null ? 1.0D : planet.gravity) * SuSyValues.G0;
    }

    private boolean isHighAngle() {
        return highAngle;
    }

    private void setHighAngle(boolean highAngle) {
        this.highAngle = highAngle;
        updateTargetAngles();
        syncTargetData();
    }

    @Override
    protected ModularUI.Builder createUITemplate(EntityPlayer entityPlayer) {
        return super.createUITemplate(entityPlayer)
                .label(10, 20, "susy.warfare.artillery.targetx")
                .widget(new TextFieldWidget2(9, 30, 152, 8, () -> String.valueOf(targetX),
                        value -> setTargetCoordinate(value, v -> targetX = v))
                        .setAllowedChars(COORDINATE_PATTERN).setMaxLength(16))
                .label(10, 40, "susy.warfare.artillery.targety")
                .widget(new TextFieldWidget2(9, 50, 152, 8, () -> String.valueOf(targetY),
                        value -> setTargetCoordinate(value, v -> targetY = v))
                        .setAllowedChars(COORDINATE_PATTERN).setMaxLength(16))
                .label(10, 60, "susy.warfare.artillery.targetz")
                .widget(new TextFieldWidget2(9, 70, 152, 8, () -> String.valueOf(targetZ),
                        value -> setTargetCoordinate(value, v -> targetZ = v))
                        .setAllowedChars(COORDINATE_PATTERN).setMaxLength(16))
                .label(70, 30, "susy.warfare.artillery.anglemode")
                .widget(new ToggleButtonWidget(70, 40, 18, 18, this::isHighAngle, this::setHighAngle))
                .label(70, 60, "susy.warfare.artillery.propellant_charges")
                .widget(new TextFieldWidget2(70, 70, 40, 18,
                        () -> String.valueOf(propellantChargeCount),
                        this::setPropellantChargeCount)
                        .setNumbersOnly(MIN_PROPELLANT_CHARGE_COUNT, MAX_PROPELLANT_CHARGE_COUNT)
                        .setMaxLength(2))
                .dynamicLabel(10, 100, this::getFlightTimeText, 0x404040)
                .dynamicLabel(10, 100, this::getUnhittableText, 0xFF5555);
    }

    private void setTargetCoordinate(String value, DoubleConsumer setter) {
        if (value.isEmpty()) {
            return;
        }
        try {
            setter.accept(Double.parseDouble(value));
            updateTargetAngles();
            syncTargetData();
        } catch (NumberFormatException ignored) {}
    }

    /**
     * Returns the flight time for a target and firing mode, or {@code -1} when no ballistic
     * solution exists within the allowed pitch range.
     */
    private double getFlightTime(Vec3d launchPos, Vec3d targetPos, double gravity) {
        if (gravity <= 0.0D || muzzleVelocity <= 0.0D) {
            return -1.0D;
        }
        return BallisticsMathHelper.flightTime(launchPos, targetPos, muzzleVelocity, gravity, !highAngle,
                MIN_PITCH - PITCH_EPSILON, MAX_PITCH + PITCH_EPSILON);
    }

    private double getEstimatedFlightTime() {
        return getFlightTime(getMuzzlePivot(), getTargetPos(), getGravity());
    }

    private String getFlightTimeText() {
        double flightSeconds = getEstimatedFlightTime();
        if (flightSeconds < 0.0D) {
            return "";
        }
        return I18n.format("susy.warfare.artillery.flight_time",
                String.format(Locale.ROOT, "%.1f", flightSeconds));
    }

    private String getUnhittableText() {
        return getEstimatedFlightTime() < 0.0D ? I18n.format("susy.warfare.artillery.unhittable") : "";
    }

    private void syncTargetData() {
        World world = getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        writeCustomData(SuSyDataCodes.UPDATE_ARTILLERY_TARGET, buf -> {
            buf.writeDouble(targetX);
            buf.writeDouble(targetY);
            buf.writeDouble(targetZ);
            buf.writeBoolean(highAngle);
        });
    }

    @Override
    public boolean getIsWeatherOrTerrainResistant() {
        return true;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setBoolean("IsDeployed", isDeployed);
        compound.setFloat("TurretYaw", turretYaw);
        compound.setFloat("TurretPitch", turretPitch);
        compound.setFloat("TargetYaw", targetYaw);
        compound.setFloat("TargetPitch", targetPitch);
        compound.setDouble("TargetX", targetX);
        compound.setDouble("TargetY", targetY);
        compound.setDouble("TargetZ", targetZ);
        compound.setBoolean("HighAngle", highAngle);
        compound.setInteger("ArtilleryState", state.ordinal());
        compound.setInteger("PropellantCharges", propellantChargeCount);
        Ownership.writeToNBT(ownership, compound, TAG_OWNERSHIP);
        return compound;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        isDeployed = compound.getBoolean("IsDeployed");
        turretYaw = compound.getFloat("TurretYaw");
        turretPitch = compound.getFloat("TurretPitch");
        targetYaw = compound.getFloat("TargetYaw");
        targetPitch = compound.getFloat("TargetPitch");
        targetX = compound.getDouble("TargetX");
        targetY = compound.getDouble("TargetY");
        targetZ = compound.getDouble("TargetZ");
        highAngle = compound.getBoolean("HighAngle");
        int stateId = compound.getInteger("ArtilleryState");
        if (stateId >= 0 && stateId < ArtilleryState.values().length) {
            state = ArtilleryState.values()[stateId];
        } else {
            state = ArtilleryState.IDLE;
        }
        int savedChargeCount = compound.hasKey("PropellantCharges") ?
                compound.getInteger("PropellantCharges") : DEFAULT_PROPELLANT_CHARGE_COUNT;
        propellantChargeCount = Math.clamp(savedChargeCount,
                MIN_PROPELLANT_CHARGE_COUNT, MAX_PROPELLANT_CHARGE_COUNT);
        ownership = Ownership.readFromNBT(compound, TAG_OWNERSHIP);
    }

    @Override
    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeBoolean(this.isDeployed);
        buf.writeFloat(this.targetYaw);
        buf.writeFloat(this.targetPitch);
        buf.writeFloat(this.turretYaw);
        buf.writeFloat(this.turretPitch);
        buf.writeEnumValue(this.state);
        buf.writeDouble(this.targetX);
        buf.writeDouble(this.targetY);
        buf.writeDouble(this.targetZ);
        buf.writeBoolean(this.highAngle);
        buf.writeDouble(this.muzzleVelocity);
        buf.writeVarInt(this.propellantChargeCount);
        World world = getWorld();
        if (world != null && !world.isRemote) {
            disableBlockRendering(isStructureFormed());
        }
    }

    @Override
    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        this.isDeployed = buf.readBoolean();
        this.targetYaw = buf.readFloat();
        this.targetPitch = buf.readFloat();
        this.turretYaw = buf.readFloat();
        this.turretPitch = buf.readFloat();
        this.previousTurretYaw = this.turretYaw;
        this.previousTurretPitch = this.turretPitch;
        this.state = buf.readEnumValue(ArtilleryState.class);
        this.targetX = buf.readDouble();
        this.targetY = buf.readDouble();
        this.targetZ = buf.readDouble();
        this.highAngle = buf.readBoolean();
        this.muzzleVelocity = buf.readDouble();
        this.propellantChargeCount = Math.clamp(buf.readVarInt(),
                MIN_PROPELLANT_CHARGE_COUNT, MAX_PROPELLANT_CHARGE_COUNT);
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        if (dataId == SuSyDataCodes.RESET_RENDER_FIELDS) {
            this.lightPos = null;
            this.renderBounding = null;
            this.isDeployed = false;
            this.fireTicks = 0;
        } else if (dataId == SuSyDataCodes.UPDATE_RENDER_STATE) {
            this.state = buf.readEnumValue(ArtilleryState.class);
            this.isDeployed = this.state != ArtilleryState.DEPLOYING;
            this.fireTicks = this.state == ArtilleryState.FIRING ? this.fireTicks : 0;
        } else if (dataId == SuSyDataCodes.UPDATE_AIM) {
            this.turretYaw = buf.readFloat();
            this.turretPitch = buf.readFloat();
            this.previousTurretYaw = turretYaw;
            this.previousTurretPitch = turretPitch;
        } else if (dataId == SuSyDataCodes.UPDATE_ARTILLERY_TARGET) {
            this.targetX = buf.readDouble();
            this.targetY = buf.readDouble();
            this.targetZ = buf.readDouble();
            this.highAngle = buf.readBoolean();
        } else if (dataId == SuSyDataCodes.UPDATE_ARTILLERY_MUZZLE_VELOCITY) {
            this.muzzleVelocity = buf.readDouble();
        } else if (dataId == SuSyDataCodes.UPDATE_ARTILLERY_PROPELLANT_CHARGES) {
            this.propellantChargeCount = Math.clamp(buf.readVarInt(),
                    MIN_PROPELLANT_CHARGE_COUNT, MAX_PROPELLANT_CHARGE_COUNT);
        } else {
            super.receiveCustomData(dataId, buf);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockPos getLightPos() {
        if (this.lightPos == null) {
            this.lightPos = getPos().offset(EnumFacing.UP, 1).offset(getFrontFacing(), 1);
        }
        return lightPos;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public Vec3i getTransformation() {
        if (this.transformation == null) {
            EnumFacing front = getFrontFacing();
            EnumFacing upwards = getUpwardsFacing();
            boolean flipped = isFlipped();
            EnumFacing back = front.getOpposite();
            EnumFacing up = RelativeDirection.UP.getRelativeFacing(front, upwards, flipped);

            int xOff = back.getXOffset();
            int yOff = back.getYOffset() + up.getYOffset();
            int zOff = back.getZOffset();

            this.transformation = new Vec3i(xOff, yOff, zOff);
        }
        return transformation;
    }

    public void setArtilleryState(ArtilleryState state) {
        if (this.state == state) {
            return;
        } else {
            // Handling firing here because it seems the easiest
            if (state == ArtilleryState.FIRING) {
                boolean fired = false;
                Vec3d muzzlePos = getMuzzlePos();
                if (!getWorld().isRemote) {
                    SoundPropagation.emit(getWorld(), muzzlePos, SoundProfiles.ARTILLERY_SHOT, 1.0D);
                    fired = addShellToSimulation();
                    if (fired) {
                        consumeFiringSupplies();
                    }
                }
                if (fired) {
                    this.state = state;
                    this.writeCustomData(SuSyDataCodes.UPDATE_RENDER_STATE, buf -> buf.writeEnumValue(state));
                } else {
                    return;
                }
            }

            this.state = state;
            this.writeCustomData(SuSyDataCodes.UPDATE_RENDER_STATE, buf -> buf.writeEnumValue(state));
        }
    }

    @SideOnly(Side.CLIENT)
    protected void spawnFiringParticles(Vec3d pos, Vec3d dir) {
        Random random = this.getWorld().rand;
        for (int i = 0; i < 4; i++) {
            double spread = 0.08;
            Vec3d randomDir = dir.add(
                    (random.nextDouble() - 0.5) * spread,
                    (random.nextDouble() - 0.5) * spread,
                    (random.nextDouble() - 0.5) * spread).normalize();
            double speed = 0.85 + random.nextDouble() * 0.3;
            SusyParticleSmokeLarge smoke = new SusyParticleSmokeLarge(
                    this.getWorld(),
                    pos.x, pos.y, pos.z,
                    randomDir.x * speed,
                    randomDir.y * speed,
                    randomDir.z * speed,
                    15.0F);
            Minecraft.getMinecraft().effectRenderer.addEffect(smoke);
        }
    }

    @Override
    public void registerControllers(AnimationData animationData) {
        animationData.addAnimationController(new AnimationController<>(this, "controller", 0.0F, this::predicate));
    }

    @SideOnly(Side.CLIENT)
    private <T extends MetaTileEntity & IAnimatableMTE> PlayState predicate(AnimationEvent<T> event) {
        if (!isStructureFormed()) {
            return PlayState.STOP;
        }

        if (state == ArtilleryState.DEPLOYING) {
            event.getController().setAnimation(
                    new AnimationBuilder().playOnce("deployment"));

            return PlayState.CONTINUE;

        } else if (state == ArtilleryState.FIRING) {
            if (fireTicks >= 10) return PlayState.STOP;
            event.getController().setAnimation(
                    new AnimationBuilder().playOnce("fire"));

            return PlayState.CONTINUE;
        }

        event.getController().clearAnimationCache();
        return PlayState.STOP;
    }

    @Override
    public AnimationFactory getFactory() {
        if (this.factory == null) {
            this.factory = new AnimationFactory(this);
        }
        return this.factory;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void renderMetaTileEntity(double x, double y, double z, float partialTicks) {
        if (isStructureFormed()) {
            IAnimatableMTE.super.renderMetaTileEntity(x, y, z, partialTicks);
        }
    }

    @Override
    public float getAimYaw() {
        return turretYaw;
    }

    @Override
    public float getAimPitch() {
        return turretPitch;
    }

    @Override
    public float getPreviousAimYaw() {
        return previousTurretYaw;
    }

    @Override
    public float getPreviousAimPitch() {
        return previousTurretPitch;
    }
}
