package supersymmetry.common.mui.widget;

import java.util.function.BooleanSupplier;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;

import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.widgets.SlotWidget;
import supersymmetry.api.gui.SusyGuiTextures;

public class HighlightedSlotWidget extends SlotWidget {

    private final BooleanSupplier highlightedSupplier;
    private boolean highlighted;

    public HighlightedSlotWidget(IItemHandlerModifiable itemHandler, int slotIndex, int x, int y,
                                 BooleanSupplier highlightedSupplier) {
        super(itemHandler, slotIndex, x, y, true, true);
        this.highlightedSupplier = highlightedSupplier;
        setBackgroundTexture(GuiTextures.SLOT);
    }

    @Override
    public void detectAndSendChanges() {
        boolean shouldHighlight = highlightedSupplier.getAsBoolean();
        if (shouldHighlight != highlighted) {
            highlighted = shouldHighlight;
            writeUpdateInfo(1, buf -> buf.writeBoolean(shouldHighlight));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        super.readUpdateInfo(id, buffer);
        if (id == 1) {
            highlighted = buffer.readBoolean();
            setBackgroundTexture(highlighted ? SusyGuiTextures.RED_SLOT : GuiTextures.SLOT);
        }
    }
}
