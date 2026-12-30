package supersymmetry.common.entities;

import java.util.List;

import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.Nullable;

import gregtech.api.GregTechAPI;
import gregtech.client.particle.GTParticleManager;
import gregtech.modules.ModuleManager;
import supersymmetry.Supersymmetry;
import supersymmetry.api.items.CargoItemStackHandler;
import supersymmetry.api.metatileentity.IRocketFueler;
import supersymmetry.api.rocketry.fuels.RocketFuelEntry;
import supersymmetry.api.rocketry.rockets.AFSRendered;
import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.client.renderer.particles.SusyParticleRocketFlame;
import supersymmetry.common.advancement.SusyCriteriaTriggers;
import supersymmetry.common.network.CPacketRocketInteract;
import supersymmetry.common.rocketry.SuccessCalculation;
import supersymmetry.integration.baubles.BaublesModule;
import supersymmetry.modules.SuSyModules;

public abstract class EntityBlueprintRocket extends EntityAbstractRocket implements AFSRendered {

    protected static final float jerk = 0.0001F;

    protected static final DataParameter<String> FUEL = EntityDataManager.createKey(EntityBlueprintRocket.class,
            DataSerializers.STRING);
    protected static final DataParameter<Float> TURN_ALTITUDE = EntityDataManager.createKey(EntityBlueprintRocket.class,
            DataSerializers.FLOAT);
    private int maxFuelVolume;

    // Troll mode - rocket curves back towards launch pad
    protected static final DataParameter<Integer> LAUNCH_RESULT = EntityDataManager
            .createKey(EntityBlueprintRocket.class, DataSerializers.VARINT);
    protected static final DataParameter<BlockPos> CRASH_POSITION = EntityDataManager
            .createKey(EntityBlueprintRocket.class, DataSerializers.BLOCK_POS);

    public IRocketFueler fueler;

    private AbstractRocketBlueprint cachedBlueprint;
    private boolean blueprintParsed = false;

    public EntityBlueprintRocket(World worldIn) {
        super(worldIn);
        this.setSize(getRocketWidth(), getRocketHeight());
        rideCooldown = -1;
        ignoreFrustumCheck = true;
        isImmuneToFire = true;
    }

    public EntityBlueprintRocket(World worldIn, double x, double y, double z, float rotationYaw) {
        this(worldIn);
        this.setLocationAndAngles(x, y, z, rotationYaw, 0);
        double radius = getCollisionRadius();
        this.setEntityBoundingBox(
                new AxisAlignedBB(x - radius, y + 0.1, z - radius, x + radius, y + getRocketHeight(), z + radius));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(FUEL, "");
        this.dataManager.register(TURN_ALTITUDE, 0.0f);
        this.dataManager.register(LAUNCH_RESULT, SuccessCalculation.LaunchResult.LAUNCHES.ordinal());
        this.dataManager.register(CRASH_POSITION, BlockPos.ORIGIN);
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        AbstractRocketBlueprint blueprint = getBlueprint();
        // Without a blueprint, this is only for testing
        this.maxFuelVolume = blueprint != null ? (int) blueprint.getFuelVolume() : 1;
        // This also runs whenever the rocket is loaded from disk, when the cargo has already been read
        if (this.cargo == null || this.cargo.getMaxVolume() == 0) {
            this.cargo = createCargo(blueprint);
        }
    }

    protected CargoItemStackHandler createCargo(@Nullable AbstractRocketBlueprint blueprint) {
        return blueprint != null ? new CargoItemStackHandler((int) blueprint.getCargoVolume(), Integer.MAX_VALUE) :
                new CargoItemStackHandler(10000, 10000);
    }

    @SideOnly(Side.CLIENT)
    protected void spawnFlightParticles() {
        for (double[] engine : getEngineOffsets()) {
            double x = this.posX + engine[0];
            double z = this.posZ + engine[1];
            SusyParticleRocketFlame smoke = new SusyParticleRocketFlame(this.world, x, this.posY, z,
                    1.5 * (getRNG().nextFloat() - 0.5) * 0.16, -1.5, 1.5 * (getRNG().nextFloat() - 0.5) * 0.16);
            GTParticleManager.INSTANCE.addEffect(smoke);
        }
    }

    /**
     * Horizontal (x, z) offsets of each engine bell, for exhaust particles.
     */
    protected abstract double[][] getEngineOffsets();

    @Override
    public boolean canBeCollidedWith() {
        return true; // This needs to be true to allow passengers
    }

    @Override
    protected void collideWithNearbyEntities() {
        // do nothing ourselves, although other entities will still collide with us
    }

    @Override
    public EnumPushReaction getPushReaction() {
        return EnumPushReaction.IGNORE; // for pistons
    }

    protected abstract float getRocketWidth();

    protected abstract float getRocketHeight();

    /**
     * Half-width of the collision box. Wider than the hull so that it covers the
     * strap-on boosters.
     */
    protected abstract double getCollisionRadius();

    /**
     * Half-width of the rendered model's bounding box.
     */
    protected abstract double getModelRadius();

    /**
     * Lowest point on the hull, in blocks above the base, where a player can climb
     * aboard.
     */
    protected abstract double getBoardingWindowMin();

    /**
     * Highest point on the hull, in blocks above the base, where a player can climb
     * aboard.
     */
    protected abstract double getBoardingWindowMax();

    @Override // The override is about leashing the rocket, which makes it alright to
              // completely ignore
    public EnumActionResult applyPlayerInteraction(EntityPlayer player, Vec3d hitVec, EnumHand hand) {
        if (player.isRidingSameEntity(this) || hitVec.y < getBoardingWindowMin() || hitVec.y > getBoardingWindowMax())
            return EnumActionResult.PASS;
        if (!this.world.isRemote) {
            player.startRiding(this);
        } else {
            GregTechAPI.networkHandler.sendToServer(new CPacketRocketInteract(this, hand, hitVec));
        }
        return EnumActionResult.SUCCESS;
    }

    public void updatePassenger(Entity passenger) {
        super.updatePassenger(passenger);
        if (this.isPassenger(passenger)) {
            double yawRad = Math.toRadians(this.rotationYaw);
            double pitchRad = Math.toRadians(this.rotationPitch);
            passenger.setPosition(this.posX + this.getMountedYOffset() * -Math.sin(yawRad) * Math.sin(pitchRad),
                    this.posY + this.getMountedYOffset() * Math.cos(pitchRad) + passenger.getYOffset(),
                    this.posZ + this.getMountedYOffset() * Math.cos(yawRad) * Math.sin(pitchRad));
        }
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        boolean launched = this.isLaunched();

        if (launched) {
            int flightTime = getFlightTime();
            float startPos = this.getStartPos();
            this.prevPosX = this.posX;
            this.prevPosY = this.posY;
            this.prevPosZ = this.posZ;

            if (this.getLaunchResult() == SuccessCalculation.LaunchResult.EXPLODES && this.posY > 400) {
                this.explode();
            }

            // Troll mode: curve the rocket back towards the launch pad
            if (this.getLaunchResult() == SuccessCalculation.LaunchResult.CRASHES && flightTime > 240) {
                if (this.getCrashPosition() == null || this.getCrashPosition().getY() == 0) {
                    BlockPos targetPos = this.getPosition().add(((Math.random() * 2) - 1) * 1000, 0,
                            ((Math.random() * 2) - 1) * 1000);
                    // Mostly clear out Y
                    this.setCrashPosition(targetPos.down(targetPos.getY() + 1));
                }
                moveToCrash(flightTime);
            } else {
                // Normal flight
                this.motionY = jerk * Math.pow(getFlightTime(), 2) / 2;
                this.setPosition(this.posX, startPos + jerk * Math.pow(flightTime, 3) / 6, this.posZ);
            }

            this.setFlightTime(flightTime + 1);

            if (flightTime % 2 == 0 && getEntityWorld().isRemote) {
                this.spawnFlightParticles();
            }

            if (!world.isRemote) {
                for (Entity passenger : this.getPassengers()) {
                    if (passenger instanceof EntityPlayerMP) {
                        SusyCriteriaTriggers.ROCKET_LAUNCH.trigger((EntityPlayerMP) passenger);
                    }
                }
            }

            AxisAlignedBB aabb = this.getEntityBoundingBox();
            aabb = new AxisAlignedBB(aabb.minX, aabb.maxY - 1, aabb.minZ, aabb.maxX, aabb.maxY, aabb.maxZ);
            if (this.world.collidesWithAnyBlock(aabb)) {
                this.explode();
            }

            List<Entity> collidingEntities = this.world.getEntitiesWithinAABBExcludingEntity(this,
                    this.getEntityBoundingBox());

            for (Entity entity : collidingEntities) {
                if (!entity.isRidingSameEntity(this))
                    entity.attackEntityFrom(DamageSource.FLY_INTO_WALL, (float) this.motionY * 10.f);
            }

            if (this.posY > 100000 && this.getLaunchResult() == SuccessCalculation.LaunchResult.LAUNCHES) {
                if (this.hasActed()) {
                    this.setDead();
                } else {
                    act();
                    this.setActed(true);
                }
            }
        }
    }

    private void moveToCrash(int flightTime) {
        double dx = this.getCrashPosition().getX() + 0.5 - this.posX;
        double dy = this.getCrashPosition().getY() - this.posY;
        double dz = this.getCrashPosition().getZ() + 0.5 - this.posZ;
        Vec3d toTarget = new Vec3d(dx, dy, dz).normalize();

        // Current heading, using the same yaw/pitch basis as the renderer and updatePassenger
        // (pitch is the angle from +Y, so a nose-down rocket has pitch > 90)
        double yawRad = Math.toRadians(this.rotationYaw);
        double pitchRad = Math.toRadians(this.rotationPitch);
        Vec3d heading = new Vec3d(-Math.sin(yawRad) * Math.sin(pitchRad), Math.cos(pitchRad),
                Math.cos(yawRad) * Math.sin(pitchRad));

        // Turn the heading towards the target by at most maxTurn per tick (constant-rate arc, no overshoot).
        // Turn rate increases with flight time (rocket becomes more unstable)
        double maxTurn = Math.toRadians(Math.min(1.0 + (flightTime - 240) * 0.02, 6.0));
        double angle = Math.acos(MathHelper.clamp(heading.dotProduct(toTarget), -1.0, 1.0));
        if (angle <= maxTurn) {
            heading = toTarget;
        } else if (Math.sin(angle) > 1e-6) {
            // Slerp a fraction maxTurn / angle of the way
            double sinAngle = Math.sin(angle);
            double a = Math.sin(angle - maxTurn) / sinAngle;
            double b = Math.sin(maxTurn) / sinAngle;
            heading = heading.scale(a).add(toTarget.scale(b)).normalize();
        } else {
            // Pointing directly away from the target: tip over in the current yaw direction
            heading = new Vec3d(-Math.sin(yawRad) * Math.sin(maxTurn), -Math.cos(maxTurn),
                    Math.cos(yawRad) * Math.sin(maxTurn));
        }

        // Convert back to yaw/pitch. Yaw is undefined when the heading is (nearly) vertical, so keep the old one
        double horizontal = Math.sqrt(heading.x * heading.x + heading.z * heading.z);
        if (horizontal > 1e-3) {
            this.rotationYaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
        }
        this.rotationPitch = (float) Math.toDegrees(Math.atan2(horizontal, heading.y));

        double speed = Math.max(jerk * Math.pow(flightTime, 2) / 2, 20);
        this.motionX = heading.x * speed;
        this.motionY = heading.y * speed;
        this.motionZ = heading.z * speed;

        // Not setPositionAndRotation: it clamps pitch to [-90, 90], which would stop the nose from ever pointing down
        this.setPosition(this.posX + this.motionX, this.posY + this.motionY, this.posZ + this.motionZ);
    }

    public int getFuelVolume() {
        return this.maxFuelVolume;
    }

    public void setLaunchResult(SuccessCalculation.LaunchResult result) {
        this.dataManager.set(LAUNCH_RESULT, result.ordinal());
    }

    public SuccessCalculation.LaunchResult getLaunchResult() {
        return SuccessCalculation.LaunchResult.values()[this.dataManager.get(LAUNCH_RESULT)];
    }

    public BlockPos getCrashPosition() {
        return this.dataManager.get(CRASH_POSITION);
    }

    public void setCrashPosition(BlockPos pos) {
        this.dataManager.set(CRASH_POSITION, pos);
    }

    public void setFuel(RocketFuelEntry fuelEntry) {
        this.dataManager.set(FUEL, fuelEntry.getFuelKey());
    }

    public void setTurnAltitude(double turnAltitude) {
        this.dataManager.set(TURN_ALTITUDE, (float) turnAltitude);
    }

    @Override
    public RocketFuelEntry getFuel() {
        return RocketFuelEntry.fromFuelKey(this.dataManager.get(FUEL));
    }

    @Override
    public double getTurnAltitude() {
        return this.dataManager.get(TURN_ALTITUDE);
    }

    /**
     * The blueprint this rocket was built from, or null if it was spawned without
     * one.
     */
    public @Nullable AbstractRocketBlueprint getBlueprint() {
        if (!this.getEntityData().hasKey("rocket")) {
            return null;
        }
        if (!blueprintParsed) {
            blueprintParsed = true;
            cachedBlueprint = AbstractRocketBlueprint.fromTag(this.getEntityData().getCompoundTag("rocket"));
        }
        return cachedBlueprint;
    }

    public void launchRocket() {
        if (!world.isRemote) {
            NBTTagCompound rocketNBT = this.getEntityData().getCompoundTag("rocket");
            AbstractRocketBlueprint blueprint = this.getEntityData().hasKey("rocket") ?
                    AbstractRocketBlueprint.fromTag(rocketNBT) : null;
            if (blueprint == null) {
                this.setLaunchResult(SuccessCalculation.LaunchResult.EXPLODES);
            } else if (this.getPassengers().stream()
                    .noneMatch((entity -> entity instanceof EntityPlayer player && player.isCreative()))) {
                        this.setLaunchResult(blueprint.calculateSuccess(this, rocketNBT.getLong("AFSimprovement")));
                    } else {
                        this.setLaunchResult(SuccessCalculation.LaunchResult.LAUNCHES);
                    }
        }
        super.launchRocket();
    }

    @Override
    protected void updateFallState(double y, boolean onGroundIn, IBlockState state, BlockPos pos) {}

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        this.blueprintParsed = false;
        this.setLaunched(compound.getBoolean("Launched"));
        this.setCountdownStarted(compound.getBoolean("CountdownStarted"));
        this.setAge(compound.getInteger("Age"));
        this.setActed(compound.getBoolean("Acted"));
        this.setLaunchTime(compound.getInteger("LaunchTime"));
        this.setFlightTime(compound.getInteger("FlightTime"));
        this.setStartPos(compound.getFloat("StartPos"));
        // the datawatcher only syncs, so without this a fuelled rocket comes back from a
        // reload unfuelled and silently aborts its own countdown
        this.dataManager.set(FUEL, compound.getString("Fuel"));
        this.dataManager.set(TURN_ALTITUDE, compound.getFloat("TurnAltitude"));
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setBoolean("Launched", this.isLaunched());
        compound.setBoolean("CountdownStarted", this.isCountdownStarted());
        compound.setInteger("Age", this.getAge());
        compound.setBoolean("Acted", this.hasActed());
        compound.setInteger("LaunchTime", this.getLaunchTime());
        compound.setInteger("FlightTime", this.getFlightTime());
        compound.setFloat("StartPos", this.getStartPos());
        compound.setString("Fuel", this.dataManager.get(FUEL));
        compound.setFloat("TurnAltitude", this.dataManager.get(TURN_ALTITUDE));
    }

    @Override
    public double getCargoMass() {
        double mass = 0;
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof EntityPlayer player) {
                mass += 70;
                for (ItemStack stack : player.inventory.mainInventory) {
                    mass += (double) CargoItemStackHandler.getMass(stack) / 1000;
                }
                for (ItemStack stack : player.inventory.armorInventory) {
                    mass += (double) CargoItemStackHandler.getMass(stack) / 1000;
                }
                for (ItemStack stack : player.inventory.offHandInventory) {
                    mass += (double) CargoItemStackHandler.getMass(stack) / 1000;
                }
                if (ModuleManager.getInstance().isModuleEnabled(Supersymmetry.MODID, SuSyModules.MODULE_BAUBLES)) {
                    mass += (double) BaublesModule.getBaubleMass(player) / 1000;
                }
            }
        }
        return mass + (double) cargo.mass() / 1000;
    }

    @Override
    public AxisAlignedBB modelAABB() {
        double radius = getModelRadius();
        return new AxisAlignedBB(radius, getRocketHeight(), radius, -radius, 0, -radius);
    }

    public boolean canStartCountdown() {
        return fueler != null && fueler.isFuelingComplete() &&
                !this.getEntityData().getCompoundTag(EntityAbstractRocket.ROCKET_CONFIG_KEY).isEmpty();
    }

    @Override
    public void startCountdown(int length) {
        super.startCountdown(length);
        if (isCountdownStarted()) { // did it work?
            fueler.launch();
        }
    }
}
