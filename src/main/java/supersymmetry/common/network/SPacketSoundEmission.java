package supersymmetry.common.network;

import java.util.Objects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import gregtech.api.network.IClientExecutor;
import gregtech.api.network.IPacket;
import supersymmetry.client.audio.ClientSoundScheduler;

/**
 * A single coalesced sound emission sent from the server to nearby clients. The client resolves the
 * profile and atmosphere from {@link #profileId} and {@link #dimension}, then schedules playback
 * locally.
 */
public class SPacketSoundEmission implements IPacket, IClientExecutor {

    public int dimension;
    public ResourceLocation profileId;
    public double posX;
    public double posY;
    public double posZ;
    public double loudness;

    @SuppressWarnings("unused")
    public SPacketSoundEmission() {}

    public SPacketSoundEmission(int dimension, ResourceLocation profileId, double posX, double posY, double posZ,
                                double loudness) {
        this.dimension = dimension;
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.posX = posX;
        this.posY = posY;
        this.posZ = posZ;
        this.loudness = loudness;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void executeClient(NetHandlerPlayClient handler) {
        Minecraft.getMinecraft().addScheduledTask(() -> ClientSoundScheduler.receive(this));
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeInt(dimension);
        buf.writeResourceLocation(profileId);
        buf.writeDouble(posX);
        buf.writeDouble(posY);
        buf.writeDouble(posZ);
        buf.writeDouble(loudness);
    }

    @Override
    public void decode(PacketBuffer buf) {
        dimension = buf.readInt();
        profileId = buf.readResourceLocation();
        posX = buf.readDouble();
        posY = buf.readDouble();
        posZ = buf.readDouble();
        loudness = buf.readDouble();
    }
}
