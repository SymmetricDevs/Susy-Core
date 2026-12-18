package supersymmetry.common.blocks.warfare;

import gregtech.api.block.IStateHarvestLevel;
import gregtech.api.block.VariantBlock;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public class BlockIronCurtainCasing extends VariantBlock<BlockIronCurtainCasing.IronCurtainCasingType> {

    public BlockIronCurtainCasing() {
        super(Material.IRON);
        setTranslationKey("iron_curtain");
        setHardness(5.0f);
        setResistance(10.0f);
        setSoundType(SoundType.METAL);
        setHarvestLevel("wrench", 2);
        setDefaultState(getState(IronCurtainCasingType.CASING));
    }

    @Override
    public boolean canCreatureSpawn(@NotNull IBlockState state, @NotNull IBlockAccess world, @NotNull BlockPos pos,
                                    @NotNull EntityLiving.SpawnPlacementType type) {
        return false;
    }

    public enum IronCurtainCasingType implements IStringSerializable, IStateHarvestLevel {

        CASING("casing", 2),
        COIL("coil", 2),
        TOP("top", 2),
        COMPONENTS("components", 2);

        private final String name;
        private final int harvestLevel;

        IronCurtainCasingType(String name, int harvestLevel) {
            this.name = name;
            this.harvestLevel = harvestLevel;
        }

        @NonNull
        public String getName() {
            return this.name;
        }

        public int getHarvestLevel(IBlockState state) {
            return this.harvestLevel;
        }

        public String getHarvestTool(IBlockState state) {
            return "wrench";
        }
    }
}
