package supersymmetry.integration.jei;

import static supersymmetry.api.fluids.SusyGeneratedFluidHandler.CAST_MATERIALS;
import static supersymmetry.common.blocks.SuSyMetaBlocks.TANKLESS_FLUID_PIPES;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.NullMarked;

import cam72cam.immersiverailroading.IRItems;
import gregtech.api.GTValues;
import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.MetaItem.MetaValueItem;
import gregtech.api.modules.GregTechModule;
import gregtech.api.recipes.RecipeMaps;
import gregtech.api.util.Mods;
import gregtech.integration.IntegrationSubmodule;
import lombok.val;
import mezz.jei.api.*;
import mezz.jei.api.ingredients.IModIngredientRegistration;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import supersymmetry.Supersymmetry;
import supersymmetry.api.chisel.ExtendedChiselRegistry;
import supersymmetry.api.particle.ParticleBeam;
import supersymmetry.api.recipes.SuSyRecipeMaps;
import supersymmetry.api.rocketry.fuels.LiquidRocketFuelEntry;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.item.behavior.SuSyAttachmentBehaviour;
import supersymmetry.common.item.behavior.SuSyGunBehavior;
import supersymmetry.common.metatileentities.SuSyMetaTileEntities;
import supersymmetry.integration.jei.category.ExtendedChiselCategory;
import supersymmetry.integration.jei.category.ExtendedChiselRecipeWrapper;
import supersymmetry.integration.jei.category.GunStatsCategory;
import supersymmetry.integration.jei.category.GunStatsWrapper;
import supersymmetry.integration.jei.category.StrandCategory;
import supersymmetry.integration.jei.category.StrandInfo;
import supersymmetry.integration.jei.ingredient.ParticleBeamHelper;
import supersymmetry.integration.jei.ingredient.ParticleBeamListFactory;
import supersymmetry.integration.jei.ingredient.ParticleBeamRenderer;
import supersymmetry.integration.jei.ingredient.ParticleType;
import supersymmetry.modules.SuSyModules;

@JEIPlugin
@GregTechModule(moduleID = SuSyModules.MODULE_JEI,
                containerID = Supersymmetry.MODID,
                modDependencies = Mods.Names.JUST_ENOUGH_ITEMS,
                name = "SuSy JEI Integration",
                description = "SuSy JEI Integration Module")
public class JeiModule extends IntegrationSubmodule implements IModPlugin {

    @Override
    public void registerSubtypes(@NotNull ISubtypeRegistry subtypeRegistry) {
        subtypeRegistry.registerSubtypeInterpreter(IRItems.ITEM_ROLLING_STOCK.internal,
                new RollingStockSubtypeHandler());
    }

    @Override
    public void registerIngredients(IModIngredientRegistration registry) {
        List<ParticleBeam> particleBeamList = ParticleBeamListFactory.createList();
        ParticleBeamHelper particleBeamHelper = new ParticleBeamHelper();
        ParticleBeamRenderer particleBeamRenderer = new ParticleBeamRenderer();
        registry.register(ParticleType.Particle, particleBeamList, particleBeamHelper, particleBeamRenderer);
    }

    @Override
    public void register(IModRegistry registry) {
        String semiFluidMapId = GTValues.MODID + ":" + RecipeMaps.SEMI_FLUID_GENERATOR_FUELS.getUnlocalizedName();

        registry.addRecipeCatalyst(SuSyMetaTileEntities.LARGE_BRONZE_BOILER.getStackForm(), semiFluidMapId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.LARGE_STEEL_BOILER.getStackForm(), semiFluidMapId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.STEAM_BOILER_LIQUID_BRONZE.getStackForm(), semiFluidMapId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.STEAM_BOILER_LIQUID_STEEL.getStackForm(), semiFluidMapId);

        String solidMapId = GTValues.MODID + ":" + SuSyRecipeMaps.BOILER_RECIPES.getUnlocalizedName();

        registry.addRecipeCatalyst(SuSyMetaTileEntities.LARGE_BRONZE_BOILER.getStackForm(), solidMapId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.LARGE_STEEL_BOILER.getStackForm(), solidMapId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.STEAM_BOILER_COAL_BRONZE.getStackForm(), solidMapId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.STEAM_BOILER_COAL_STEEL.getStackForm(), solidMapId);

        registry.addRecipes(LiquidRocketFuelEntry.getFuelRegistry().values().stream().map(RocketFuelWrapper::new)
                .collect(Collectors.toList()), RocketFuelCategory.UID);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.LAUNCH_PAD.getStackForm(), RocketFuelCategory.UID);
        String largeRESMapId = GTValues.MODID + ":" + SuSyRecipeMaps.LARGE_RES_RECIPES.getUnlocalizedName();
        registry.addRecipeCatalyst(SuSyMetaTileEntities.LARGE_RES.getStackForm(), largeRESMapId);

        String strandCastingId = GTValues.MODID + ":strand_casting";
        registry.addRecipes(CAST_MATERIALS.stream().map(StrandInfo::new).collect(Collectors.toList()), strandCastingId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.TURNING_ZONE.getStackForm(), strandCastingId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.ROLLING_MILL.getStackForm(), strandCastingId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.CLUSTER_MILL.getStackForm(), strandCastingId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.FLYING_SHEAR.getStackForm(), strandCastingId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.SLAB_MOLD.getStackForm(), strandCastingId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.BILLET_MOLD.getStackForm(), strandCastingId);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.STRAND_COOLER.getStackForm(), strandCastingId);

        List<ExtendedChiselRecipeWrapper> chiselRecipes = ExtendedChiselRegistry.getAllGroups().stream()
                .map(ExtendedChiselRecipeWrapper::new)
                .filter(wrapper -> wrapper.getVariantCount() > 1)
                .collect(Collectors.toList());
        registry.addRecipes(chiselRecipes, ExtendedChiselCategory.UID);
        registry.addRecipeCatalyst(SuSyMetaTileEntities.EXTENDED_CHISEL_MAKER.getStackForm(),
                ExtendedChiselCategory.UID);

        registerGunStats(registry);
    }

    private static void registerGunStats(IModRegistry registry) {
        MetaItem<?> metaItem = SuSyMetaItems.getMetaItem();
        if (metaItem == null) {
            return;
        }
        List<MetaItem<?>.MetaValueItem> allItems = new ArrayList<>(metaItem.getAllItems());
        allItems.sort(Comparator.comparingInt(item -> item.metaValue));

        List<ItemStack> allAttachments = new ArrayList<>();
        for (MetaItem<?>.MetaValueItem item : allItems) {
            ItemStack stack = item.getStackForm();
            if (SuSyAttachmentBehaviour.getAttachmentBehaviour(stack) != null) {
                allAttachments.add(stack);
            }
        }

        List<GunStatsWrapper> gunStats = new ArrayList<>();
        for (MetaItem<?>.MetaValueItem item : allItems) {
            ItemStack stack = item.getStackForm();
            SuSyGunBehavior gun = SuSyMetaItems.getGunBehaviour(stack);
            if (gun != null) {
                gunStats.add(new GunStatsWrapper(stack, gun, allAttachments));
            }
        }
        if (!gunStats.isEmpty()) {
            registry.addRecipes(gunStats, GunStatsCategory.UID);
        }
        if (SuSyMetaTileEntities.WEAPONS_FACTORY != null && SuSyMetaTileEntities.WEAPONS_FACTORY.length > 0 &&
                SuSyMetaTileEntities.WEAPONS_FACTORY[0] != null) {
            registry.addRecipeCatalyst(SuSyMetaTileEntities.WEAPONS_FACTORY[0].getStackForm(), GunStatsCategory.UID);
        }
        if (SuSyMetaTileEntities.LARGE_WEAPONS_FACTORY != null) {
            registry.addRecipeCatalyst(SuSyMetaTileEntities.LARGE_WEAPONS_FACTORY.getStackForm(), GunStatsCategory.UID);
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        registry.addRecipeCategories(new RocketFuelCategory(registry.getJeiHelpers().getGuiHelper()));
        registry.addRecipeCategories(new StrandCategory(registry.getJeiHelpers().getGuiHelper()));
        registry.addRecipeCategories(new ExtendedChiselCategory(registry.getJeiHelpers().getGuiHelper()));
        registry.addRecipeCategories(new GunStatsCategory(registry.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerCollapsibleGroups(@NonNull ICollapsibleGroupRegistry registry) {
        buildTanklessFluidPipeGroup(registry);
        buildAmmoAndMagazineGroups(registry);
    }

    private static void buildAmmoAndMagazineGroups(@NonNull ICollapsibleGroupRegistry registry) {
        addMetaItemSubGroup(registry, "magazine_5", SuSyMetaItems.MAGAZINE_5);
        addMetaItemSubGroup(registry, "magazine_10", SuSyMetaItems.MAGAZINE_10);
        addMetaItemSubGroup(registry, "magazine_15", SuSyMetaItems.MAGAZINE_15);
        addMetaItemSubGroup(registry, "magazine_20", SuSyMetaItems.MAGAZINE_20);
        addMetaItemSubGroup(registry, "magazine_30", SuSyMetaItems.MAGAZINE_30);
        addMetaItemSubGroup(registry, "magazine_50", SuSyMetaItems.MAGAZINE_50);
        addMetaItemSubGroup(registry, "belt_200", SuSyMetaItems.BELT_200);
        addMetaItemSubGroup(registry, "paper_cartridge", SuSyMetaItems.PAPER_CARTRIDGE);
        addMetaItemSubGroup(registry, "gunpowder_cartridge", SuSyMetaItems.GUNPOWDER_CARTRIDGE);
        addMetaItemSubGroup(registry, "stripper_clip", SuSyMetaItems.STRIPPER_CLIP);
        addMetaItemSubGroup(registry, "shotgun_shell", SuSyMetaItems.SHOTGUN_SHELL);
        addMetaItemSubGroup(registry, "basic_cartridge", SuSyMetaItems.BASIC_CARTRIDGE);
    }

    private static void addMetaItemSubGroup(@NonNull ICollapsibleGroupRegistry registry, String id,
                                            MetaValueItem item) {
        if (item == null) {
            return;
        }
        NonNullList<ItemStack> subItems = NonNullList.create();
        item.getSubItemHandler().getSubItems(item.getStackForm(), CreativeTabs.SEARCH, subItems);
        if (subItems.size() > 1) {
            addGroup(registry, id, subItems);
        }
    }

    private static void buildTanklessFluidPipeGroup(@NonNull ICollapsibleGroupRegistry registry) {
        List<ItemStack> stacks = new ArrayList<>();
        for (val blocks : TANKLESS_FLUID_PIPES.values()) {
            for (val block : blocks) {
                addSubBlocks(stacks, block);
            }
        }
        addGroup(registry, "tankless_fluid_pipes", stacks);
    }

    @NullMarked
    private static void addSubBlocks(List<ItemStack> out, Block block) {
        NonNullList<ItemStack> sub = NonNullList.create();
        block.getSubBlocks(CreativeTabs.SEARCH, sub);
        out.addAll(sub);
    }

    @NullMarked
    private static void addGroup(ICollapsibleGroupRegistry registry,
                                 String id,
                                 Collection<ItemStack> stacks) {
        registry.newGroup(Supersymmetry.MODID + ":" + id, Supersymmetry.MODID + ".jei.group." + id)
                .add(stacks.toArray())
                .build();
    }
}
