package supersymmetry.common.metatileentities.multi.warfare;

import static supersymmetry.api.util.SuSyUtility.susyId;

import java.util.ArrayList;
import java.util.Collection;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.pattern.PatternMatchContext;
import gregtech.api.util.RelativeDirection;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.MetaBlocks;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import supersymmetry.api.capability.SuSyDataCodes;
import supersymmetry.api.metatileentity.IAimable;
import supersymmetry.api.metatileentity.IAnimatableMTE;
import supersymmetry.api.warfare.ownership.IOwnedMachine;
import supersymmetry.api.warfare.ownership.Ownership;

public class MetaTileEntityLaserTurret extends MultiblockWithDisplayBase
                                       implements IOwnedMachine, IAnimatableMTE, IAimable {

    private static final String TAG_OWNERSHIP = "Ownership";

    // Pitch limits in degrees
    private static final float MIN_PITCH = -20.0F;
    private static final float MAX_PITCH = 89.9F;

    // Movement speed, degrees per tick
    private static final float YAW_SPEED = 10.0F;
    private static final float PITCH_SPEED = 10.0F;

    // The deploy animation is 2 seconds long
    private static final int DEPLOY_DURATION = 40;

    // Turret pivot height in the model, in blocks above the controller block origin
    private static final double TURRET_PIVOT_Y = 0.5D + 26.0D / 16.0D;

    @Nullable private Vec3d nextTargetPos;
    private float targetYaw;
    private float targetPitch;
    private float aimYaw;
    private float aimPitch;
    private float previousAimYaw;
    private float previousAimPitch;

    private boolean isDeployed;
    private int deployTicks;

    private Ownership ownership = Ownership.NONE;

    @SideOnly(Side.CLIENT)
    private AnimationFactory factory;
    @Nullable private Collection<BlockPos> hiddenBlocks;
    private AxisAlignedBB renderBounding;
    private Vec3i transformation;
    private BlockPos lightPos;

    public MetaTileEntityLaserTurret(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    protected void updateFormedValid() {
        if (!isDeployed) {
            deployTicks++;
            if (deployTicks >= DEPLOY_DURATION) {
                isDeployed = true;
                markDirty();
                writeCustomData(SuSyDataCodes.UPDATE_RENDER_STATE, buf -> buf.writeBoolean(true));
            }
            return;
        }

        updateTargetAngles();
        float nextYaw = approachAngle(aimYaw, targetYaw, YAW_SPEED);
        float nextPitch = approach(aimPitch, targetPitch, PITCH_SPEED);
        if (nextYaw != aimYaw || nextPitch != aimPitch) {
            aimYaw = nextYaw;
            aimPitch = nextPitch;
            writeCustomData(SuSyDataCodes.UPDATE_AIM, buf -> {
                buf.writeFloat(aimYaw);
                buf.writeFloat(aimPitch);
            });
        }
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.hiddenBlocks = context.getOrDefault("Hidden", new ArrayList<>());
        // This will only be called on a server side world
        // so actually no need to check !world.isRemote
        if (this.getWorld() != null) {
            disableBlockRendering(true);
            if (!isDeployed) {
                deployTicks = 0;
            }
            writeCustomData(SuSyDataCodes.UPDATE_RENDER_STATE, buf -> buf.writeBoolean(isDeployed));
        }
    }

    @Override
    public void invalidateStructure() {
        super.invalidateStructure();
        disableBlockRendering(false);
    }

    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("II", "  ", "  ")
                .aisle("IS", "  ", "  ")
                .where('I', states(getCasingState()).or(abilities(MultiblockAbility.INPUT_ENERGY)))
                .where(' ', air())
                .where('S', selfPredicate())
                .build();
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        return Textures.SOLID_STEEL_CASING;
    }

    private static IBlockState getCasingState() {
        return MetaBlocks.METAL_CASING.getState(BlockMetalCasing.MetalCasingType.STEEL_SOLID);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityLaserTurret(metaTileEntityId);
    }

    @Override
    public ResourceLocation textureRL() {
        return susyId("textures/geo/laser_turret/laser_turret.png");
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        if (this.renderBounding == null) {
            EnumFacing front = getFrontFacing();
            // The right side of the controller, not from the player's perspective
            EnumFacing right = RelativeDirection.RIGHT.getRelativeFacing(front, getUpwardsFacing(), isFlipped());
            EnumFacing up = RelativeDirection.UP.getRelativeFacing(front, getUpwardsFacing(), isFlipped());

            BlockPos pos = getPos();

            var v1 = pos.offset(right, 1);
            var v2 = pos.offset(up, 3).offset(front.getOpposite(), 1);
            this.renderBounding = new AxisAlignedBB(v1, v2);
        }
        return renderBounding;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public Vec3i getTransformation() {
        if (this.transformation == null) {
            this.transformation = new Vec3i(0, 0, 0);
        }
        return transformation;
    }

    @Override
    @Nullable public Collection<BlockPos> getHiddenBlocks() {
        return hiddenBlocks;
    }

    public void setNextTargetPos(@Nullable Vec3d targetPos) {
        this.nextTargetPos = targetPos;
    }

    @Nullable public Vec3d getNextTargetPos() {
        return nextTargetPos;
    }

    private Vec3d getTurretPivot() {
        EnumFacing front = getFrontFacing();
        EnumFacing back = front.getOpposite();
        EnumFacing left = RelativeDirection.LEFT.getRelativeFacing(front, getUpwardsFacing(), isFlipped());
        BlockPos pos = getPos();
        // The model's turret pivot is half a block to the left and half a block behind the controller.
        return new Vec3d(
                pos.getX() + 0.5D + (left.getXOffset() + back.getXOffset()) * 0.5D,
                pos.getY() + TURRET_PIVOT_Y,
                pos.getZ() + 0.5D + (left.getZOffset() + back.getZOffset()) * 0.5D);
    }

    private void updateTargetAngles() {
        if (nextTargetPos == null) {
            targetYaw = 0.0F;
            targetPitch = 0.0F;
            return;
        }

        Vec3d pivot = getTurretPivot();
        double dx = nextTargetPos.x - pivot.x;
        double dy = nextTargetPos.y - pivot.y;
        double dz = nextTargetPos.z - pivot.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        double worldYaw = Math.toDegrees(Math.atan2(dx, -dz));
        targetYaw = wrapAngle((float) (getFrontFacing().getHorizontalAngle() + 180.0D - worldYaw));
        targetPitch = (float) Math.clamp(Math.toDegrees(Math.atan2(dy, horizontal)),
                (double) MIN_PITCH, (double) MAX_PITCH);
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
    public boolean isAimingEnabled() {
        return isDeployed;
    }

    @Override
    public String getPitchBoneName() {
        // The gun bone keeps its authored rest rotation and deploy animation;
        // aim pitch is applied by its dedicated parent pivot bone instead.
        return "aim";
    }

    @Override
    public float getAimYaw() {
        return aimYaw;
    }

    @Override
    public float getAimPitch() {
        return aimPitch;
    }

    @Override
    public float getPreviousAimYaw() {
        return previousAimYaw;
    }

    @Override
    public float getPreviousAimPitch() {
        return previousAimPitch;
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
        if (!isDeployed) {
            event.getController().setAnimation(new AnimationBuilder().playOnce("deploy"));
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

    @Override
    public boolean hasMaintenanceMechanics() {
        return false;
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
    public void renderMetaTileEntity(double x, double y, double z, float partialTicks) {
        if (isStructureFormed()) {
            IAnimatableMTE.super.renderMetaTileEntity(x, y, z, partialTicks);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setBoolean("IsDeployed", isDeployed);
        compound.setFloat("AimYaw", aimYaw);
        compound.setFloat("AimPitch", aimPitch);
        Ownership.writeToNBT(ownership, compound, TAG_OWNERSHIP);
        return compound;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        isDeployed = compound.getBoolean("IsDeployed");
        aimYaw = compound.getFloat("AimYaw");
        aimPitch = compound.getFloat("AimPitch");
        previousAimYaw = aimYaw;
        previousAimPitch = aimPitch;
        ownership = Ownership.readFromNBT(compound, TAG_OWNERSHIP);
    }

    @Override
    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeBoolean(isDeployed);
        buf.writeFloat(aimYaw);
        buf.writeFloat(aimPitch);
    }

    @Override
    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        isDeployed = buf.readBoolean();
        aimYaw = buf.readFloat();
        aimPitch = buf.readFloat();
        previousAimYaw = aimYaw;
        previousAimPitch = aimPitch;
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        if (dataId == SuSyDataCodes.UPDATE_RENDER_STATE) {
            isDeployed = buf.readBoolean();
        } else if (dataId == SuSyDataCodes.UPDATE_AIM) {
            previousAimYaw = aimYaw;
            previousAimPitch = aimPitch;
            aimYaw = buf.readFloat();
            aimPitch = buf.readFloat();
        } else {
            super.receiveCustomData(dataId, buf);
        }
    }

    @Override
    public void setOwnership(@Nullable Ownership ownership) {
        Ownership next = ownership == null ? Ownership.NONE : ownership;
        if (!this.ownership.equals(next)) {
            this.ownership = next;
            markDirty();
        }
    }

    @Override
    public Ownership getOwnership() {
        return ownership;
    }
}
