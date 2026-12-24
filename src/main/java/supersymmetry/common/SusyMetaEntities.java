package supersymmetry.common;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import supersymmetry.SuSyValues;
import supersymmetry.Supersymmetry;
import supersymmetry.client.renderer.handler.LanderRenderer;
import supersymmetry.client.renderer.handler.entity.DroneRenderer;
import supersymmetry.client.renderer.handler.entity.DropPodRenderer;
import supersymmetry.client.renderer.handler.entity.HumanoidRenderer;
import supersymmetry.client.renderer.handler.entity.KirovRenderer;
import supersymmetry.client.renderer.handler.entity.SusyOBJRenderer;
import supersymmetry.common.entities.*;
import supersymmetry.common.entities.humanoid.EntityHumanoid;

public class SusyMetaEntities {

    public static void init() {
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "drop_pod"), EntityDropPod.class,
                "Drop Pod", 1, Supersymmetry.instance, 64, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "drone"), EntityDrone.class, "Drone",
                2, Supersymmetry.instance, 64, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "rocket_basic"),
                EntitySoyuzBasic.class, "Rocket", 3, Supersymmetry.instance, 768, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "lander"), EntityLander.class,
                "Lander", 4, Supersymmetry.instance, 64, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "explosion"), EntityExplosion.class,
                "Explosion", 5, Supersymmetry.instance, 64, 3, false);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "rocket_lunar"),
                EntityLunarRocket.class, "Lunar Rocket", 6, Supersymmetry.instance, 768, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "earth_landing_system"),
                EntityEarthLandingSystem.class, "Earth Landing System", 7, Supersymmetry.instance, 64, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "kirov_airship"), EntityKirov.class,
                "Kirov Airship", 8, Supersymmetry.instance, 64, 3, true);
        EntityRegistry.registerModEntity(new ResourceLocation(Supersymmetry.MODID, "humanoid"), EntityHumanoid.class,
                "Humanoid", 9, Supersymmetry.instance, 64, 3, true);
    }

    @SideOnly(Side.CLIENT)
    public static void initRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(EntityDropPod.class, DropPodRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityLander.class, LanderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityDrone.class, DroneRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntitySoyuzBasic.class,
                manager -> new SusyOBJRenderer<>(manager, SuSyValues.modelRocket));
        RenderingRegistry.registerEntityRenderingHandler(EntityLunarRocket.class,
                manager -> new SusyOBJRenderer<>(manager, SuSyValues.modelLunarRocket));
        RenderingRegistry.registerEntityRenderingHandler(EntityEarthLandingSystem.class,
                manager -> new SusyOBJRenderer<>(manager, SuSyValues.modelEarthLandingSystem));
        RenderingRegistry.registerEntityRenderingHandler(EntityKirov.class, KirovRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityHumanoid.class, HumanoidRenderer::new);
    }
}
