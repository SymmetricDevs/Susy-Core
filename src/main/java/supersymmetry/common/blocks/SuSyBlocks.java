package supersymmetry.common.blocks;

import static gregtech.common.blocks.MetaBlocks.ASPHALT;

import java.lang.reflect.Field;
import java.util.*;
import java.util.stream.Collectors;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.NotNull;

import gregtech.api.GTValues;
import gregtech.api.block.VariantActiveBlock;
import gregtech.api.block.VariantBlock;
import gregtech.api.fluids.GTFluidRegistration;
import gregtech.api.util.BlockUtility;
import supersymmetry.common.blocks.active.BlockActiveAssemblyLine;
import supersymmetry.common.blocks.active.BlockActiveBasicIntakeCasing;
import supersymmetry.common.blocks.active.BlockActiveCoolingCoil;
import supersymmetry.common.blocks.active.BlockActiveEccentricRoll;
import supersymmetry.common.blocks.active.BlockActiveElectrodeAssembly;
import supersymmetry.common.blocks.active.BlockActiveEngineIntake;
import supersymmetry.common.blocks.active.BlockActiveEvaporationBed;
import supersymmetry.common.blocks.active.BlockActiveFirebox;
import supersymmetry.common.blocks.active.BlockActiveFusionCasing;
import supersymmetry.common.blocks.active.BlockActiveHeatVent;
import supersymmetry.common.blocks.active.BlockActiveHeatingCoil;
import supersymmetry.common.blocks.active.BlockActiveSerpentine;
import supersymmetry.common.blocks.active.BlockActiveSinteringBrick;
import supersymmetry.common.blocks.active.BlockActiveWireCoil;
import supersymmetry.common.blocks.active.BlockInvertedActiveAssemblyLine;
import supersymmetry.common.blocks.active.BlockInvertedActiveBasicIntakeCasing;
import supersymmetry.common.blocks.active.BlockInvertedActiveCoolingCoil;
import supersymmetry.common.blocks.active.BlockInvertedActiveEccentricRoll;
import supersymmetry.common.blocks.active.BlockInvertedActiveElectrodeAssembly;
import supersymmetry.common.blocks.active.BlockInvertedActiveEngineIntake;
import supersymmetry.common.blocks.active.BlockInvertedActiveEvaporationBed;
import supersymmetry.common.blocks.active.BlockInvertedActiveFirebox;
import supersymmetry.common.blocks.active.BlockInvertedActiveFusionCasing;
import supersymmetry.common.blocks.active.BlockInvertedActiveHeatVent;
import supersymmetry.common.blocks.active.BlockInvertedActiveHeatingCoil;
import supersymmetry.common.blocks.active.BlockInvertedActiveSerpentine;
import supersymmetry.common.blocks.active.BlockInvertedActiveSinteringBrick;
import supersymmetry.common.blocks.active.BlockInvertedActiveWireCoil;
import supersymmetry.common.blocks.bmrf.*;
import supersymmetry.common.blocks.rocketry.*;
import supersymmetry.common.blocks.vehicles.BlockKirovInterior;
import supersymmetry.common.blocks.warfare.BlockIronCurtainCasing;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.tileentities.SuSyTileEntities;

public class SuSyBlocks {

    public static BlockSpacecraftInstrument SPACE_INSTRUMENT;
    public static BlockCoolingCoil COOLING_COIL;
    public static BlockActiveCoolingCoil ACTIVE_COOLING_COIL;
    public static BlockInvertedActiveCoolingCoil INVERTED_ACTIVE_COOLING_COIL;
    public static BlockHeatingCoil HEATING_COIL;
    public static BlockActiveHeatingCoil ACTIVE_HEATING_COIL;
    public static BlockInvertedActiveHeatingCoil INVERTED_ACTIVE_HEATING_COIL;
    public static BlockActiveWireCoil ACTIVE_WIRE_COIL;
    public static BlockInvertedActiveWireCoil INVERTED_ACTIVE_WIRE_COIL;
    public static BlockActiveFirebox ACTIVE_FIREBOX;
    public static BlockInvertedActiveFirebox INVERTED_ACTIVE_FIREBOX;
    public static BlockActiveEngineIntake ACTIVE_ENGINE_INTAKE;
    public static BlockInvertedActiveEngineIntake INVERTED_ACTIVE_ENGINE_INTAKE;
    public static BlockActiveAssemblyLine ACTIVE_ASSEMBLY_LINE;
    public static BlockInvertedActiveAssemblyLine INVERTED_ACTIVE_ASSEMBLY_LINE;
    public static BlockActiveFusionCasing ACTIVE_FUSION_CASING;
    public static BlockInvertedActiveFusionCasing INVERTED_ACTIVE_FUSION_CASING;
    public static BlockActiveHeatVent ACTIVE_HEAT_VENT;
    public static BlockInvertedActiveHeatVent INVERTED_ACTIVE_HEAT_VENT;
    public static BlockSinteringBrick SINTERING_BRICK;
    public static BlockActiveSinteringBrick ACTIVE_SINTERING_BRICK;
    public static BlockInvertedActiveSinteringBrick INVERTED_ACTIVE_SINTERING_BRICK;
    public static BlockCoagulationTankWall COAGULATION_TANK_WALL;
    public static final EnumMap<SusyStoneVariantBlock.StoneVariant, SusyStoneVariantBlock> SUSY_STONE_BLOCKS = new EnumMap<>(
            SusyStoneVariantBlock.StoneVariant.class);
    public static BlockAlternatorCoil ALTERNATOR_COIL;
    public static BlockTurbineRotor TURBINE_ROTOR;
    public static BlockSeparatorRotor SEPARATOR_ROTOR;
    public static BlockDrillHead DRILL_HEAD;
    public static BlockDrillBit DRILL_BIT;
    public static BlockStructural STRUCTURAL_BLOCK;
    public static BlockStructural1 STRUCTURAL_BLOCK_1;
    public static BlockDeposit DEPOSIT_BLOCK;
    public static BlockResource RESOURCE_BLOCK;
    public static BlockResource1 RESOURCE_BLOCK_1;
    public static BlockHome HOME;
    public static BlockMultiblockTank MULTIBLOCK_TANK;
    public static BlockEvaporationBed EVAPORATION_BED;
    public static BlockActiveEvaporationBed ACTIVE_EVAPORATION_BED;
    public static BlockInvertedActiveEvaporationBed INVERTED_ACTIVE_EVAPORATION_BED;
    public static BlockElectrodeAssembly ELECTRODE_ASSEMBLY;
    public static BlockActiveElectrodeAssembly ACTIVE_ELECTRODE_ASSEMBLY;
    public static BlockInvertedActiveElectrodeAssembly INVERTED_ACTIVE_ELECTRODE_ASSEMBLY;
    public static BlockSuSyMultiblockCasing MULTIBLOCK_CASING;
    public static BlockSerpentine SERPENTINE;
    public static BlockActiveSerpentine ACTIVE_SERPENTINE;
    public static BlockInvertedActiveSerpentine INVERTED_ACTIVE_SERPENTINE;
    public static BlocksHardened HARDBLOCKS;
    public static BlocksHardened1 HARDBLOCKS1;
    public static BlocksCustomSheets CUSTOMSHEETS;
    public static BlockMetallurgy METALLURGY;
    public static BlockMetallurgy2 METALLURGY_2;
    public static BlockMetallurgyRoll METALLURGY_ROLL;
    public static BlockConveyor CONVEYOR_BELT;
    public static BlockRocketAssemblerCasing ROCKET_ASSEMBLER_CASING;
    public static BlockRegolith REGOLITH;
    public static BlocksFakeWool FAKEWOOL;
    public static BlockRandomConcrete RANDOM_CONCRETE;
    public static BlockRandomConcrete1 RANDOM_CONCRETE1;
    public static BlockInductionCoilAssembly INDUCTION_COIL_ASSEMBLY;
    public static BlockEngineCasing ENGINE_CASING;
    public static BlockEngineCasing2 ENGINE_CASING_2;
    public static BlocksActiveCasing ACTIVE_CASING;
    public static BlockActiveBasicIntakeCasing ACTIVE_BASIC_INTAKE_CASING;
    public static BlockInvertedActiveBasicIntakeCasing INVERTED_ACTIVE_BASIC_INTAKE_CASING;
    public static BlockSupport SUPPORT;
    public static BlocksBMRF BMRF;
    public static BlocksS2BMRF S2BMRF;
    public static BlocksS3BMRF S3BMRF;
    public static BlocksS4BMRF S4BMRF;
    public static BlocksS5BMRF S5BMRF;
    public static BlocksS6BMRF S6BMRF;
    public static BlocksS7BMRF S7BMRF;
    public static BlocksS8BMRF S8BMRF;
    public static BlocksS9BMRF S9BMRF;
    public static BlocksS10BMRF S10BMRF;
    public static BlocksS11BMRF S11BMRF;
    public static BlocksS12BMRF S12BMRF;
    public static BlocksS13BMRF S13BMRF;
    public static BlocksS14BMRF S14BMRF;
    public static BlocksS15BMRF S15BMRF;
    public static BlocksS16BMRF S16BMRF;
    public static BlocksS17BMRF S17BMRF;
    public static BlocksS18BMRF S18BMRF;
    public static BlocksS19BMRF S19BMRF;
    public static BlocksS20BMRF S20BMRF;
    public static BlocksS21BMRF S21BMRF;
    public static BlocksS22BMRF S22BMRF;
    public static BlocksS23BMRF S23BMRF;
    public static BlocksS24BMRF S24BMRF;
    public static BlocksS25BMRF S25BMRF;
    public static BlocksS26BMRF S26BMRF;
    public static BlocksS27BMRF S27BMRF;
    public static BlocksRaidFlare BLOCKBANDITFLARE;
    public static BlockGoog GOOG;
    public static BlockFlammableAir BLOCKRADICALAIR;
    public static BlockDeadWater DEADWATER;
    public static BlockFluidPlacer BLOCKFLUIDPLACER;
    public static BlockSpeaker SPEAKER;
    public static BlockInductionCrucible INDUCTION_CRUCIBLE;

    public static BlockRocketMultiblockCasing ROCKET_MULTIBLOCK_CASING;
    public static BlockProcessorCluster PROCESSOR_CLUSTER;

    public static BlockOuterHatch OUTER_HATCH;
    public static BlockInterStage INTERSTAGE;
    public static BlockFairingHull FAIRING_HULL;
    public static BlockRocketControl ROCKET_CONTROL;
    public static BlockTankShell TANK_SHELL;
    public static BlockGuidanceSystem GUIDANCE_SYSTEM;
    public static BlockTankShell1 TANK_SHELL1;
    public static BlockTurboPump TURBOPUMP;
    public static BlockRocketNozzle ROCKET_NOZZLE;
    public static BlockCombustionChamber COMBUSTION_CHAMBER;
    public static BlockLifeSupport LIFE_SUPPORT;
    public static BlockRoomPadding ROOM_PADDING;
    public static BlockFairingConnector FAIRING_CONNECTOR;
    public static BlockSpacecraftHull SPACECRAFT_HULL;
    public static BlockRocketEngineGasGenerator ROCKET_ENGINE_GAS_GENERATOR;
    public static BlockIgniter BLOCK_IGNITER;

    public static BlockEccentricRoll ECCENTRIC_ROLL;
    public static BlockActiveEccentricRoll ACTIVE_ECCENTRIC_ROLL;
    public static BlockInvertedActiveEccentricRoll INVERTED_ACTIVE_ECCENTRIC_ROLL;
    public static BlockGrinderCasing GRINDER_CASING;
    public static BlockGirthGearTooth GIRTH_GEAR_TOOTH;
    public static BlockMercuryFluid MERCURY_FLUID;
    public static BlockEDMElectrode EDM_ELECTRODE;
    public static BlockRobotArm ROBOT_ARM;
    public static BlockRobotArmLayup ROBOT_ARM_LAYUP;
    public static BlockVehicleTrack VEHICLE_TRACK;
    public static BlockBWEConveyorBelt BWE_CONVEYOR_BELT;
    public static BlockSolarPanel SOLAR_PANEL;
    public static BlockPaddleShaft PADDLE_SHAFT;
    public static BlockEpoxySolarFurnaceMirror EPOXY_SOLAR_FURNACE_MIRROR;
    public static BlockSteelSolarFurnaceMirror STEEL_SOLAR_FURNACE_MIRROR;
    public static BlockHeliostat HELIOSTAT;
    public static BlockSolarFurnaceRedirectingMirror SOLAR_FURNACE_REDIRECTING_MIRROR;
    public static BlockSolarFurnaceCrucible SOLAR_FURNACE_CRUCIBLE;
    public static BlockLunarConcrete LUNAR_CONCRETE;
    public static BlockSuSyMultiblockCasing2 MULTIBLOCK_CASING_2;
    public static BlockAirlockDoor AIRLOCK_DOOR;

    public static BlockKirovInterior KIROV_INTERIOR;

    public static ArrayList<VariantBlock<?>> susyBlocks;
    public static BlockIronCurtainCasing IRON_CURTAIN_CASING;

    public static void init() {
        for (SusyStoneVariantBlock.StoneVariant shape : SusyStoneVariantBlock.StoneVariant.values()) {
            SUSY_STONE_BLOCKS.put(shape, new SusyStoneVariantBlock(shape));
        }
        susyBlocks = new ArrayList<>();

        AIRLOCK_DOOR = new BlockAirlockDoor(() -> SuSyMetaItems.AIRLOCK.getStackForm());
        AIRLOCK_DOOR.setRegistryName("airlock_door");

        // Test all fields
        for (Field field : SuSyBlocks.class.getDeclaredFields()) {
            if (VariantBlock.class.isAssignableFrom(field.getType())) {
                // Try block is necessary in case getDeclaredConstructor does not exist (though
                // it should)
                try {
                    if (field.get(null) != null) {
                        continue;
                    }
                    VariantBlock<?> newBlock = (VariantBlock<?>) field.getType().getDeclaredConstructor().newInstance();
                    // the 5 is used because getTranslationKey leaves ".file" at the start
                    newBlock.setRegistryName(newBlock.getTranslationKey().substring(5));
                    field.set(null, newBlock);
                    susyBlocks.add(newBlock);
                } catch (Exception e) {
                    System.out.println("Field " + field.getName() + " of type " + field.getType() +
                            " is a variant block in SuSyBlocks and yet is not valid");
                    e.printStackTrace();
                    throw new RuntimeException(e);
                }
            }
        }

        GOOG = new BlockGoog();
        GOOG.setRegistryName("goog");

        REGOLITH = new BlockRegolith();
        REGOLITH.setRegistryName("regolith");
        registerWalkingSpeedBonus();

        MERCURY_FLUID = new BlockMercuryFluid();
        MERCURY_FLUID.setRegistryName(GTValues.MODID, "fluid.mercury");
        GTFluidRegistration.INSTANCE.registerFluidBlock(MERCURY_FLUID);

        SuSyTileEntities.register();
    }

    @SideOnly(Side.CLIENT)
    public static void registerItemModels() {
        COOLING_COIL.onModelRegister();
        SINTERING_BRICK.onModelRegister();
        registerItemModel(COAGULATION_TANK_WALL);
        for (SusyStoneVariantBlock block : SUSY_STONE_BLOCKS.values())
            registerItemModel(block);
        susyBlocks.forEach(b -> {
            if (b instanceof VariantActiveBlock)
                ((VariantActiveBlock<?>) b).onModelRegister();
            else
                registerItemModel(b);
        });
        registerItemModel(REGOLITH);
        registerItemModel(GOOG);
    }

    @SideOnly(Side.CLIENT)
    private static void registerItemModel(@NotNull Block block) {
        for (IBlockState state : block.getBlockState().getValidStates()) {
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), block.getMetaFromState(state),
                    new ModelResourceLocation(block.getRegistryName(), statePropertiesToString(state.getProperties())));
        }
    }

    public static @NotNull String statePropertiesToString(@NotNull Map<IProperty<?>, Comparable<?>> properties) {
        StringBuilder stringbuilder = new StringBuilder();

        List<Map.Entry<IProperty<?>, Comparable<?>>> entries = properties.entrySet().stream()
                .sorted(Comparator.comparing(c -> c.getKey().getName())).collect(Collectors.toList());

        for (Map.Entry<IProperty<?>, Comparable<?>> entry : entries) {
            if (stringbuilder.length() != 0) {
                stringbuilder.append(",");
            }

            IProperty<?> property = entry.getKey();
            stringbuilder.append(property.getName());
            stringbuilder.append("=");
            stringbuilder.append(getPropertyName(property, entry.getValue()));
        }

        if (stringbuilder.length() == 0) {
            stringbuilder.append("normal");
        }

        return stringbuilder.toString();
    }

    public static void registerWalkingSpeedBonus() {
        for (SusyStoneVariantBlock block : SUSY_STONE_BLOCKS.values()) {
            if (block.getWalkingSpeed() == 0)
                continue;
            for (IBlockState state : block.getBlockState().getValidStates())
                BlockUtility.setWalkingSpeedBonus(state, block.getWalkingSpeed());
        }

        for (IBlockState state : ASPHALT.getBlockState().getValidStates()) {
            BlockUtility.setWalkingSpeedBonus(state, 1); // Buff from 0.6F
        }
        for (IBlockState state : LUNAR_CONCRETE.getBlockState().getValidStates()) {
            BlockUtility.setWalkingSpeedBonus(state, BlockUtility.ASPHALT_WALKING_SPEED_BONUS);
        }
        for (SusyStoneVariantBlock block : SUSY_STONE_BLOCKS.values()) {
            IBlockState state = block.getState(SusyStoneVariantBlock.StoneType.INDUSTRIAL_CONCRETE);
            BlockUtility.setWalkingSpeedBonus(state, BlockUtility.ASPHALT_WALKING_SPEED_BONUS);
        }
        for (IBlockState state : RANDOM_CONCRETE.getBlockState().getValidStates()) {
            if (isDottedPanel(state)) {
                continue;
            }
            BlockUtility.setWalkingSpeedBonus(state, BlockUtility.ASPHALT_WALKING_SPEED_BONUS);
        }
        for (IBlockState state : RANDOM_CONCRETE1.getBlockState().getValidStates()) {
            BlockUtility.setWalkingSpeedBonus(state, BlockUtility.ASPHALT_WALKING_SPEED_BONUS);
        }
    }

    private static boolean isDottedPanel(IBlockState state) {
        BlockRandomConcrete.BlockRandomConcreteType type = RANDOM_CONCRETE.getState(state);
        return type == BlockRandomConcrete.BlockRandomConcreteType.DOTTED_PANEL ||
                type == BlockRandomConcrete.BlockRandomConcreteType.DOTTED_PANEL_BORDER ||
                type == BlockRandomConcrete.BlockRandomConcreteType.DOTTED_PANEL_COMB ||
                type == BlockRandomConcrete.BlockRandomConcreteType.DOTTED_PANEL_GRID;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> @NotNull String getPropertyName(@NotNull IProperty<T> property,
                                                                             Comparable<?> value) {
        return property.getName((T) value);
    }
}
