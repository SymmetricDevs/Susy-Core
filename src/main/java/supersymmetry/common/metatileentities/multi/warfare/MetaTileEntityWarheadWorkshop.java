package supersymmetry.common.metatileentities.multi.warfare;

import gregtech.api.capability.impl.NotifiableItemStackHandler;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.ClickButtonWidget;
import gregtech.api.gui.widgets.SlotWidget;
import gregtech.api.gui.widgets.TextFieldWidget2;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.terminal.gui.widgets.SelectorWidget;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.MetaBlocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadEnvelopeRegistry;
import supersymmetry.api.warfare.payload.PayloadEnvelopeType;
import supersymmetry.common.warfare.payload.SuSyPayloads;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import static supersymmetry.common.warfare.payload.SuSyPayloads.ARTILLERY_SHELL_50MM;

public class MetaTileEntityWarheadWorkshop extends MultiblockWithDisplayBase {

    private int fuzeValue;
    private PayloadEnvelopeType selectedEnvelopeType;
    private PayloadEnvelope selectedEnvelope;
    /**
     * Live list backing the size selector. The selector keeps the list reference it was built
     * with, so this list is updated in place whenever the envelope type changes.
     */
    private final List<String> envelopeSizeNames = new ArrayList<>();
    protected NotifiableItemStackHandler designInventory;
    protected NotifiableItemStackHandler fuzeInventory;
    protected NotifiableItemStackHandler blueprintInventory;
    protected NotifiableItemStackHandler blueprintStorageInventory;

    public MetaTileEntityWarheadWorkshop(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
        this.fuzeValue = 0;
        this.selectedEnvelopeType = PayloadEnvelopeRegistry.getType(SuSyPayloads.ARTILLERY_SHELL_TYPE);
        this.selectedEnvelope = PayloadEnvelopeRegistry.get(ARTILLERY_SHELL_50MM);
        refreshEnvelopeSizeNames();
        this.designInventory = new NotifiableItemStackHandler(this, 5, this, false);
        this.fuzeInventory = new NotifiableItemStackHandler(this, 1, this, false);
        this.blueprintInventory = new NotifiableItemStackHandler(this, 1, this, false);
        this.blueprintStorageInventory = new NotifiableItemStackHandler(this, 16, this, false);
    }

    @Override
    protected void updateFormedValid() {

    }

    //TODO: Proper structure
    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("CCC", "CCC", "CCC")
                .aisle("CCC", "CCC", "CCC")
                .aisle("CSC", "CCC", "CCC")
                .where('C', states(getCasingState()))
                .where('S', selfPredicate())
                .build();
    }

    private static IBlockState getCasingState() {
        return MetaBlocks.METAL_CASING.getState(BlockMetalCasing.MetalCasingType.STEEL_SOLID);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return Textures.SOLID_STEEL_CASING;
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityWarheadWorkshop(metaTileEntityId);
    }

    @Override
    public boolean hasMaintenanceMechanics() {
        return false;
    }

    @Override
    protected ModularUI.Builder createUITemplate(EntityPlayer entityPlayer) {
        ModularUI.Builder builder = super.createUITemplate(entityPlayer);

        // Item slots for design
        addDesignSlotGroup(builder, this.designInventory);

        // Item slots for blueprint storage
        addBlueprintStorageGroup(builder, this.blueprintStorageInventory);

        // Item slot for fuze
        builder.widget(new SlotWidget(
                this.fuzeInventory,
                0,
                170, 50,
                true, true
        ).setBackgroundTexture(GuiTextures.SLOT));

        // Value slot for fuze
        builder.widget(new TextFieldWidget2(
                145, 55, 25, 18,
                () -> String.valueOf(fuzeValue),
                value -> setFuzeValue(value, v -> fuzeValue = v))
                .setAllowedChars(TextFieldWidget2.NATURAL_NUMS)
                .setMaxLength(3));

        // Item slot for blueprint programming
        builder.widget(new SlotWidget(
                this.blueprintInventory,
                0,
                170, 70,
                true, true
        ).setBackgroundTexture(GuiTextures.SLOT));

        // Button to program the blueprint
        builder.widget(new ClickButtonWidget(
                158, 74, 10, 10,
                "",
                this::makeBlueprint
        ).setTooltipText("Encode design on blueprint"));

        // Selector widgets are placed after buttons and slots so they stay on top of them in the UI.
        // Otherwise, it would be impossible to pick options that end up on top of slots.

        // Selector Widget for envelope type
        builder.widget(new SelectorWidget(
                10, 20, 100, 20,
                PayloadEnvelopeRegistry.getEnvelopeTypeNames(),
                0x555555,
                () -> this.selectedEnvelopeType == null ? "" : this.selectedEnvelopeType.getName(),
                true)
                .setOnChanged(value -> selectEnvelopeType(PayloadEnvelopeRegistry.getEnvelopeTypeByName(value))));

        // Selector Widget for the size. It is backed by the live envelopeSizeNames list, so its
        // options follow the currently selected envelope type instead of staying fixed.
        builder.widget(new SelectorWidget(
                120, 20, 60, 20,
                envelopeSizeNames,
                0x555555,
                () -> this.selectedEnvelope == null ? "" : this.selectedEnvelope.getName(),
                true)
                .setOnChanged(this::selectEnvelopeSize));

        return builder;
    }

    /**
     * Switches the selected envelope type and refreshes the size selector options. The first size
     * class of the new type is selected so the size selector always shows a valid value.
     */
    private void selectEnvelopeType(PayloadEnvelopeType type) {
        if (type == null || type == this.selectedEnvelopeType) {
            return;
        }
        this.selectedEnvelopeType = type;
        List<PayloadEnvelope> envelopes = PayloadEnvelopeRegistry.getEnvelopes(type);
        this.selectedEnvelope = envelopes.isEmpty() ? null : envelopes.getFirst();
        refreshEnvelopeSizeNames();
    }

    private void selectEnvelopeSize(String name) {
        if (selectedEnvelopeType == null) {
            return;
        }
        PayloadEnvelope envelope = PayloadEnvelopeRegistry.getEnvelopeByName(selectedEnvelopeType, name);
        if (envelope != null) {
            this.selectedEnvelope = envelope;
        }
    }

    private void refreshEnvelopeSizeNames() {
        envelopeSizeNames.clear();
        if (selectedEnvelopeType != null) {
            envelopeSizeNames.addAll(PayloadEnvelopeRegistry.getEnvelopeNames(selectedEnvelopeType));
        }
    }

    private void makeBlueprint(Widget.ClickData clickData) {
        if (clickData.isShiftClick) {
            // Encode on blueprint and move to blueprint storage if space is available
        } else {
            // Encode on blueprint but leave it in the slot
        }
    }

    protected void addDesignSlotGroup(ModularUI.Builder builder, IItemHandlerModifiable itemHandler) {
        int itemsSlotsCount = itemHandler.getSlots();

        int startInputsX = 10;
        int startInputsY = 50;

        for (int i = 0; i < itemsSlotsCount; i++) {
            int x = startInputsX + 18 * i;
            addSlot(builder, x, startInputsY, i, itemHandler);
        }
    }

    protected void addBlueprintStorageGroup(ModularUI.Builder builder, IItemHandlerModifiable itemHandler) {
        int slotsPerRow = 8;
        int nColumns = 2;

        int startInputsX = 10;
        int startInputsY = 80;

        int slot = 0;

        for (int i = 0; i < nColumns; i++) {
            for (int j = 0; j < slotsPerRow; j++) {
                addSlot(builder, startInputsX + 18 * j, startInputsY + 18 * i, slot, itemHandler);
                slot++;
            }
        }
    }

    protected void addSlot(ModularUI.Builder builder, int x, int y, int slotIndex, IItemHandlerModifiable itemHandler) {
            builder.widget(new SlotWidget(itemHandler, slotIndex, x, y, true, true).setBackgroundTexture(GuiTextures.SLOT));
    }

    private void setFuzeValue(String value, IntConsumer setter) {
        if (value.isEmpty()) {
            return;
        }
        try {
            setter.accept(Integer.parseInt(value));
        } catch (NumberFormatException ignored) {}
    }
}
