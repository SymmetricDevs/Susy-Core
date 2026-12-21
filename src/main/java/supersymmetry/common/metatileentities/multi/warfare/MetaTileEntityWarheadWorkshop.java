package supersymmetry.common.metatileentities.multi.warfare;

import gregtech.api.gui.ModularUI;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.terminal.gui.widgets.SelectorWidget;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.MetaBlocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadEnvelopeRegistry;
import supersymmetry.api.warfare.payload.PayloadEnvelopeType;
import supersymmetry.common.warfare.payload.SuSyPayloads;

import static supersymmetry.common.warfare.payload.SuSyPayloads.ARTILLERY_SHELL_50MM;

public class MetaTileEntityWarheadWorkshop extends MultiblockWithDisplayBase {

    private PayloadEnvelopeType selectedEnvelopeType;
    private PayloadEnvelope selectedEnvelope;

    public MetaTileEntityWarheadWorkshop(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
        this.selectedEnvelopeType = PayloadEnvelopeRegistry.getType(SuSyPayloads.ARTILLERY_SHELL_TYPE);
        this.selectedEnvelope = PayloadEnvelopeRegistry.get(ARTILLERY_SHELL_50MM);
    }

    @Override
    protected void updateFormedValid() {

    }

    //TODO: Proper structure
    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("CCC", "CCC", "CCC")
                .aisle("CCC", "CCC", "CCC")
                .aisle("CSC", "CCC", "CCC")
                .where('C', states(getCasingState()))
                .where('S', selfPredicate())
                .build();
    }

    private static IBlockState getCasingState() {
        return MetaBlocks.METAL_CASING.getState(BlockMetalCasing.MetalCasingType.STEEL_SOLID);
    }

    @Override
    protected ModularUI.Builder createUITemplate(EntityPlayer entityPlayer) {
        return super.createUITemplate(entityPlayer)
                // Selector Widget for envelope type
                .widget(new SelectorWidget(
                        10, 20, 100, 20,
                        PayloadEnvelopeRegistry.getEnvelopeTypeNames(),
                        0x555555,
                        () -> this.selectedEnvelopeType.getName(),
                        true
                ).setOnChanged((v)-> {
                            this.selectedEnvelopeType = PayloadEnvelopeRegistry.getEnvelopeTypeByName(v);
                        })
                )
                // Selector Widget for the caliber
                .widget(new SelectorWidget(
                        120, 20, 60, 20,
                        PayloadEnvelopeRegistry.getEnvelopeNames(selectedEnvelopeType),
                        0x555555,
                        () -> this.selectedEnvelope.getName(),
                       true
                ).setOnChanged((v)-> {
                    this.selectedEnvelope = PayloadEnvelopeRegistry.getEnvelopeByName(selectedEnvelopeType, v);
                }));
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return Textures.SOLID_STEEL_CASING;
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityWarheadWorkshop(metaTileEntityId);
    }

    @Override
    public boolean hasMaintenanceMechanics() {
        return false;
    }
}
