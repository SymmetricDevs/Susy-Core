package supersymmetry.common.event;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.*;
import net.minecraft.world.World;

import supersymmetry.api.space.dimension.WorldProviderSpace;
import supersymmetry.common.world.PlanetoidHandler;
import supersymmetry.common.world.WorldProviderPlanet;

// My endless gratitude to the AdvancedRocketry team for the gravity code

public class GravityHandler {

    public static final float OTHER_OFFSET = 0.04f;

    /**
     * Offsets the gravity of entities that fall before they move, so that it can be corrected in advance. Living
     * entities, arrows and throwables move first, which would turn such an offset into actual movement, so mixins scale
     * their gravity directly instead. Elytra flight is left alone.
     */
    public static void applyGravity(Entity entity) {
        if (entity.hasNoGravity())
            return;
        if (entity instanceof EntityItem || isOtherEntity(entity)) {
            entity.motionY += OTHER_OFFSET * (1 - getGravityMultiplier(entity.world));
        }
    }

    public static boolean isOtherEntity(Entity entity) {
        return entity instanceof EntityBoat || entity instanceof EntityMinecart ||
                entity instanceof EntityFallingBlock || entity instanceof EntityTNTPrimed;
    }

    public static double getGravityMultiplier(World world) {
        if (world.provider instanceof WorldProviderPlanet) {
            return PlanetoidHandler.get(world.provider.getDimension()).gravity;
        }
        if (world.provider instanceof WorldProviderSpace space) {
            return space.getGravity();
        }
        return 1;
    }
}
