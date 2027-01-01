package supersymmetry;

import net.minecraft.item.EnumDyeColor;
import net.minecraftforge.client.model.obj.OBJLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.*;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.NotNull;

import gregtech.GTInternalTags;
import li.cil.oc.api.Driver;
import li.cil.oc.api.FileSystem;
import li.cil.oc.api.Items;
import supercritical.common.SCConfigHolder;
import supersymmetry.api.blocks.SuSyHeatingCoils;
import supersymmetry.api.capability.SuSyCapabilities;
import supersymmetry.api.sound.SoundAtmospheres;
import supersymmetry.api.sound.SoundProfiles;
import supersymmetry.api.sound.SusySounds;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.client.shaders.ShaderManager;
import supersymmetry.common.CommonProxy;
import supersymmetry.common.SusyMetaEntities;
import supersymmetry.common.advancement.SusyCriteriaTriggers;
import supersymmetry.common.blocks.SuSyBlocks;
import supersymmetry.common.blocks.SuSyMetaBlocks;
import supersymmetry.common.command.*;
import supersymmetry.common.covers.SuSyCoverBehaviors;
import supersymmetry.common.event.DimensionBreathabilityHandler;
import supersymmetry.common.item.ItemToolbelt;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.metatileentities.SuSyMetaTileEntities;
import supersymmetry.common.metatileentities.single.electric.MetaTileEntityDefoliator;
import supersymmetry.common.rocketry.SusyRocketComponents;
import supersymmetry.common.tileentities.SuSyTileEntities;
import supersymmetry.common.warfare.payload.SuSyPayloads;
import supersymmetry.common.warfare.simulations.Simulations;
import supersymmetry.integration.immersiverailroading.gui.SuSyIRGUITypes;
import supersymmetry.integration.opencomputers.DriverSpeaker;
import supersymmetry.loaders.SuSyIRLoader;
import supersymmetry.network.SuSyNetwork;

@Mod(name = Supersymmetry.NAME,
     modid = Supersymmetry.MODID,
     version = Tags.MOD_VERSION,
     dependencies = GTInternalTags.DEP_VERSION_STRING + ";required-after:gcym;after:immersiverailroading")

public class Supersymmetry {

    public static final String NAME = Tags.MOD_NAME;
    public static final String MODID = Tags.MOD_ID;

    @SidedProxy(modId = MODID,
                clientSide = "supersymmetry.client.ClientProxy",
                serverSide = "supersymmetry.common.CommonProxy")
    public static CommonProxy proxy;

    @Mod.Instance(Supersymmetry.MODID)
    public static Supersymmetry instance;

    @Mod.EventHandler
    public void onModConstruction(FMLConstructionEvent event) {
        // This is now a config option I think
        // GTValues.HT = true;
        SuSyIRLoader.initDefinitions();
        SuSyIRLoader.initEntities();
        SuSyIRGUITypes.init();

        // Very annoying config
        SCConfigHolder.misc.enableMaterialModifications = false;

        // Groovyscript starts immediately!
        proxy.checkCanaryFile();
    }

    @Mod.EventHandler
    public void onPreInit(@NotNull FMLPreInitializationEvent event) {
        proxy.preLoad();

        SuSyNetwork.init();
        SuSyMetaBlocks.init();
        SuSyMetaItems.initMetaItems();
        SuSyBlocks.init();
        SuSyHeatingCoils.init();

        SusySounds.registerSounds();
        SoundProfiles.init();
        SoundAtmospheres.init();

        SuSyMetaTileEntities.init();
        SuSyCapabilities.init();

        // ItemGTTool's constructor already sets the registry name from domain + id.
        ItemToolbelt.TOOLBELT = new ItemToolbelt("susy", "toolbelt");
        net.minecraftforge.fml.common.registry.GameRegistry.findRegistry(net.minecraft.item.Item.class)
                .register(ItemToolbelt.TOOLBELT);

        supersymmetry.common.crafting.DyeableRecipes dyeableRecipes = new supersymmetry.common.crafting.DyeableRecipes();
        net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.register(dyeableRecipes);

        // One belt per material, as the fork's ToolRecipeHandler does; the material drives the slot count.
        for (gregtech.api.unification.material.Material material : gregtech.api.GregTechAPI.materialManager
                .getRegisteredMaterials()) {
            if (!material.hasFlag(gregtech.api.unification.material.info.MaterialFlags.GENERATE_BOLT_SCREW) ||
                    !material.hasFlag(gregtech.api.unification.material.info.MaterialFlags.GENERATE_RING) ||
                    material.getProperty(gregtech.api.unification.material.properties.PropertyKey.TOOL) == null) {
                // IGTTool.get requires a tool property; only tool materials make belts.
                continue;
            }

            net.minecraftforge.oredict.ShapedOreRecipe beltRecipe = new net.minecraftforge.oredict.ShapedOreRecipe(null,
                    ItemToolbelt.TOOLBELT.get(material), "SSS", "LLL", "RSR",
                    'L', new net.minecraft.item.ItemStack(net.minecraft.init.Items.LEATHER),
                    'S', new gregtech.api.unification.stack.UnificationEntry(
                            gregtech.api.unification.ore.OrePrefix.screw, material).toString(),
                    'R', new gregtech.api.unification.stack.UnificationEntry(
                            gregtech.api.unification.ore.OrePrefix.ring, material).toString());
            beltRecipe.setRegistryName(new net.minecraft.util.ResourceLocation("susy",
                    "toolbelt_" + material.toString()));
            net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.register(beltRecipe);
        }

        SusyMetaEntities.init();
        SusyCriteriaTriggers.init();

        if (FMLLaunchHandler.side() == Side.CLIENT) {
            OBJLoader.INSTANCE.addDomain(MODID);
        }

        DimensionBreathabilityHandler.loadConfig();
    }

    @Mod.EventHandler
    public void onInit(@NotNull FMLInitializationEvent event) {
        proxy.load();
        if (event.getSide().isClient()) {
            ShaderManager.initShaders();
        }
        SuSyCoverBehaviors.init();

        Driver.add(new DriverSpeaker());

        Items.registerFloppy(
                "speaker example",
                EnumDyeColor.GRAY,
                () -> FileSystem.fromClass(Supersymmetry.class, "susy", "speaker_audio"),
                true);

        Items.registerFloppy(
                "constructoid-M",
                EnumDyeColor.RED,
                () -> FileSystem.fromClass(Supersymmetry.class, "susy", "constructoid/constructoid_m"),
                true);

        Items.registerFloppy(
                "constructoid-S",
                EnumDyeColor.CYAN,
                () -> FileSystem.fromClass(Supersymmetry.class, "susy", "constructoid/constructoid_s"),
                true);
    }

    @Mod.EventHandler
    public void onPostInit(@NotNull FMLPostInitializationEvent event) {
        SusyRocketComponents.init();
        SuSyPayloads.register();
        MetaTileEntityDefoliator.DefoliatorReplacements.init(); // appease GTFO
        proxy.postLoad();
    }

    @Mod.EventHandler
    public void onServerStarting(@NotNull FMLServerStartingEvent event) {
        CommandHordeBase hordeCommand = new CommandHordeBase();
        CommandRecipemapDump jeidump = new CommandRecipemapDump();
        CommandUntranslatedKeys untranslatedKeys = new CommandUntranslatedKeys();
        CommandMultiblock multiblockCommand = new CommandMultiblock();
        CommandTPDimSpace tpDimSpace = new CommandTPDimSpace();

        event.registerServerCommand(hordeCommand);
        event.registerServerCommand(jeidump);
        event.registerServerCommand(untranslatedKeys);
        event.registerServerCommand(multiblockCommand);
        event.registerServerCommand(tpDimSpace);

        hordeCommand.addSubcommand(new CommandHordeStart());
        hordeCommand.addSubcommand(new CommandHordeStop());
        hordeCommand.addSubcommand(new CommandHordeStatus());
        hordeCommand.addSubcommand(new CommandHordeKill());
        hordeCommand.addSubcommand(new CommandHordeResetScripted());

        event.registerServerCommand(new CommandFactionHate());
        event.registerServerCommand(new CommandOwnership());
    }

    @Mod.EventHandler
    public void onServerStopping(@NotNull FMLServerStoppingEvent event) {
        // The shutdown save runs after this event, so marking everything dirty here persists the
        // final simulation and clock state without writing on every tick.
        Simulations.saveAll();
    }

    @Mod.EventHandler
    public void onServerStopped(@NotNull FMLServerStoppedEvent event) {
        Simulations.reset();
        GlobalClock.reset();
    }

    @SideOnly(Side.CLIENT)
    @Mod.EventHandler
    public void registerRenderers(FMLPreInitializationEvent event) {
        SuSyTileEntities.registerRenderers();
    }
}
