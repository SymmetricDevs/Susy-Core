package supersymmetry.common.entities;

import cam72cam.mod.entity.boundingbox.BoundingBox;
import com.cleanroommc.modularui.factory.GuiFactories;
import gregtech.api.GTValues;
import gregtech.api.GregTechAPI;
import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ReportedException;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;
import supersymmetry.api.rocketry.fuels.RocketFuelEntry;
import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.client.audio.MovingSoundRocket;
import supersymmetry.client.renderer.handler.IAlwaysRender;
import supersymmetry.client.renderer.particles.SusyParticleFlame;
import supersymmetry.client.renderer.particles.SusyParticleSmoke;
import supersymmetry.client.renderer.particles.SusyParticleSmokeLarge;
import supersymmetry.common.network.CPacketRocketInteract;
import supersymmetry.common.rocketry.RocketConfiguration;
import supersymmetry.common.rocketry.SuccessCalculation.LaunchResult;
import supersymmetry.integration.immersiverailroading.model.part.Rocket;

import java.util.List;

public class EntitySoyuzOrbiter extends EntityAbstractRocket {

    // how to make it wait and then act and then wait a bit
    // should probably add like automatic acting, instead of requiring spacebar every time

    /*@SideOnly(Side.CLIENT)
    private MovingSoundRocket soundRocket;*/

    private RocketConfiguration.MissionConfiguration currentMission;
    private int direction = 1; // -1 & 1 = down and up, 2 = x
    private int targetAltitude;
    private int targetVelocity;

    public EntitySoyuzOrbiter(World worldIn) {
        super(worldIn);
    }

    public void launchRocket() {
        if (this.isLaunched()) return;
        super.launchRocket();

        // check acting stuff
        // make sure that every player has been teleported first
        RocketConfiguration rocketConfiguration = this.getRocketConfiguration();
        List<RocketConfiguration.MissionConfiguration> missions = rocketConfiguration.getMissions();
        if (missions.isEmpty()) {
            if (currentMission == null) {
                this.setDead();
                // gg player
            }
            return;
        }

        currentMission = missions.removeFirst();
        this.setRocketConfiguration(rocketConfiguration);
        if (currentMission.destinationType == RocketConfiguration.DestinationType.HohmannTransfer) {
            this.targetAltitude = currentMission.altitude;
            if (this.posY > this.targetAltitude) {
                direction = -1;
            }
        } else if (currentMission.destinationType == RocketConfiguration.DestinationType.TransferInjection) {
            direction = 2;
            targetVelocity = 20;
        }
    }

    @Override
    public void setDead() {
        super.setDead();
        /*if (world.isRemote && soundRocket != null)
            soundRocket.stopPlaying();*/
    }

    @Override
    protected float getExplosionStrength() {
        return 50; // Needs to cover the player
    }

    @Override
    public RocketFuelEntry getFuel() {
        return null;
    }

    @Override
    public double getTurnAltitude() {
        return 0;
    }

    @Override
    public double getCargoMass() {
        return 0;
    }

    @SideOnly(Side.CLIENT)
    protected void spawnFlightParticles(boolean goingUp) {
        if (this.isDead) {
            return;
        }

        double offset = goingUp ? 0.2D : 0.5D;
        SusyParticleFlame flame1 = new SusyParticleFlame(this.world, this.posX + 0.8D, this.posY + 0.9D + offset,
                this.posZ + 0.2D, 1.5 * (GTValues.RNG.nextFloat() + 0.2) * 0.08, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.08);
        SusyParticleFlame flame2 = new SusyParticleFlame(this.world, this.posX + 0.8D, this.posY + 0.9D + offset,
                this.posZ - 0.2D, 1.5 * (GTValues.RNG.nextFloat() + 0.2) * 0.08, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.08);
        SusyParticleFlame flame3 = new SusyParticleFlame(this.world, this.posX - 0.8D, this.posY + 0.9D + offset,
                this.posZ + 0.2D, 1.5 * (GTValues.RNG.nextFloat() - 1.2) * 0.08, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.08);
        SusyParticleFlame flame4 = new SusyParticleFlame(this.world, this.posX - 0.8D, this.posY + 0.9D + offset,
                this.posZ - 0.2D, 1.5 * (GTValues.RNG.nextFloat() - 1.2) * 0.08, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.08);

        SusyParticleSmoke smoke1 = new SusyParticleSmoke(this.world, this.posX + 0.8D, this.posY + 0.9D + offset,
                this.posZ + 0.2D, 1.5 * (GTValues.RNG.nextFloat() + 0.2) * 0.16, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.16);
        SusyParticleSmoke smoke2 = new SusyParticleSmoke(this.world, this.posX + 0.8D, this.posY + 0.9D + offset,
                this.posZ - 0.2D, 1.5 * (GTValues.RNG.nextFloat() + 0.2) * 0.16, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.16);
        SusyParticleSmoke smoke3 = new SusyParticleSmoke(this.world, this.posX - 0.8D, this.posY + 0.9D + offset,
                this.posZ + 0.2D, 1.5 * (GTValues.RNG.nextFloat() - 1.2) * 0.16, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.16);
        SusyParticleSmoke smoke4 = new SusyParticleSmoke(this.world, this.posX - 0.8D, this.posY + 0.9D + offset,
                this.posZ - 0.2D, 1.5 * (GTValues.RNG.nextFloat() - 1.2) * 0.16, -1.5,
                1.5 * (GTValues.RNG.nextFloat() - 0.5) * 0.16);

        Minecraft.getMinecraft().effectRenderer.addEffect(smoke1);
        Minecraft.getMinecraft().effectRenderer.addEffect(smoke2);
        Minecraft.getMinecraft().effectRenderer.addEffect(smoke3);
        Minecraft.getMinecraft().effectRenderer.addEffect(smoke4);

        Minecraft.getMinecraft().effectRenderer.addEffect(flame1);
        Minecraft.getMinecraft().effectRenderer.addEffect(flame2);
        Minecraft.getMinecraft().effectRenderer.addEffect(flame3);
        Minecraft.getMinecraft().effectRenderer.addEffect(flame4);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        if (!world.isRemote) {
            // should never land tho
            /*if (!this.onGround && this.motionY < 0.0D && this.posY < 256) {
                // Lerp between motionY and 0.5 at 10%
                this.motionY = MathHelper.clampedLerp(this.motionY, -0.5F, 0.1D);
            }*/

            if (this.isLaunched()) {
                if (this.direction != 2) {
                    if (this.motionY < 10.D) {
                        if (this.motionY < 1.D) {
                            this.motionY += 0.1;
                        }
                        this.motionY *= 1.1D;
                    }
                    // add smth to slow it down closer to the destination
                } else {
                    this.motionX += 1;
                }
                //this.handleCollidedBlocks(true);
                if ((this.direction == 1 && this.posY >= this.targetAltitude) || (this.direction == -1 || this.posY <= this.targetAltitude)) {
                    this.setLaunched(false);
                }

                if (this.direction == 2 && this.motionX >= this.targetVelocity) {
                    // teleport to destination orbit
                       this.act();
                }
            }
            /*if (this.posY > 1000 && isLaunched()) {
                if (this.hasActed()) {
                    this.setDead();
                } else {
                    act();
                    this.setActed(true);
                }
            }*/
        } else {
            if (this.isLaunched()) {
                this.spawnFlightParticles(true);
            }
        }
    }

    /*@SideOnly(Side.CLIENT)
    public void setupRocketSound() {
        this.soundRocket = new MovingSoundRocket(this);
        Minecraft.getMinecraft().getSoundHandler().playSound(this.soundRocket);
    }*/

    @Override
    public double getMountedYOffset() {
        return 5D;
    }

    @Override
    protected void removePassenger(@NotNull Entity passenger) {
        // should not be able to remove a passenger for now - will always be in space
        /*if (this.canPlayerDismount()) {
            super.removePassenger(passenger);
            if (passenger instanceof EntityLiving living) {
                living.setNoAI(false);
            }
        }*/
    }

    @Override
    public void updatePassenger(@NotNull Entity passenger) {
        super.updatePassenger(passenger);
        float xOffset = MathHelper.sin(this.rotationYaw * 0.1F);
        float zOffset = MathHelper.cos(this.rotationYaw * 0.1F);
        passenger.setPosition(this.posX + (double) (0.1F * xOffset),
                this.posY + (double) (this.height * 0.2F) + passenger.getYOffset() + 0.0D,
                this.posZ - (double) (0.1F * zOffset));

        if (passenger instanceof EntityLivingBase) {
            ((EntityLivingBase) passenger).renderYawOffset = this.rotationYaw;
        }
    }

    @Override
    public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (!player.world.isRemote && player.isSneaking()) {
            //GuiFactories.entity().open(player, this);
            return true;
        }
        player.startRiding(this);
        return false;
    }

    @Override // The override is about leashing the rocket, which makes it alright to
    // completely ignore
    public EnumActionResult applyPlayerInteraction(EntityPlayer player, Vec3d hitVec, EnumHand hand) {
        if (player.isRidingSameEntity(this) || hitVec.length() > 7)
            return EnumActionResult.PASS;
        if (!this.world.isRemote) {
            processInitialInteract(player, hand);
        } else {
            GregTechAPI.networkHandler.sendToServer(new CPacketRocketInteract(this, hand, hitVec));
        }
        return EnumActionResult.SUCCESS;
    }
}
