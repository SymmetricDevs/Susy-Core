package supersymmetry.common.metatileentities.multi.tank;

import static gregtech.api.capability.GregtechDataCodes.UPDATE_STRUCTURE_SIZE;

import java.util.Arrays;
import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import codechicken.lib.raytracer.CuboidRayTraceResult;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregtech.api.capability.impl.FilteredFluidHandler;
import gregtech.api.capability.impl.FluidTankList;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.LabelWidget;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.pattern.MultiblockShapeInfo;
import gregtech.api.pattern.PatternMatchContext;
import gregtech.api.util.GTUtility;
import gregtech.client.renderer.ICubeRenderer;
import supersymmetry.api.fluids.LargeCapacityTankWidget;
import supersymmetry.api.metatileentity.multiblock.PatternAxes;
import supersymmetry.client.renderer.textures.SusyTextures;
import supersymmetry.common.metatileentities.SuSyMetaTileEntities;

public class MetaTileEntitySuSyMultiblockTank extends MultiblockWithDisplayBase {

    private static final int UPDATE_TANK_FILL_STATE = 9999;
    private static final int MAX_VALVES = 4;
    private static final int MIN_SIZE = 3;
    private static final int MAX_SIZE = 16;

    public final SuSyTankType type;

    private int lDist = 1, rDist = 1, uDist = 1, dDist = 1;
    private int airDepth = 1;

    private FilteredFluidHandler fluidTank;
    private int lastFillState = -1;

    public MetaTileEntitySuSyMultiblockTank(ResourceLocation metaTileEntityId, SuSyTankType type) {
        super(metaTileEntityId);
        this.type = type;
        initializeInventory();
    }

    private MetaTileEntity getValveForType() {
        switch (this.type) {
            case WOOD:
                return SuSyMetaTileEntities.WOOD_TANK_VALVES;
            case STEEL:
                return SuSyMetaTileEntities.STEEL_TANK_VALVES;
            case MONEL:
                return SuSyMetaTileEntities.MONEL_TANK_VALVES;
            case STAINLESS_STEEL:
                return SuSyMetaTileEntities.STAINLESS_STEEL_TANK_VALVES;
            case TITANIUM:
                return SuSyMetaTileEntities.TITANIUM_TANK_VALVES;
            case TUNGSTEN_STEEL:
                return SuSyMetaTileEntities.TUNGSTEN_STEEL_TANK_VALVES;
            default:
                return null;
        }
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntitySuSyMultiblockTank(metaTileEntityId, type);
    }

    @Override
    protected void initializeInventory() {
        super.initializeInventory();
        if (this.type != null) {
            this.fluidTank = new FilteredFluidHandler(0).setFilter(type.createFluidFilter());
            this.importFluids = new FluidTankList(false, fluidTank);
            this.exportFluids = new FluidTankList(false, fluidTank);
            this.fluidInventory = new FluidTankList(false, fluidTank);
        }
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        if (dataId == UPDATE_TANK_FILL_STATE) {
            this.lastFillState = buf.readInt();
            if (getWorld() != null && getWorld().isRemote) {
                scheduleRenderUpdate();
                getWorld().markBlockRangeForRenderUpdate(getPos(), getPos());
            }
        } else if (dataId == UPDATE_STRUCTURE_SIZE) {
            this.lDist = buf.readInt();
            this.rDist = buf.readInt();
            this.uDist = buf.readInt();
            this.dDist = buf.readInt();
            this.airDepth = buf.readInt();
            reinitializeStructurePattern();
        } else {
            super.receiveCustomData(dataId, buf);
        }
    }

    @Override
    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeInt(getFillState());
        buf.writeInt(lDist);
        buf.writeInt(rDist);
        buf.writeInt(uDist);
        buf.writeInt(dDist);
        buf.writeInt(airDepth);
    }

    @Override
    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        this.lastFillState = buf.readInt();
        this.lDist = buf.readInt();
        this.rDist = buf.readInt();
        this.uDist = buf.readInt();
        this.dDist = buf.readInt();
        this.airDepth = buf.readInt();
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setInteger("lDist", lDist);
        data.setInteger("rDist", rDist);
        data.setInteger("uDist", uDist);
        data.setInteger("dDist", dDist);
        data.setInteger("airDepth", airDepth);
        data.setInteger("lastFillState", lastFillState);
        if (fluidTank != null) {
            data.setTag("FluidInventory", fluidTank.writeToNBT(new NBTTagCompound()));
        }
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.lDist = data.hasKey("lDist") ? data.getInteger("lDist") : this.lDist;
        this.rDist = data.hasKey("rDist") ? data.getInteger("rDist") : this.rDist;
        this.uDist = data.hasKey("uDist") ? data.getInteger("uDist") : this.uDist;
        this.dDist = data.hasKey("dDist") ? data.getInteger("dDist") : this.dDist;
        this.airDepth = data.hasKey("airDepth") ? data.getInteger("airDepth") : this.airDepth;
        this.lastFillState = data.hasKey("lastFillState") ? data.getInteger("lastFillState") : this.lastFillState;
        if (fluidTank != null && data.hasKey("FluidInventory")) {
            fluidTank.readFromNBT(data.getCompoundTag("FluidInventory"));
        }
        reinitializeStructurePattern();
    }

    // Building

    @Override
    public void checkStructurePattern() {
        if (!isStructureFormed()) {
            reinitializeStructurePattern();
        }
        super.checkStructurePattern();
    }

    @Override
    protected void updateFormedValid() {}

    // Both sides are scanned, so a flipped pattern would misplace the controller
    @Override
    public boolean allowsFlip() {
        return false;
    }

    private boolean isWall(World world, BlockPos pos) {
        return world.getBlockState(pos) == type.casingState ||
                GTUtility.getMetaTileEntity(world, pos) instanceof IMultiblockPart;
    }

    private boolean isAir(World world, BlockPos pos) {
        return world.isAirBlock(pos);
    }

    // Steps through air to the first wall; -1 if blocked or too far
    private int distanceToWall(World world, BlockPos start, EnumFacing direction) {
        for (int i = 1; i <= MAX_SIZE - 2; i++) {
            BlockPos pos = start.offset(direction, i);
            if (isWall(world, pos)) return i;
            if (!isAir(world, pos)) return -1;
        }
        return -1;
    }

    // Measures the tank along the pattern axes; the controller can be on any face, off the border
    protected boolean updateStructureDimensions() {
        World world = getWorld();
        if (world == null || world.isRemote) return false;

        EnumFacing inward = getFrontFacing().getOpposite();
        EnumFacing column = PatternAxes.column(getFrontFacing(), getUpwardsFacing());
        EnumFacing row = PatternAxes.row(getFrontFacing(), getUpwardsFacing());

        // Air behind the controller means it faces outward and is not on an edge
        BlockPos firstAir = getPos().offset(inward);
        if (!isAir(world, firstAir)) {
            return false;
        }

        int l = distanceToWall(world, firstAir, column.getOpposite());
        int r = distanceToWall(world, firstAir, column);
        int d = distanceToWall(world, firstAir, row.getOpposite());
        int u = distanceToWall(world, firstAir, row);
        int air = distanceToWall(world, firstAir, inward);

        if (l < 1 || r < 1 || d < 1 || u < 1 || air < 1) {
            return false;
        }

        int w = l + r + 1;
        int h = u + d + 1;
        int depth = air + 2;

        boolean valid = w >= MIN_SIZE && w <= MAX_SIZE && h >= MIN_SIZE && h <= MAX_SIZE && depth >= MIN_SIZE &&
                depth <= MAX_SIZE && (w - 2) * (h - 2) * (depth - 2) <= type.maxAirBlocks;

        if (!valid) {
            return false;
        }

        this.lDist = l;
        this.rDist = r;
        this.uDist = u;
        this.dDist = d;
        this.airDepth = air;

        writeCustomData(UPDATE_STRUCTURE_SIZE, buf -> {
            buf.writeInt(lDist);
            buf.writeInt(rDist);
            buf.writeInt(uDist);
            buf.writeInt(dDist);
            buf.writeInt(airDepth);
        });
        return true;
    }

    private static String row(char edge, char mid, int width) {
        StringBuilder sb = new StringBuilder(width);
        for (int i = 0; i < width; i++) {
            sb.append(i == 0 || i == width - 1 ? edge : mid);
        }
        return sb.toString();
    }

    @Override
    protected BlockPattern createStructurePattern() {
        if (getWorld() != null) {
            updateStructureDimensions();
        }

        lDist = Math.max(lDist, 1);
        rDist = Math.max(rDist, 1);
        uDist = Math.max(uDist, 1);
        dDist = Math.max(dDist, 1);
        airDepth = Math.max(airDepth, 1);

        int w = Math.max(lDist + rDist + 1, MIN_SIZE);
        int h = Math.max(uDist + dDist + 1, MIN_SIZE);
        int depth = Math.max(airDepth + 2, MIN_SIZE);
        int repeat = depth - 2;

        String full = row('X', 'X', w);
        String side = row('X', ' ', w);

        String[] backWall = new String[h];
        String[] slice = new String[h];
        String[] frontWall = new String[h];

        for (int r = 0; r < h; r++) {
            boolean floorOrRoof = (r == 0 || r == h - 1);
            backWall[r] = full;
            slice[r] = floorOrRoof ? full : side;
            // Controller is lDist columns and dDist rows from the pattern origin
            if (r == dDist) {
                StringBuilder sb = new StringBuilder(full);
                sb.setCharAt(lDist, 'S');
                frontWall[r] = sb.toString();
            } else {
                frontWall[r] = full;
            }
        }

        int interiorCells = (w - 2) * (h - 2) * (depth - 2);
        int skinCells = w * h * depth - interiorCells;

        return FactoryBlockPattern.start()
                .aisle(backWall)
                .aisle(slice).setRepeatable(repeat)
                .aisle(frontWall)
                .where('S', selfPredicate())
                .where('X', states(type.casingState)
                        .setMinGlobalLimited(skinCells - 1 - MAX_VALVES)
                        .or(metaTileEntities(getValveForType())
                                .setMaxGlobalLimited(MAX_VALVES)
                                .setMinGlobalLimited(1)))
                .where(' ', air())
                .build();
    }

    private int interiorVolume() {
        int w = lDist + rDist + 1;
        int h = uDist + dDist + 1;
        int depth = airDepth + 2;
        return Math.max(w - 2, 1) * Math.max(h - 2, 1) * Math.max(depth - 2, 1);
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        int volume = interiorVolume();
        if (volume < 1 || volume > type.maxAirBlocks) {
            invalidateStructure();
            return;
        }

        long calculatedCapacity = volume * (long) type.kLPerBlock * 1000L;
        int clampedCapacity = (int) Math.min(calculatedCapacity, Integer.MAX_VALUE);
        fluidTank.setCapacity(clampedCapacity);

        if (!getWorld().isRemote) {
            writeCustomData(UPDATE_TANK_FILL_STATE, buf -> buf.writeInt(getFillState()));
        }
    }

    @Override
    public void invalidateStructure() {
        super.invalidateStructure();
        fluidTank.setCapacity(0);
        if (!getWorld().isRemote) {
            writeCustomData(UPDATE_TANK_FILL_STATE, buf -> buf.writeInt(0));
        }
    }

    @Override
    public void update() {
        super.update();
        if (!getWorld().isRemote && isStructureFormed()) {
            int currentState = getFillState();
            if (currentState != lastFillState) {
                this.lastFillState = currentState;
                writeCustomData(UPDATE_TANK_FILL_STATE, buf -> buf.writeInt(currentState));
                markDirty();
            }
        }
    }

    // Rendering

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        return type != null && type.baseTexture != null ? type.baseTexture : SusyTextures.MONEL_400_CASING;
    }

    private int getFillState() {
        if (!isStructureFormed() || fluidTank == null || fluidTank.getCapacity() <= 0) {
            return 0;
        }

        long stored = fluidTank.getFluidAmount();
        long capacity = fluidTank.getCapacity();

        if (stored <= 0) return 0;
        if (stored >= capacity) return 8;

        double fillRatio = (double) stored / capacity;
        int state = (int) Math.ceil(fillRatio * 8.0);

        return Math.min(Math.max(state, 1), 8);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ICubeRenderer getFrontOverlay() {
        if (!isStructureFormed()) {
            return SusyTextures.TANK_OVERLAYS[0];
        }

        int state = (lastFillState >= 0) ? lastFillState : getFillState();

        if (SusyTextures.TANK_OVERLAYS != null && SusyTextures.TANK_OVERLAYS.length > 0) {
            int index = Math.min(Math.max(state, 0), SusyTextures.TANK_OVERLAYS.length - 1);
            if (SusyTextures.TANK_OVERLAYS[index] != null) {
                return SusyTextures.TANK_OVERLAYS[index];
            }
        }

        return SusyTextures.TANK_OVERLAYS[0];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);

        if (getFrontFacing() != null) {
            ICubeRenderer overlay = getFrontOverlay();
            if (overlay != null) {
                overlay.renderSided(getFrontFacing(), renderState, translation, pipeline);
            }
        }
    }

    // GUI

    @Override
    protected boolean openGUIOnRightClick() {
        return isStructureFormed();
    }

    @Override
    public boolean onRightClick(EntityPlayer playerIn, EnumHand hand, EnumFacing facing,
                                CuboidRayTraceResult hitResult) {
        if (!isStructureFormed()) return false;
        return super.onRightClick(playerIn, hand, facing, hitResult);
    }

    @Override
    protected ModularUI.Builder createUITemplate(EntityPlayer player) {
        return ModularUI.builder(GuiTextures.BACKGROUND, 176, 166)
                .widget(new LabelWidget(6, 6, getMetaFullName()))
                .widget(new LargeCapacityTankWidget(importFluids.getTankAt(0), 52, 18, 72, 61)
                        .setBackgroundTexture(GuiTextures.SLOT)
                        .setContainerClicking(true, true))
                .bindPlayerInventory(player.inventory, GuiTextures.SLOT, 0);
    }

    @Override
    protected void addDisplayText(List<ITextComponent> textList) {
        super.addDisplayText(textList);
        if (isStructureFormed()) {
            int volume = interiorVolume();
            long volumeInLiters = volume * (long) type.kLPerBlock * 1000L;
            textList.add(new TextComponentTranslation("susy.multiblock.tank.hud",
                    lDist + rDist + 1, uDist + dDist + 1, airDepth + 2, volumeInLiters));
        }
    }

    @Override
    public void addInformation(ItemStack stack, World world, List tooltip, boolean advanced) {
        super.addInformation(stack, world, tooltip, advanced);

        tooltip.add(I18n.format("gregtech.multiblock.tank.tooltip"));
        tooltip.add(I18n.format("susy.multiblock.tank.info", type.kLPerBlock, type.maxAirBlocks, MIN_SIZE, MAX_SIZE));

        tooltip.add(I18n.format("gregtech.fluid_pipe.max_temperature", type.getMaxTemperature()));
        if (type.isGasProof()) tooltip.add(I18n.format("gregtech.fluid_pipe.gas_proof"));
        if (type.isCryoProof()) tooltip.add(I18n.format("gregtech.fluid_pipe.cryo_proof"));
        if (type.baseProof) tooltip.add(I18n.format("susy.fluid_pipe.base_proof"));
        if (type.isAcidProof()) tooltip.add(I18n.format("gregtech.fluid_pipe.acid_proof"));
        if (type.isPlasmaProof()) tooltip.add(I18n.format("gregtech.fluid_pipe.plasma_proof"));
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
            if (isStructureFormed()) {
                return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(fluidInventory);
            }
            return null;
        }
        return super.getCapability(capability, side);
    }

    @Override
    public boolean hasMaintenanceMechanics() {
        return false;
    }

    @Override
    public List<MultiblockShapeInfo> getMatchingShapes() {
        MultiblockShapeInfo.Builder size3 = MultiblockShapeInfo.builder()
                .aisle("XXX", "XXX", "XXX")
                .aisle("XXX", "X X", "XXX")
                .aisle("XvX", "XSX", "XXX")
                .where('S', this, EnumFacing.SOUTH)
                .where('v', getValveForType(), EnumFacing.SOUTH)
                .where('X', type.casingState)
                .where(' ', Blocks.AIR.getDefaultState());
        // Off-centre controller
        MultiblockShapeInfo.Builder offCentre = MultiblockShapeInfo.builder()
                .aisle("XXXX", "XXXX", "XXXX", "XXXX")
                .aisle("XXXX", "X  X", "X  X", "XXXX")
                .aisle("XXXX", "XvXX", "XXSX", "XXXX")
                .where('S', this, EnumFacing.SOUTH)
                .where('v', getValveForType(), EnumFacing.SOUTH)
                .where('X', type.casingState)
                .where(' ', Blocks.AIR.getDefaultState());
        return Arrays.asList(size3.build(), offCentre.build());
    }
}
