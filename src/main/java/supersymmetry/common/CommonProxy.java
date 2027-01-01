package supersymmetry.common;

import static net.minecraftforge.common.BiomeDictionary.*;
import static supersymmetry.common.blocks.SuSyBlocks.GOOG;
import static supersymmetry.common.blocks.SuSyBlocks.REGOLITH;
import static supersymmetry.common.blocks.SuSyBlocks.susyBlocks;
import static supersymmetry.common.blocks.SuSyMetaBlocks.TANKLESS_FLUID_PIPES;

import java.io.File;
import java.util.Objects;
import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.potion.Potion;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.registries.IForgeRegistry;

import org.jetbrains.annotations.NotNull;

import gregtech.api.GregTechAPI;
import gregtech.api.block.IHeatingCoilBlockStats;
import gregtech.api.block.VariantItemBlock;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.modules.ModuleContainerRegistryEvent;
import gregtech.api.unification.material.Materials;
import gregtech.api.unification.material.event.MaterialEvent;
import gregtech.api.unification.material.event.PostMaterialEvent;
import gregtech.client.utils.TooltipHelper;
import gregtech.common.blocks.BlockWireCoil;
import gregtech.common.items.MetaItems;
import gregtech.modules.ModuleManager;
import lombok.val;
import software.bernie.geckolib3.GeckoLib;
import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;
import supersymmetry.api.blocks.VariantItemBlockFalling;
import supersymmetry.api.event.MobHordeEvent;
import supersymmetry.api.fluids.SusyGeneratedFluidHandler;
import supersymmetry.api.particle.Particles;
import supersymmetry.api.space.CelestialObjects;
import supersymmetry.api.unification.material.properties.SuSyPropertyKey;
import supersymmetry.api.unification.ore.SusyOrePrefix;
import supersymmetry.api.unification.ore.SusyStoneTypes;
import supersymmetry.common.blocks.SheetedFrameItemBlock;
import supersymmetry.common.blocks.SuSyBlocks;
import supersymmetry.common.blocks.SuSyMetaBlocks;
import supersymmetry.common.blocks.SusyStoneVariantBlock;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.item.behavior.HyperDefoliantBehavior;
import supersymmetry.common.materials.SusyMaterials;
import supersymmetry.common.pipelike.tanklessfluid.ItemBlockTanklessFluidPipe;
import supersymmetry.common.potion.PotionDropPodSickness;
import supersymmetry.common.world.SuSyBiomes;
import supersymmetry.common.world.SuSyDimensions;
import supersymmetry.common.world.biome.BiomeLunarHighlands;
import supersymmetry.common.world.biome.BiomeLunarKreepTerrane;
import supersymmetry.common.world.biome.BiomeLunarMaria;
import supersymmetry.loaders.SuSyWorldLoader;
import supersymmetry.loaders.SusyOreDictionaryLoader;
import supersymmetry.loaders.recipes.SuSyRecipeLoader;
import supersymmetry.modules.SuSyModules;

@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public class CommonProxy {

    public void preLoad() {
        GeckoLib.initialize();
        SusyStoneTypes.init();
        Particles.init();
        Particles.register();
        CelestialObjects.init();
    }

    /**
     * Checks for a canary file in the config directory and deletes it if found.
     * Also cleans up the Groovy cache folder to prevent update issues.
     */
    public void checkCanaryFile() {
        try {
            // Handle canary file in config/susy/
            File configDir = new File(Loader.instance().getConfigDir(), "susy");
            if (configDir.exists() || configDir.mkdirs()) {
                File canaryFile = new File(configDir, "susy_canary");
                if (canaryFile.exists()) {
                    SusyLog.logger.info("Found canary file for update - performing cleanup actions");
                    if (!canaryFile.delete()) {
                        SusyLog.logger.warn("Failed to delete canary file: {}", canaryFile.getAbsolutePath());
                    }
                    // Clean up Groovy cache
                    File gameDir = Loader.instance().getConfigDir().getParentFile();
                    File groovyCacheDir = new File(gameDir, "cache/groovy");
                    if (groovyCacheDir.exists() && groovyCacheDir.isDirectory()) {
                        SusyLog.logger.info("Cleaning up Groovy cache at: {}", groovyCacheDir.getAbsolutePath());
                        deleteDirectory(groovyCacheDir);
                    }
                }
            } else {
                SusyLog.logger.warn("Failed to access or create susy config directory");
            }
        } catch (Exception e) {
            SusyLog.logger.error("Error during cleanup operations", e);
        }
    }

    /**
     * Recursively deletes a directory and all its contents.
     *
     * @param directory
     *                  the directory to delete
     * @return true if the directory was successfully deleted, false otherwise
     */
    private boolean deleteDirectory(File directory) {
        if (directory.isDirectory()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    deleteDirectory(file);
                }
            }
        }
        return directory.delete();
    }

    public void load() {
        SuSyWorldLoader.init();
        if ((boolean) Launch.blackboard.get("fml.deobfuscatedEnvironment")) {
            new MobHordeEvent((p) -> new EntityZombie(p.world), 4, 8, "zombies").setMaximumDistanceUnderground(10)
                    .setNightOnly(true);
        }
        HyperDefoliantBehavior.registerDispenserBehavior(new ItemStack(SuSyMetaItems.HYPER_DEFOLIANT.getMetaItem()));
    }

    public void postLoad() {
        // Remove the ULV energy hatches from multiblock preview, they are a trap for
        // new players
        MultiblockAbility.REGISTRY.get(MultiblockAbility.INPUT_ENERGY).remove(0);
        MultiblockAbility.REGISTRY.get(MultiblockAbility.OUTPUT_ENERGY).remove(0);
    }

    @SubscribeEvent
    public static void registerBlocks(@NotNull RegistryEvent.Register<Block> event) {
        IForgeRegistry<Block> registry = event.getRegistry();
        for (SusyStoneVariantBlock block : SuSyBlocks.SUSY_STONE_BLOCKS.values())
            registry.register(block);

        for (Block b : susyBlocks) {
            registry.register(b);
        }
        registry.register(REGOLITH);
        registry.register(GOOG);
        registry.register(SuSyBlocks.AIRLOCK_DOOR);

        SuSyMetaBlocks.SHEETED_FRAME_BLOCKS.forEach(registry::register);

        for (val materialRegistry : GregTechAPI.materialManager.getRegistries()) {
            for (val material : materialRegistry) {
                if (material.hasProperty(SuSyPropertyKey.TANKLESS_FLUID_PIPE)) {
                    for (val pipe : TANKLESS_FLUID_PIPES.get(materialRegistry.getModid())) {
                        if (!pipe.getItemPipeType(pipe.getItem(material)).getOrePrefix().isIgnored(material)) {
                            pipe.addPipeMaterial(material, material.getProperty(SuSyPropertyKey.TANKLESS_FLUID_PIPE));
                        }
                    }
                }
            }

            for (val pipe : TANKLESS_FLUID_PIPES.get(materialRegistry.getModid())) registry.register(pipe);
        }
    }

    @SubscribeEvent
    public static void registerItems(@NotNull RegistryEvent.Register<Item> event) {
        IForgeRegistry<Item> registry = event.getRegistry();
        SuSyMetaItems.initSubItems();

        for (SusyStoneVariantBlock block : SuSyBlocks.SUSY_STONE_BLOCKS.values())
            registry.register(createItemBlock(block, VariantItemBlock::new));
        susyBlocks.stream().distinct().forEach(vb -> registry.register(createItemBlock(vb, VariantItemBlock::new)));
        registry.register(createItemBlock(REGOLITH, VariantItemBlockFalling::new));
        registry.register(createItemBlock(GOOG, ItemBlock::new));
        SuSyMetaBlocks.SHEETED_FRAME_BLOCKS.stream().map(block -> createItemBlock(block, SheetedFrameItemBlock::new))
                .forEach(registry::register);

        for (val materialRegistry : GregTechAPI.materialManager.getRegistries()) {
            for (val pipe : TANKLESS_FLUID_PIPES.get(materialRegistry.getModid())) {
                if (!pipe.getEnabledMaterials().isEmpty()) {
                    registry.register(createItemBlock(pipe, ItemBlockTanklessFluidPipe::new));
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void registerMaterials(@NotNull MaterialEvent event) {
        SusyMaterials.init();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void postRegisterMaterials(@NotNull PostMaterialEvent event) {
        MetaItems.addOrePrefix(SusyOrePrefix.catalystPellet);
        MetaItems.addOrePrefix(SusyOrePrefix.catalystBed);
        MetaItems.addOrePrefix(SusyOrePrefix.flotated);
        MetaItems.addOrePrefix(SusyOrePrefix.sifted);
        MetaItems.addOrePrefix(SusyOrePrefix.concentrate);
        MetaItems.addOrePrefix(SusyOrePrefix.fiber);
        MetaItems.addOrePrefix(SusyOrePrefix.wetFiber);
        MetaItems.addOrePrefix(SusyOrePrefix.thread);
        MetaItems.addOrePrefix(SusyOrePrefix.dustWet);
        MetaItems.addOrePrefix(SusyOrePrefix.electrode);
        MetaItems.addOrePrefix(SusyOrePrefix.pin);
        MetaItems.addOrePrefix(SusyOrePrefix.target);
        MetaItems.addOrePrefix(SusyOrePrefix.linerConical);
        MetaItems.addOrePrefix(SusyOrePrefix.chargeExplosive);
        MetaItems.addOrePrefix(SusyOrePrefix.ballast);
        MetaItems.addOrePrefix(SusyOrePrefix.bearingBall);

        Materials.Aluminium.addFlags("continuously_cast");
        SusyGeneratedFluidHandler.init();

        SusyMaterials.changeFlags();
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public static void itemToolTip(ItemTooltipEvent event) {
        handleCoilTooltips(event);
        addTooltip(event, "susy.machine.steam_extractor",
                TooltipHelper.BLINKING_ORANGE + I18n.format("susy.machine.steam_extractor_cannot_melt_items.warning"),
                2);
    }

    private static void handleCoilTooltips(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        if (!(itemStack.getItem() instanceof VariantItemBlock)) {
            return;
        }
        VariantItemBlock itemBlock = (VariantItemBlock) itemStack.getItem();
        IBlockState state = itemBlock.getBlockState(itemStack);
        IHeatingCoilBlockStats coilStats = GregTechAPI.HEATING_COILS.get(state);
        if (coilStats == null) {
            return;
        }
        Block block = Block.getBlockFromItem(itemStack.getItem());
        if (block instanceof BlockWireCoil) {
            BlockWireCoil wireCoilBlock = (BlockWireCoil) block;
            BlockWireCoil.CoilType originalStats = wireCoilBlock.getState(state);
            String oldTemperature = I18n.format(
                    "tile.wire_coil.tooltip_heat",
                    originalStats.getCoilTemperature());
            String newTemperature = I18n.format(
                    "tile.wire_coil.tooltip_heat",
                    coilStats.getCoilTemperature());
            int index = event.getToolTip().indexOf(oldTemperature);
            if (index >= 0) {
                event.getToolTip().set(index, newTemperature);
            }
        }

        if (TooltipHelper.isShiftDown()) {
            event.getToolTip().add(
                    I18n.format("tile.wire_coil.tooltip_evaporation"));

            event.getToolTip().add(
                    I18n.format(
                            "tile.wire_coil.tooltip_energy_evaporating",
                            coilStats.getCoilTemperature() / 1000));
        }
    }

    // Since this function checks if the key is in the translation key, you can
    // sometimes add tooltips to multiple items
    // with a single call of the function. Useful for hitting both basic and high
    // pressure steam machines, for example.
    private static void addTooltip(ItemTooltipEvent event, String key, String toolTip, int index) {
        if (event.getItemStack().getTranslationKey().contains(key)) {
            event.getToolTip().add(index, toolTip);
        }
    }

    @SubscribeEvent()
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        SusyOreDictionaryLoader.init();
        SuSyMetaBlocks.registerOreDict();
        SuSyRecipeLoader.init();
    }

    @SubscribeEvent
    public static void registerModuleContainer(ModuleContainerRegistryEvent event) {
        ModuleManager.getInstance().registerContainer(new SuSyModules());
    }

    private static <T extends Block> ItemBlock createItemBlock(T block, Function<T, ItemBlock> producer) {
        ItemBlock itemBlock = producer.apply(block);
        itemBlock.setRegistryName(Objects.requireNonNull(block.getRegistryName()));
        return itemBlock;
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Biome> evt) {
        SuSyBiomes.LUNAR_HIGHLANDS = new BiomeLunarHighlands(new Biome.BiomeProperties("Lunar Highlands")
                .setRainDisabled().setBaseHeight(2f).setHeightVariation(0.4f).setRainfall(0).setTemperature(0.3f));
        SuSyBiomes.LUNAR_HIGHLANDS.setRegistryName(Supersymmetry.MODID, "lunar_highlands");
        evt.getRegistry().register(SuSyBiomes.LUNAR_HIGHLANDS);
        addTypes(SuSyBiomes.LUNAR_HIGHLANDS, Type.DEAD, Type.VOID, Type.NETHER);

        SuSyBiomes.LUNAR_MARIA = new BiomeLunarMaria(new Biome.BiomeProperties("Lunar Maria").setRainDisabled()
                .setBaseHeight(0f).setHeightVariation(0.1f).setRainfall(0).setTemperature(0.3f));
        SuSyBiomes.LUNAR_MARIA.setRegistryName(Supersymmetry.MODID, "lunar_maria");
        evt.getRegistry().register(SuSyBiomes.LUNAR_MARIA);
        addTypes(SuSyBiomes.LUNAR_MARIA, Type.DEAD, Type.VOID, Type.NETHER);

        SuSyBiomes.LUNAR_KREEP_TERRANE = new BiomeLunarKreepTerrane(new Biome.BiomeProperties("Lunar KREEP Terrane")
                .setRainDisabled().setBaseHeight(2f).setHeightVariation(0.3f).setRainfall(0).setTemperature(0.3f));
        SuSyBiomes.LUNAR_KREEP_TERRANE.setRegistryName(Supersymmetry.MODID, "lunar_kreep_terrane");
        evt.getRegistry().register(SuSyBiomes.LUNAR_KREEP_TERRANE);
        addTypes(SuSyBiomes.LUNAR_KREEP_TERRANE, Type.DEAD, Type.VOID, Type.NETHER);

        SuSyDimensions.init();
    }

    @SubscribeEvent
    public static void registerPotions(@NotNull RegistryEvent.Register<Potion> event) {
        event.getRegistry().register(PotionDropPodSickness.INSTANCE);
    }
}
