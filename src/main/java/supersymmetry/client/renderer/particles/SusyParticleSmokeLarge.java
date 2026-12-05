package supersymmetry.client.renderer.particles;

import net.minecraft.client.particle.IParticleFactory;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleSmokeNormal;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.NotNull;

@SideOnly(Side.CLIENT)
public class SusyParticleSmokeLarge extends ParticleSmokeNormal {

    public SusyParticleSmokeLarge(World worldIn, double xCoordIn, double yCoordIn, double zCoordIn, double xSpeedIn,
                                  double ySpeedIn, double zSpeedIn) {
        super(worldIn, xCoordIn, yCoordIn, zCoordIn, xSpeedIn, ySpeedIn, zSpeedIn, 15.F);
    }

    public SusyParticleSmokeLarge(World worldIn, double xCoordIn, double yCoordIn, double zCoordIn, double xSpeedIn,
                                  double ySpeedIn, double zSpeedIn, float scale) {
        super(worldIn, xCoordIn, yCoordIn, zCoordIn, xSpeedIn, ySpeedIn, zSpeedIn, scale);
    }

    @SideOnly(Side.CLIENT)
    public static class Factory implements IParticleFactory {

        public Particle createParticle(int particleID, @NotNull World worldIn, double xCoordIn, double yCoordIn,
                                       double zCoordIn, double xSpeedIn, double ySpeedIn, double zSpeedIn,
                                       int @NotNull... parameters) {
            return new SusyParticleSmokeLarge(worldIn, xCoordIn, yCoordIn, zCoordIn, xSpeedIn, ySpeedIn, zSpeedIn);
        }
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        this.particleScale *= 1.02F;
        this.particleAlpha = 1 - ((float) this.particleAge / this.particleMaxAge);
    }
}
