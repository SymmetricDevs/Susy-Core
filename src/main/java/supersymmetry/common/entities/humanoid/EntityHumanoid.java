package supersymmetry.common.entities.humanoid;

import net.minecraft.entity.EntityLiving;
import net.minecraft.world.World;

import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;

/**
 * Basic humanoid NPC entity.
 * <p>
 * This is meant to be used as a base class for fancy NPCs, or for development testing purposes.
 */
public class EntityHumanoid extends EntityLiving implements IAnimatable {

    /** Collision width of the humanoid in blocks. */
    private static final float WIDTH = 0.6F;

    /** Collision height of the humanoid in blocks. */
    private static final float HEIGHT = 1.8F;

    /** GeckoLib animation factory for this entity. */
    private final AnimationFactory factory = new AnimationFactory(this);

    /**
     * Creates a new humanoid entity.
     *
     * @param worldIn the world the entity belongs to
     */
    public EntityHumanoid(World worldIn) {
        super(worldIn);
        this.setSize(WIDTH, HEIGHT);
        this.enablePersistence();
    }

    /**
     * Registers GeckoLib animation controllers for this entity.
     *
     * @param animationData the GeckoLib animation data to register controllers on
     */
    @Override
    public void registerControllers(AnimationData animationData) {}

    /**
     * Returns the GeckoLib animation factory backing this entity.
     *
     * @return the animation factory
     */
    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
