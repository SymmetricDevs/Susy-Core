package supersymmetry.common.network;

import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHand;

import gregtech.api.network.IPacket;
import gregtech.api.network.IServerExecutor;
import supersymmetry.common.guns.server.GunServerHandler;

public class CPacketGunInput implements IPacket, IServerExecutor {

    public static final int ZOOM_OUT = -1;
    public static final int ZOOM_NONE = 0;
    public static final int ZOOM_IN = 1;
    public static final int ZOOM_CYCLE = 2;

    private boolean trigger;
    private boolean aim;
    private boolean reload;
    private boolean cycleMode;
    private boolean unload;
    private boolean openAttachments;
    private EnumHand hand = EnumHand.MAIN_HAND;
    private int zoomDelta;
    private boolean fireUnderbarrel;

    public CPacketGunInput() {}

    public CPacketGunInput(boolean trigger, boolean aim, boolean reload, boolean cycleMode, boolean unload,
                           EnumHand hand, boolean openAttachments) {
        this(trigger, aim, reload, cycleMode, unload, hand, openAttachments, ZOOM_NONE, false);
    }

    public CPacketGunInput(boolean trigger, boolean aim, boolean reload, boolean cycleMode, boolean unload,
                           EnumHand hand, boolean openAttachments, int zoomDelta, boolean fireUnderbarrel) {
        this.trigger = trigger;
        this.aim = aim;
        this.reload = reload;
        this.cycleMode = cycleMode;
        this.unload = unload;
        this.hand = hand;
        this.openAttachments = openAttachments;
        this.zoomDelta = zoomDelta;
        this.fireUnderbarrel = fireUnderbarrel;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeBoolean(trigger);
        buf.writeBoolean(aim);
        buf.writeBoolean(reload);
        buf.writeBoolean(cycleMode);
        buf.writeBoolean(unload);
        buf.writeByte(hand.ordinal());
        buf.writeBoolean(openAttachments);
        buf.writeByte(zoomDelta);
        buf.writeBoolean(fireUnderbarrel);
    }

    @Override
    public void decode(PacketBuffer buf) {
        trigger = buf.readBoolean();
        aim = buf.readBoolean();
        reload = buf.readBoolean();
        cycleMode = buf.readBoolean();
        unload = buf.readBoolean();

        int handId = buf.readUnsignedByte();
        EnumHand[] hands = EnumHand.values();
        hand = handId < hands.length ? hands[handId] : EnumHand.MAIN_HAND;
        openAttachments = buf.readBoolean();
        zoomDelta = buf.readByte();
        fireUnderbarrel = buf.readBoolean();
    }

    @Override
    public void executeServer(NetHandlerPlayServer handler) {
        GunServerHandler.onInput(handler.player, trigger, aim, reload, cycleMode, unload, openAttachments, hand,
                zoomDelta, fireUnderbarrel);
    }
}
