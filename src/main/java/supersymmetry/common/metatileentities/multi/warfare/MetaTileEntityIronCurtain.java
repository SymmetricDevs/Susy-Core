package supersymmetry.common.metatileentities.multi.warfare;

import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import supersymmetry.common.blocks.SuSyBlocks;
import supersymmetry.common.blocks.warfare.BlockIronCurtainCasing;

import static gregtech.api.util.RelativeDirection.*;

public class MetaTileEntityIronCurtain extends MultiblockWithDisplayBase {

    public MetaTileEntityIronCurtain(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    protected void updateFormedValid() {

    }

    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start(RIGHT, FRONT, UP)
                .aisle("  CCCCC  ", " CCCCCCC ", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", " CCCCCCC ", "  CCCCC  ")
                .aisle("  CCSCC  ", " CCCCCCC ", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", " CCCCCCC ", "  CCCCC  ")
                .aisle("  CCCCC  ", " CCCCCCC ", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", "CCCCCCCCC", " CCCCCCC ", "  CCCCC  ")
                .aisle("         ", "         ", "   BBB   ", "  BB#BB  ", "  B###B  ", "  BB#BB  ", "   BBB   ", "         ", "         ").setRepeatable(5, 200)
                .aisle("         ", "         ", "         ", "   TTT   ", "   TTT   ", "   TTT   ", "         ", "         ", "         ")
                .aisle("         ", "         ", "   TTT   ", "  THHHT  ", "  THHHT  ", "  THHHT  ", "   TTT   ", "         ", "         ")
                .aisle("         ", "   TTT   ", "  THHHT  ", " THHHHHT ", " THHHHHT ", " THHHHHT ", "  THHHT  ", "   TTT   ", "         ")
                .aisle("   TTT   ", "  THHHT  ", " THHHHHT ", "THHHHHHHT", "THHHHHHHT", "THHHHHHHT", " THHHHHT ", "  THHHT  ", "   TTT   ")
                .aisle("   TTT   ", "  THHHT  ", " THHHHHT ", "THHHHHHHT", "THHHHHHHT", "THHHHHHHT", " THHHHHT ", "  THHHT  ", "   TTT   ")
                .aisle("   TTT   ", "  THHHT  ", " THHHHHT ", "THHHHHHHT", "THHHHHHHT", "THHHHHHHT", " THHHHHT ", "  THHHT  ", "   TTT   ")
                .aisle("         ", "   TTT   ", "  THHHT  ", " THHHHHT ", " THHHHHT ", " THHHHHT ", "  THHHT  ", "   TTT   ", "         ")
                .aisle("         ", "         ", "   TTT   ", "  THHHT  ", "  THHHT  ", "  THHHT  ", "   TTT   ", "         ", "         ")
                .aisle("         ", "         ", "         ", "   TTT   ", "   TTT   ", "   TTT   ", "         ", "         ", "         ")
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
}
