package supersymmetry.client;

import static org.lwjgl.opengl.GL11.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.IRegistry;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.client.model.obj.OBJLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.lwjgl.input.Keyboard;

import dev.tianmi.sussypatches.common.SusConfig;
import gregtech.api.GTValues;
import gregtech.api.GregTechAPI;
import gregtech.api.items.armor.ArmorMetaItem;
import gregtech.api.items.metaitem.MetaOreDictItem;
import gregtech.api.items.toolitem.IGTTool;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.stack.UnificationEntry;
import gregtech.api.util.Mods;
import gregtech.api.util.input.KeyBind;
import gregtech.client.utils.TooltipHelper;
import software.bernie.geckolib3.GeckoLib;
import supersymmetry.SuSyValues;
import supersymmetry.Supersymmetry;
import supersymmetry.SusyConfig;
import supersymmetry.api.input.SuSyKeyBind;
import supersymmetry.api.items.CargoItemStackHandler;
import supersymmetry.api.recipes.catalysts.CatalystGroup;
import supersymmetry.api.recipes.catalysts.CatalystInfo;
import supersymmetry.api.util.RenderMaskManager;
import supersymmetry.api.util.SuSyUtility;
import supersymmetry.client.audio.ClientSoundScheduler;
import supersymmetry.client.event.ActiveFluidVisualHandler;
import supersymmetry.client.event.MissingModelCreator;
import supersymmetry.client.renderer.block.FlammableAirModelLoader;
import supersymmetry.client.renderer.gun.GunAttachmentViewportRenderer;
import supersymmetry.client.renderer.gun.GunItemStackRenderer;
import supersymmetry.client.renderer.handler.DustFogRenderer;
import supersymmetry.client.renderer.handler.VariantCoverableBlockRenderer;
import supersymmetry.client.renderer.particles.SusyParticleBlueTracer;
import supersymmetry.client.renderer.particles.SusyParticleGreenTracer;
import supersymmetry.client.renderer.particles.SusyParticleRedTracer;
import supersymmetry.client.renderer.handler.entity.HumanoidAnimationState;
import supersymmetry.client.renderer.handler.entity.HumanoidLocomotionState;
import supersymmetry.client.renderer.handler.entity.HumanoidTextureEffectState;
import supersymmetry.client.renderer.particles.SusyParticleRocketFlame;
import supersymmetry.client.renderer.pipe.TanklessFluidPipeRenderer;
import supersymmetry.client.renderer.textures.SuSyConnectedTextures;
import supersymmetry.common.CommonProxy;
import supersymmetry.common.SusyMetaEntities;
import supersymmetry.common.blocks.SheetedFrameItemBlock;
import supersymmetry.common.blocks.SuSyBlocks;
import supersymmetry.common.blocks.SuSyMetaBlocks;
import supersymmetry.common.entities.EntityAbstractRocket;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.item.armor.AdvancedBreathingApparatus;
import supersymmetry.common.item.armor.SpaceSuit;
import supersymmetry.common.item.behavior.PipeNetWalkerBehavior;
import supersymmetry.common.item.behavior.SuSyAttachmentUI;
import supersymmetry.common.network.CPacketRocketLaunch;
import supersymmetry.common.network.SPacketSpeakerAudio;
import supersymmetry.common.network.SpeakerCodec;
import supersymmetry.loaders.SuSyFluidTooltipLoader;
import supersymmetry.loaders.SuSyIRLoader;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = Supersymmetry.MODID, value = Side.CLIENT)
public class ClientProxy extends CommonProxy {

    public static int titleRenderTimer = -1;
    private static final int TITLE_RENDER_LENGTH = 150;

    @Override
    public void preLoad() {
        super.preLoad();
        GeckoLib.initialize();
        SpeakerCodec.register();
        SuSyKeyBind.init();
        SusyMetaEntities.initRenderers();
        SuSyIRLoader.initEntityRenderers();
        VariantCoverableBlockRenderer.preInit();
        TanklessFluidPipeRenderer.INSTANCE.preInit();
        ModelLoaderRegistry.registerLoader(FlammableAirModelLoader.INSTANCE); // can be moved somewhere else if
                                                                              // necessary
                                                                              // (I think)
    }

    @Override
    public void load() {
        super.load();
        SuSyMetaBlocks.registerColors();
        SuSyFluidTooltipLoader.registerTooltips();
        MinecraftForge.EVENT_BUS.register(DustFogRenderer.class);
        GunItemStackRenderer.registerGuns();
        SuSyAttachmentUI.setViewportRenderer(GunAttachmentViewportRenderer::renderViewport);
        MinecraftForge.EVENT_BUS.register(ClientSoundScheduler.class);
    }

    @Override
    public void postLoad() {
        super.postLoad();
        Framebuffer fb = Minecraft.getMinecraft().getFramebuffer();
        if (fb != null && !fb.isStencilEnabled()) {
            fb.enableStencil();
        }
        IResourceManager resourceManager = Minecraft.getMinecraft().getResourceManager();
        if (resourceManager instanceof IReloadableResourceManager reloadable) {
            reloadable.registerReloadListener(GunItemStackRenderer::onResourceManagerReload);
        }
        if (Loader.isModLoaded("sussypatches") && Mods.CTM.isModLoaded() && SusConfig.FEAT.multiCTM) {
            SuSyConnectedTextures.init();
        }
    }

    @SubscribeEvent
    public static void addMaterialFormulaHandler(@NonNull ItemTooltipEvent event) {
        // ensure itemstack is a sheetedframe
        ItemStack itemStack = event.getItemStack();
        if (!(itemStack.getItem() instanceof SheetedFrameItemBlock))
            return;

        UnificationEntry unificationEntry = OreDictUnifier.getUnificationEntry(itemStack);

        // ensure chemical composition does exist to be added
        if (unificationEntry != null && unificationEntry.material != null) {
            if (unificationEntry.material.getChemicalFormula() != null &&
                    !unificationEntry.material.getChemicalFormula().isEmpty())
                // pretty YELLOW is being auto-converted to a string
                event.getToolTip().add(TextFormatting.YELLOW + unificationEntry.material.getChemicalFormula());
        }
    }

    @SubscribeEvent
    public static void addWeightTooltip(@NonNull ItemTooltipEvent event) {
        if (event.getEntityPlayer() == null || !TooltipHelper.isShiftDown()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        List<String> tooltips = event.getToolTip();

        double weight = CargoItemStackHandler.getMass(stack);
        tooltips.add(SuSyUtility.formatDouble("item.susy.weight", "%.4g", weight / 1000));
    }

    @SubscribeEvent
    public static void addPipelinerTooltip(@NonNull ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<String> tooltips = event.getToolTip();

        if (stack.getItem() instanceof IGTTool tool &&
                tool.getToolStats().getBehaviors().contains(PipeNetWalkerBehavior.INSTANCE)) {
            tooltips.add(I18n.format("item.susy.tool.tooltip.pipeliner",
                    GameSettings.getKeyDisplayString(KeyBind.TOOL_AOE_CHANGE.toMinecraft().getKeyCode())));
        }
    }

    @SubscribeEvent
    public static void addCatalystTooltipHandler(@NonNull ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        // Handles Item tooltips
        Collection<String> tooltips = new ArrayList<>();

        if (itemStack.getItem() instanceof MetaOreDictItem oreDictItem) { // Test for OreDictItems
            Optional<String> oreDictName = OreDictUnifier.getOreDictionaryNames(itemStack).stream().findFirst();
            if (oreDictName.isPresent() && oreDictItem.OREDICT_TO_FORMULA.containsKey(oreDictName.get()) &&
                    !oreDictItem.OREDICT_TO_FORMULA.get(oreDictName.get()).isEmpty()) {
                tooltips.add(TextFormatting.YELLOW + oreDictItem.OREDICT_TO_FORMULA.get(oreDictName.get()));
            }
        }

        for (CatalystGroup group : CatalystGroup.getCatalystGroups()) {
            ItemStack is = itemStack.copy();
            is.setCount(1);
            CatalystInfo catalystInfo = group.getCatalystInfos().get(is);
            if (catalystInfo != null) {
                tooltips.add(TextFormatting.UNDERLINE +
                        (TextFormatting.BLUE + I18n.format("susy.catalyst_group." + group.getName() + ".name")));
                if (catalystInfo.getTier() == CatalystInfo.NO_TIER) {
                    tooltips.add(TextFormatting.RED +
                            "Disclaimer: Catalyst bonuses for non-tiered catalysts have not yet been implemented.");
                    tooltips.add(
                            I18n.format("susy.universal.catalysts.tooltip.yield", catalystInfo.getYieldEfficiency()));
                    tooltips.add(
                            I18n.format("susy.universal.catalysts.tooltip.energy", catalystInfo.getEnergyEfficiency()));
                    tooltips.add(
                            I18n.format("susy.universal.catalysts.tooltip.speed", catalystInfo.getSpeedEfficiency()));
                } else {
                    tooltips.add(I18n.format("susy.universal.catalysts.tooltip.tier",
                            GTValues.V[catalystInfo.getTier()], GTValues.VNF[catalystInfo.getTier()]));
                    tooltips.add(I18n.format("susy.universal.catalysts.tooltip.yield.tiered",
                            catalystInfo.getYieldEfficiency()));
                    tooltips.add(I18n.format("susy.universal.catalysts.tooltip.energy.tiered",
                            catalystInfo.getEnergyEfficiency()));
                    tooltips.add(I18n.format("susy.universal.catalysts.tooltip.speed.tiered",
                            catalystInfo.getSpeedEfficiency()));
                }
            }
        }

        event.getToolTip().addAll(tooltips);
    }

    @SubscribeEvent
    public static void registerModels(@NotNull ModelRegistryEvent event) {
        SuSyBlocks.registerItemModels();
        SuSyMetaBlocks.registerItemModels();
    }

    @SubscribeEvent
    public static void bakeModel(ModelBakeEvent event) {
        IRegistry<ModelResourceLocation, IBakedModel> registry = event.getModelRegistry();
        bakeEntityModel(registry, "models/entity/soyuz.obj", SuSyValues.modelRocket);
        bakeEntityModel(registry, "models/entity/icbm.obj", SuSyValues.modelICBM);
        bakeEntityModel(registry, "models/entity/lunar_rocket.obj", SuSyValues.modelLunarRocket);
        bakeEntityModel(registry, "models/entity/earth_landing_system.obj", SuSyValues.modelEarthLandingSystem);
    }

    private static void bakeEntityModel(IRegistry<ModelResourceLocation, IBakedModel> registry, String path,
                                        ModelResourceLocation target) {
        try {
            IModel model = OBJLoader.INSTANCE.loadModel(new ResourceLocation(Supersymmetry.MODID, path));
            registry.putObject(target,
                    model.bake(model.getDefaultState(), DefaultVertexFormats.ITEM, ModelLoader.defaultTextureGetter()));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @SubscribeEvent
    public static void stitchTexture(TextureStitchEvent.Pre event) {
        TextureMap map = event.getMap();
        map.registerSprite(new ResourceLocation(Supersymmetry.MODID, "entities/soyuz"));
        map.registerSprite(new ResourceLocation(Supersymmetry.MODID, "entities/icbm"));
        map.registerSprite(new ResourceLocation(Supersymmetry.MODID, "entities/lunar_rocket"));
        map.registerSprite(new ResourceLocation(Supersymmetry.MODID, "entities/earth_landing_system"));
        map.registerSprite(new ResourceLocation(Supersymmetry.MODID, "armor/jet_wingpack"));
        map.registerSprite(new ResourceLocation(Supersymmetry.MODID, "particle/bubble"));
        map.registerSprite(new ResourceLocation(Supersymmetry.MODID, "particle/plume"));
        map.registerSprite(GunItemStackRenderer.MUZZLE_FLASH_SPRITE);
        for (ResourceLocation flame : SusyParticleRocketFlame.SPRITE_NAMES) {
            map.registerSprite(flame);
        }
        for (ResourceLocation tracerR : SusyParticleRedTracer.SPRITE_NAMES) {
            map.registerSprite(tracerR);
        }
        for (ResourceLocation tracerG : SusyParticleGreenTracer.SPRITE_NAMES) {
            map.registerSprite(tracerG);
        }
        for (ResourceLocation tracerB : SusyParticleBlueTracer.SPRITE_NAMES) {
            map.registerSprite(tracerB);
        }
        SuSyMetaItems.armorItem.registerIngameModels(map);
    }

    @SuppressWarnings("DataFlowIssue")
    @SubscribeEvent
    public static void onRenderGameOverlay(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        SPacketSpeakerAudio.tickTracked();
        if (titleRenderTimer >= 0) {
            GuiIngame gui = Minecraft.getMinecraft().ingameGUI;
            titleRenderTimer++;
            if (titleRenderTimer % TITLE_RENDER_LENGTH == 0) {
                int i = titleRenderTimer / TITLE_RENDER_LENGTH; // 0 doesn't happen
                if (i == 3) { // Two messages
                    titleRenderTimer = -1;
                    return;
                }
                // This is literally how you have to use this method. I'm sorry.
                gui.displayTitle(null, null, 20, 100, 30);
                gui.displayTitle(null, I18n.format("supersymmetry.subtitle." + i), 20, 100, 30);
                gui.displayTitle(I18n.format("supersymmetry.title." + i), null, 20, 100, 30);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void afterRenderSubtitles(RenderGameOverlayEvent.Pre event) {
        // Subtitles are the last thing to render before the titles, and it seems bad to
        // not let the subtitles render,
        // so this is the best place.

        if (event.getType() == RenderGameOverlayEvent.ElementType.SUBTITLES && titleRenderTimer >= 0) {
            // Render a black foreground. The alpha should stay at 255 until the first
            // title, at which it starts fading.
            // This is taken from Gui.java, with some cleanup.
            double left = 0, top = 0, right = event.getResolution().getScaledWidth(),
                    bottom = event.getResolution().getScaledHeight();
            double zLevel = 0; // Render above the hotbar items

            int topColor = 255;
            // Fade out the top color:
            if (titleRenderTimer > TITLE_RENDER_LENGTH * 5 / 2) {
                topColor -= (titleRenderTimer - TITLE_RENDER_LENGTH * 5 / 2) * 255 / TITLE_RENDER_LENGTH;
                if (topColor < 0)
                    topColor = 0;
            }
            int bottomColor = 255;
            // Fade out the bottom color:
            if (titleRenderTimer > TITLE_RENDER_LENGTH * 2) {
                bottomColor -= (titleRenderTimer - TITLE_RENDER_LENGTH * 2) * 255 / TITLE_RENDER_LENGTH;
                if (bottomColor < 0)
                    bottomColor = 0;
            }
            GlStateManager.disableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            GlStateManager.shadeModel(GL_SMOOTH);
            GlStateManager.disableDepth();
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder bufferbuilder = tessellator.getBuffer();
            bufferbuilder.begin(GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            bufferbuilder.pos(right, top, zLevel).color(0, 0, 0, topColor).endVertex();
            bufferbuilder.pos(left, top, zLevel).color(0, 0, 0, topColor).endVertex();
            bufferbuilder.pos(left, bottom, zLevel).color(0, 0, 0, bottomColor).endVertex();
            bufferbuilder.pos(right, bottom, zLevel).color(0, 0, 0, bottomColor).endVertex();
            tessellator.draw();
            GlStateManager.shadeModel(GL_FLAT);
            GlStateManager.disableBlend();
            GlStateManager.enableAlpha();
            GlStateManager.enableTexture2D();
            GlStateManager.enableDepth();
        }
    }

    @SubscribeEvent
    public static void onLivingEquipmentChangeEvent(LivingEquipmentChangeEvent event) {
        var livingBase = event.getEntityLiving();
        if (!(livingBase instanceof EntityPlayer))
            return;

        ItemStack from = event.getFrom(), into = event.getTo();

        if (from.isItemEqual(into))
            return;

        EntityEquipmentSlot slot = event.getSlot();
        changeSkinVisibility(from, slot, false);
        changeSkinVisibility(into, slot, true);
    }

    public static void changeSkinVisibility(ItemStack armor, EntityEquipmentSlot slot, boolean into) {
        if (armor.getItem() instanceof ArmorMetaItem<?> metaArmor) {
            var metaValueArmor = metaArmor.getItem(armor);
            // Using a Class#equals(Class) here to avoid counting in child classes
            // May be changed later
            if (metaValueArmor != null &&
                    metaValueArmor.getArmorLogic() instanceof AdvancedBreathingApparatus ||
                    metaValueArmor.getArmorLogic() instanceof SpaceSuit) {
                boolean visible = !into;
                // Is it a bit too cursed to access game settings for this?
                GameSettings settings = Minecraft.getMinecraft().gameSettings;
                switch (slot) {
                    case HEAD -> settings.setModelPartEnabled(EnumPlayerModelParts.HAT, visible);
                    case CHEST -> {
                        settings.setModelPartEnabled(EnumPlayerModelParts.CAPE, visible);
                        settings.setModelPartEnabled(EnumPlayerModelParts.JACKET, visible);
                        settings.setModelPartEnabled(EnumPlayerModelParts.LEFT_SLEEVE, visible);
                        settings.setModelPartEnabled(EnumPlayerModelParts.RIGHT_SLEEVE, visible);
                    }
                    case LEGS -> {
                        settings.setModelPartEnabled(EnumPlayerModelParts.LEFT_PANTS_LEG, visible);
                        settings.setModelPartEnabled(EnumPlayerModelParts.RIGHT_PANTS_LEG, visible);
                    }
                }
            }
        }
    }

    /*
     * TODO for space 2.0: fix atmosphere renderer
     *
     * @SubscribeEvent
     * public static void onWorldLoad(WorldEvent.Load event) {
     * World world = event.getWorld();
     * if (!world.isRemote) return;
     * if (world.provider.getDimension() == 0 && world.provider.getSkyRenderer() == null) {
     * world.provider.setSkyRenderer(CelestialObjects.RENDERER);
     * }
     * }
     */

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (Minecraft.getMinecraft().world == event.getWorld()) {
            RenderMaskManager.clearDisabled();
            ActiveFluidVisualHandler.clearAll();
            HumanoidAnimationState.clearAll();
            HumanoidLocomotionState.clearAll();
            HumanoidTextureEffectState.clearAll();
        }
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.KeyInputEvent event) {
        final Minecraft minecraft = FMLClientHandler.instance().getClient();
        final EntityPlayerSP player = minecraft.player;

        // Prevent control when a GUI is open
        if (Minecraft.getMinecraft().currentScreen != null)
            return;

        if (player.getRidingEntity() != null && player.getRidingEntity() instanceof EntityAbstractRocket lander) {
            if (Minecraft.getMinecraft().inGameHasFocus && player.equals(Minecraft.getMinecraft().player)) {
                if (!lander.isLaunched() && Keyboard.isKeyDown(Keyboard.KEY_SPACE)) {
                    GregTechAPI.networkHandler.sendToServer(new CPacketRocketLaunch(lander));
                }
            }
        }
    }

    @SubscribeEvent
    public static void afterModelsBake(ModelBakeEvent event) {
        if (!SusyConfig.enableMissingModelGen) {
            return;
        }
        try {
            MissingModelCreator.createModels(event);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
