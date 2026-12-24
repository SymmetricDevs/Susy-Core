package supersymmetry.common.metatileentities.multi.warfare;

import static gregtech.api.util.RelativeDirection.*;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;

import codechicken.lib.vec.Vector3;
import gregtech.api.capability.GregtechDataCodes;
import gregtech.api.metatileentity.IFastRenderMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.util.GTUtility;
import gregtech.api.util.RelativeDirection;
import gregtech.api.util.interpolate.Eases;
import gregtech.client.particle.GTLaserBeamParticle;
import gregtech.client.particle.GTParticleManager;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.IRenderSetup;
import gregtech.client.renderer.texture.Textures;
import gregtech.client.shader.postprocessing.BloomEffect;
import gregtech.client.shader.postprocessing.BloomType;
import gregtech.client.utils.*;
import gregtech.common.ConfigHolder;
import supersymmetry.common.blocks.SuSyBlocks;
import supersymmetry.common.blocks.warfare.BlockIronCurtainCasing;

public class MetaTileEntityIronCurtain extends MultiblockWithDisplayBase
                                       implements IFastRenderMetaTileEntity, IBloomEffect {

    private static final ResourceLocation LASER_LOCATION = GTUtility.gregtechId("textures/fx/laser/laser.png");
    private static final ResourceLocation LASER_HEAD_LOCATION = GTUtility
            .gregtechId("textures/fx/laser/laser_start.png");

    @SideOnly(Side.CLIENT)
    private GTLaserBeamParticle[] beamParticles;
    private int beamCount = 0;

    private int ringColor = 0xFFFF0000;
    private int height = 5;

    @SideOnly(Side.CLIENT)
    private boolean registeredBloomRenderTicket;

    public MetaTileEntityIronCurtain(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    protected void updateFormedValid() {
        if (!this.getWorld().isRemote) {
            if (this.isFirstTick()) {
                this.calculateHeight();
            }
        }
    }

    @Override
    public void update() {
        super.update();
        if (beamCount == 0) {
            this.beamCount = 1; // Just force spawning it like this for now
            writeCustomData(GregtechDataCodes.UPDATE_PARTICLE, this::writeParticles);
        }
    }

    @Override
    public void onRemoval() {
        super.onRemoval();
        if (getWorld().isRemote && beamParticles != null) {
            for (GTLaserBeamParticle particle : beamParticles) {
                if (particle != null) {
                    particle.setExpired();
                }
            }
            beamParticles = null;
        }
    }

    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start(RIGHT, FRONT, UP)
                .aisle("  CCCCC  ", " CCCCCCC ", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC",
                        " CCCCCCC ", "  CCCCC  ")
                .aisle("  CCSCC  ", " CCCCCCC ", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC",
                        " CCCCCCC ", "  CCCCC  ")
                .aisle("  CCCCC  ", " CCCCCCC ", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC",
                        " CCCCCCC ", "  CCCCC  ")
                .aisle("         ", "         ", "   BBB   ", "  BB#BB  ", "  B###B  ", "  BB#BB  ", "   BBB   ",
                        "         ", "         ")
                .setRepeatable(5, 200)
                .aisle("         ", "         ", "         ", "   TTT   ", "   TTT   ", "   TTT   ", "         ",
                        "         ", "         ")
                .aisle("         ", "         ", "   TTT   ", "  THHHT  ", "  THHHT  ", "  THHHT  ", "   TTT   ",
                        "         ", "         ")
                .aisle("         ", "   TTT   ", "  THHHT  ", " THHHHHT ", " THHHHHT ", " THHHHHT ", "  THHHT  ",
                        "   TTT   ", "         ")
                .aisle("   TTT   ", "  THHHT  ", " THHHHHT ", "THHHHHHHT", "THHHHHHHT", "THHHHHHHT", " THHHHHT ",
                        "  THHHT  ", "   TTT   ")
                .aisle("   TTT   ", "  THHHT  ", " THHHHHT ", "THHHHHHHT", "THHHHHHHT", "THHHHHHHT", " THHHHHT ",
                        "  THHHT  ", "   TTT   ")
                .aisle("   TTT   ", "  THHHT  ", " THHHHHT ", "THHHHHHHT", "THHHHHHHT", "THHHHHHHT", " THHHHHT ",
                        "  THHHT  ", "   TTT   ")
                .aisle("         ", "   TTT   ", "  THHHT  ", " THHHHHT ", " THHHHHT ", " THHHHHT ", "  THHHT  ",
                        "   TTT   ", "         ")
                .aisle("         ", "         ", "   TTT   ", "  THHHT  ", "  THHHT  ", "  THHHT  ", "   TTT   ",
                        "         ", "         ")
                .aisle("         ", "         ", "         ", "   TTT   ", "   TTT   ", "   TTT   ", "         ",
                        "         ", "         ")
                .where('S', selfPredicate())
                .where('C', states(getCasingState()))
                .where('B', states(getCoilsState()))
                .where('T', states(getTopState()))
                .where('H', states(getInteriorState()))
                .where(' ', any())
                .where('#', air()).build();
    }

    private static IBlockState getCasingState() {
        return SuSyBlocks.IRON_CURTAIN_CASING.getState(BlockIronCurtainCasing.IronCurtainCasingType.CASING);
    }

    private static IBlockState getCoilsState() {
        return SuSyBlocks.IRON_CURTAIN_CASING.getState(BlockIronCurtainCasing.IronCurtainCasingType.COIL);
    }

    private static IBlockState getTopState() {
        return SuSyBlocks.IRON_CURTAIN_CASING.getState(BlockIronCurtainCasing.IronCurtainCasingType.TOP);
    }

    private static IBlockState getInteriorState() {
        return SuSyBlocks.IRON_CURTAIN_CASING.getState(BlockIronCurtainCasing.IronCurtainCasingType.COMPONENTS);
    }

    /**
     * Necessary because there doesn't seem to be a cleaner way to find out how many times an aisle is repeated
     * 
     * @return Not the hours I spent looking through pattern code to find a better way
     */
    private void calculateHeight() {
        BlockPos pos = this.getPos().offset(this.getFrontFacing().getOpposite(), 2);
        for (int i = 0; i < 200; i++) {
            if (this.getWorld().getBlockState(pos.offset(EnumFacing.UP, i + 2)) != getCoilsState()) {
                this.height = i;
                break;
            }
        }
    }

    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeInt(this.height);
        writeParticles(buf);
    }

    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        this.height = buf.readInt();
        readParticles(buf);
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        if (dataId == GregtechDataCodes.UPDATE_PARTICLE) {
            readParticles(buf);
        } else {
            super.receiveCustomData(dataId, buf);
        }
    }

    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        data.setInteger("height", this.height);
        data.setInteger("beamCount", this.beamCount);
        return super.writeToNBT(data);
    }

    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.height = data.getInteger("height");
        this.beamCount = data.getInteger("beamCount");
    }

    private void writeParticles(@NotNull PacketBuffer buf) {
        buf.writeVarInt(beamCount);
    }

    @SideOnly(Side.CLIENT)
    private void readParticles(@NotNull PacketBuffer buf) {
        if (beamParticles == null) {
            beamParticles = new GTLaserBeamParticle[1];
        }

        for (int i = 0; i < beamParticles.length; i++) {
            GTLaserBeamParticle particle = beamParticles[i];
            if (i < beamCount && particle == null) {

                Vector3 startPos = Vector3.fromBlockPos(this.getTopPos());
                Vector3 endPos = Vector3.fromBlockPos(this.getTargetPos());

                beamParticles[i] = createFiringParticles(startPos, endPos);

                // Don't forget to add particles
                GTParticleManager.INSTANCE.addEffect(beamParticles[i]);

            } else if (i >= beamCount && particle != null) {
                particle.setExpired();
                beamParticles[i] = null;
            }
        }
    }

    private BlockPos getTopPos() {
        return this.getPos().offset(this.upwardsFacing.getOpposite(), 4).offset(EnumFacing.UP, this.getHeight() + 6);
    }

    private BlockPos getTargetPos() {
        return BlockPos.ORIGIN; // For now targets the origin, to be changed with position of target
    }

    private int getHeight() {
        return this.height;
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return Textures.SOLID_STEEL_CASING;
    }

    @Override
    protected @NotNull ICubeRenderer getFrontOverlay() {
        return Textures.ASSEMBLER_OVERLAY;
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityIronCurtain(metaTileEntityId);
    }

    // Rendering code begins here, lasciate ogne speranza, voi ch’intrate
    public int getRenderHeight() {
        return 10 * this.getHeight();
    }

    public void setRingColor(int color) {
        this.ringColor = color;
    }

    public int getRingColor() {
        return this.ringColor;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(double x, double y, double z, float partialTicks) {
        if (!this.registeredBloomRenderTicket) {
            this.registeredBloomRenderTicket = true;
            BloomEffectUtil.registerBloomRender(MetaTileEntityIronCurtain.IronCurtainBloomSetup.INSTANCE,
                    getBloomType(), this, this);
        }
    }

    @NotNull @SideOnly(Side.CLIENT)
    private GTLaserBeamParticle createFiringParticles(Vector3 startPos, Vector3 endPos) {
        return new GTLaserBeamParticle(this, startPos, endPos, 20)
                .setBody(LASER_LOCATION)
                .setBeamHeight(1.f)
                .setDoubleVertical(true)
                .setHead(LASER_HEAD_LOCATION)
                .setHeadWidth(1.f)
                .setEmit(0.2f);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderBloomEffect(@NotNull BufferBuilder buffer, @NotNull EffectRenderContext context) {
        int color = RenderUtil.interpolateColor(this.getRingColor(), -1, Eases.QUAD_IN.getInterpolation(
                Math.abs((Math.abs(getOffsetTimer() % 50) + context.partialTicks()) - 25) / 25));
        float a = (float) (color >> 24 & 255) / 255.0F;
        float r = (float) (color >> 16 & 255) / 255.0F;
        float g = (float) (color >> 8 & 255) / 255.0F;
        float b = (float) (color & 255) / 255.0F;
        EnumFacing relativeBack = RelativeDirection.BACK.getRelativeFacing(getFrontFacing(), getUpwardsFacing(),
                isFlipped());
        EnumFacing.Axis axis = RelativeDirection.UP.getRelativeFacing(getFrontFacing(), getUpwardsFacing(), isFlipped())
                .getAxis();

        buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        RenderBufferHelper.renderRing(buffer,
                getPos().getX() - context.cameraX() + relativeBack.getXOffset() * 4 + 0.5,
                getPos().getY() - context.cameraY() + relativeBack.getYOffset() * 4 + 2.5 +
                        this.getHeight() * Eases.LINEAR.getInterpolation(Math
                                .abs((Math.abs(getOffsetTimer() % this.getRenderHeight()) + context.partialTicks())) /
                                this.getRenderHeight()),
                getPos().getZ() - context.cameraZ() + relativeBack.getZOffset() * 4 + 0.5,
                3.5, 0.2, 10, 20,
                r, g, b, a, axis);
        Tessellator.getInstance().draw();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldRenderBloomEffect(@NotNull EffectRenderContext context) {
        return context.camera().isBoundingBoxInFrustum(getRenderBoundingBox());
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        EnumFacing relativeRight = RelativeDirection.RIGHT.getRelativeFacing(getFrontFacing(), getUpwardsFacing(),
                isFlipped());
        EnumFacing relativeBack = RelativeDirection.BACK.getRelativeFacing(getFrontFacing(), getUpwardsFacing(),
                isFlipped());

        return new AxisAlignedBB(
                this.getPos().offset(relativeBack).offset(relativeRight, 6).offset(EnumFacing.UP, this.getHeight()),
                this.getPos().offset(relativeBack, 13).offset(relativeRight.getOpposite(), 6));
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

    @Override
    public boolean isGlobalRenderer() {
        return true;
    }

    private static BloomType getBloomType() {
        ConfigHolder.FusionBloom fusionBloom = ConfigHolder.client.shader.fusionBloom;
        return BloomType.fromValue(fusionBloom.useShader ? fusionBloom.bloomStyle : -1);
    }

    @SideOnly(Side.CLIENT)
    private static final class IronCurtainBloomSetup implements IRenderSetup {

        private static final MetaTileEntityIronCurtain.IronCurtainBloomSetup INSTANCE = new MetaTileEntityIronCurtain.IronCurtainBloomSetup();

        float lastBrightnessX;
        float lastBrightnessY;

        @Override
        public void preDraw(@NotNull BufferBuilder buffer) {
            BloomEffect.strength = (float) ConfigHolder.client.shader.fusionBloom.strength;
            BloomEffect.baseBrightness = (float) ConfigHolder.client.shader.fusionBloom.baseBrightness;
            BloomEffect.highBrightnessThreshold = (float) ConfigHolder.client.shader.fusionBloom.highBrightnessThreshold;
            BloomEffect.lowBrightnessThreshold = (float) ConfigHolder.client.shader.fusionBloom.lowBrightnessThreshold;
            BloomEffect.step = 1;

            lastBrightnessX = OpenGlHelper.lastBrightnessX;
            lastBrightnessY = OpenGlHelper.lastBrightnessY;
            GlStateManager.color(1, 1, 1, 1);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
            GlStateManager.disableTexture2D();
        }

        @Override
        public void postDraw(@NotNull BufferBuilder buffer) {
            GlStateManager.enableTexture2D();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastBrightnessX, lastBrightnessY);
        }
    }
}
