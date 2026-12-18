package supersymmetry.client.audio;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A single near or far layer of a propagated sound. The source stays at the emission position and
 * the volume is chosen so that vanilla linear attenuation produces the gain computed by the
 * scheduler.
 */
@SideOnly(Side.CLIENT)
final class PropagatedSound extends PositionedSound {

    PropagatedSound(SoundEvent sound, SoundCategory category, double x, double y, double z, float volume) {
        super(sound, category);
        this.xPosF = (float) x;
        this.yPosF = (float) y;
        this.zPosF = (float) z;
        this.volume = volume;
        this.pitch = 1.0F;
        this.attenuationType = ISound.AttenuationType.LINEAR;
        this.repeat = false;
        this.repeatDelay = 0;
    }
}
