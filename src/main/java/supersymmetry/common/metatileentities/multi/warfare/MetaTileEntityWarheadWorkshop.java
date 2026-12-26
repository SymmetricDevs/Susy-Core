package supersymmetry.common.metatileentities.multi.warfare;

import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.ClickButtonWidget;
import gregtech.api.gui.widgets.SlotWidget;
import gregtech.api.gui.widgets.TextFieldWidget2;
import gregtech.api.items.itemhandlers.GTItemStackHandler;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.metatileentity.multiblock.RecipeMapMultiblockController;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.pattern.TraceabilityPredicate;
import gregtech.api.recipes.ingredients.GTRecipeInput;
import gregtech.api.recipes.ingredients.GTRecipeItemInput;
import gregtech.api.recipes.ingredients.GTRecipeOreInput;
import gregtech.api.terminal.gui.widgets.SelectorWidget;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.material.Material;
import gregtech.api.unification.ore.OrePrefix;
import gregtech.api.unification.stack.UnificationEntry;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.MetaBlocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import supersymmetry.api.metatileentity.multiblock.IWarheadAssembler;
import supersymmetry.api.recipes.SuSyRecipeMaps;
import supersymmetry.api.recipes.logic.WarheadWorkshopRecipeLogic;
import supersymmetry.api.warfare.payload.*;
import supersymmetry.client.renderer.textures.SusyTextures;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.mui.widget.HighlightedSlotWidget;
import supersymmetry.common.warfare.ammunition.ShellItemData;
import supersymmetry.common.warfare.ammunition.WarheadBlueprintData;
import supersymmetry.common.warfare.payload.AssembledPayload;
import supersymmetry.common.warfare.payload.PayloadDerivationEngine;
import supersymmetry.common.warfare.payload.SuSyPayloads;
import supersymmetry.common.warfare.payload.components.EmptySpaceComponentType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

import static supersymmetry.common.warfare.payload.SuSyPayloads.ARTILLERY_SHELL_50MM;

public class MetaTileEntityWarheadWorkshop extends RecipeMapMultiblockController implements IWarheadAssembler {

    private static final String NBT_DESIGN_INVENTORY = "DesignInventory";
    private static final String NBT_FUZE_INVENTORY = "FuzeInventory";
    private static final String NBT_BLUEPRINT_INVENTORY = "BlueprintInventory";
    private static final String NBT_CASING_INVENTORY = "CasingInventory";
    private static final String NBT_BLUEPRINT_STORAGE_INVENTORY = "BlueprintStorageInventory";
    private static final String NBT_ENVELOPE_TYPE = "SelectedEnvelopeType";
    private static final String NBT_ENVELOPE = "SelectedEnvelope";
    private static final String NBT_FUZE_VALUE = "FuzeValue";

    private int fuzeValue;
    private PayloadEnvelopeType selectedEnvelopeType;
    private PayloadEnvelope selectedEnvelope;
    /**
     * Live list backing the size selector. The selector keeps the list reference it was built
     * with, so this list is updated in place whenever the envelope type changes.
     */
    private final List<String> envelopeSizeNames = new ArrayList<>();
    protected GTItemStackHandler designInventory;
    protected GTItemStackHandler fuzeInventory;
    protected GTItemStackHandler blueprintInventory;
    protected GTItemStackHandler casingInventory;
    protected GTItemStackHandler blueprintStorageInventory;

    private int highlightIndex = 0;

    public MetaTileEntityWarheadWorkshop(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId, SuSyRecipeMaps.WARHEAD_WORKSHOP);
        this.fuzeValue = 0;
        this.selectedEnvelopeType = PayloadEnvelopeRegistry.getType(SuSyPayloads.ARTILLERY_SHELL_TYPE);
        this.selectedEnvelope = PayloadEnvelopeRegistry.get(ARTILLERY_SHELL_50MM);
        refreshEnvelopeSizeNames();
        this.designInventory = new ValidatedItemStackHandler(this, 5, 1,
                MetaTileEntityWarheadWorkshop::isPayloadComponentItem);
        this.fuzeInventory = new ValidatedItemStackHandler(this, 1, 1,
                MetaTileEntityWarheadWorkshop::isFuzeItem);
        this.blueprintInventory = new ValidatedItemStackHandler(this, 1, 1,
                MetaTileEntityWarheadWorkshop::isWarheadBlueprintItem);
        this.casingInventory = new ValidatedItemStackHandler(this, 1, 1,
                MetaTileEntityWarheadWorkshop::isCasingPlateItem);
        this.blueprintStorageInventory = new ValidatedItemStackHandler(this, 16, 1,
                MetaTileEntityWarheadWorkshop::isWarheadBlueprintItem);
        this.recipeMapWorkable = new WarheadWorkshopRecipeLogic(this);
    }

    @Override
    protected void updateFormedValid() {
        super.updateFormedValid();
    }

    //TODO: Proper structure
    @Override
    protected @NotNull BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("ICCCC", "ICECC", "ICCCC")
                .aisle("ICCCC", "ICCCO", "ICCCC")
                .aisle("ICCCC", "ICSCC", "ICCCC")
                .where('C', states(getCasingState()))
                .where('S', selfPredicate())
                .where('I', states(getCasingState()).or(inputAbility()))
                .where('O', states(getCasingState()).or(outputAbility()))
                .where('E', abilities(MultiblockAbility.INPUT_ENERGY))
                .build();
    }

    public TraceabilityPredicate inputAbility() {
        return autoAbilities(false, false).
                or(abilities(MultiblockAbility.IMPORT_ITEMS).setMaxGlobalLimited(9));
    }

    public TraceabilityPredicate outputAbility() {
        return autoAbilities(false, false).
                or(abilities(MultiblockAbility.EXPORT_ITEMS).setMaxGlobalLimited(1));
    }

    private static IBlockState getCasingState() {
        return MetaBlocks.METAL_CASING.getState(BlockMetalCasing.MetalCasingType.STEEL_SOLID);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return Textures.SOLID_STEEL_CASING;
    }

    @NonNull
    @Override
    protected ICubeRenderer getFrontOverlay() {
        return SusyTextures.AFS_OVERLAY;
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
    protected boolean canMachineConnectRedstone(EnumFacing side) {
        return side == this.getFrontFacing();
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
        ).setBackgroundTexture(GuiTextures.SLOT)
                .setTooltipText("susy.warhead_workshop.slot.fuze"));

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
        ).setBackgroundTexture(GuiTextures.SLOT)
                .setTooltipText("susy.warhead_workshop.slot.blueprint"));

        // Item slot for the casing plate template
        builder.widget(new SlotWidget(
                this.casingInventory,
                0,
                170, 90,
                true, true
        ).setBackgroundTexture(GuiTextures.SLOT)
                .setTooltipText("susy.warhead_workshop.slot.casing"));

        // Button to program the blueprint
        builder.widget(new ClickButtonWidget(
                158, 74, 10, 10,
                "",
                clickData -> makeBlueprint(clickData, entityPlayer)
        ).setTooltipText("susy.warhead_workshop.button.encode"));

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

    private void makeBlueprint(Widget.ClickData clickData, EntityPlayer player) {
        ItemStack blueprintStack = this.blueprintInventory.getStackInSlot(0);
        if (blueprintStack.isEmpty() || !isWarheadBlueprintItem(blueprintStack)) {
            sendStatus(player, "susy.warhead_workshop.blueprint.missing");
            return;
        }
        if (this.selectedEnvelope == null) {
            sendStatus(player, "susy.warhead_workshop.blueprint.missing_envelope");
            return;
        }

        AssembledPayload payload;
        try {
            payload = buildDesignPayload();
        } catch (IllegalArgumentException e) {
            sendStatus(player, "susy.warhead_workshop.blueprint.invalid_component", e.getMessage());
            return;
        }

        PayloadProfile profile = PayloadDerivationEngine.derive(payload);
        if (profile.hasErrors()) {
            String firstError = "";
            for (PayloadDiagnostic diagnostic : profile.getDiagnostics()) {
                if (diagnostic.isError()) {
                    firstError = diagnostic.getMessage();
                    break;
                }
            }
            sendStatus(player, "susy.warhead_workshop.blueprint.invalid_design", firstError);
            return;
        }

        Material casing = getCasingMaterial(this.casingInventory.getStackInSlot(0));
        if (casing == null) {
            sendStatus(player, "susy.warhead_workshop.blueprint.missing_casing");
            return;
        }
        try {
            ShellItemData.getCasingMassKilograms(this.selectedEnvelope, casing);
        } catch (IllegalStateException e) {
            sendStatus(player, "susy.warhead_workshop.blueprint.invalid_casing");
            return;
        }

        ItemStack fuze = this.fuzeInventory.getStackInSlot(0).copy();
        String blueprintName = this.selectedEnvelopeType.getName() + " " +
                this.selectedEnvelope.getName() + " Blueprint";
        WarheadBlueprintData.write(blueprintStack, blueprintName, payload, fuze, this.fuzeValue, casing);
        // Re-setting the stack makes the item handler notify listeners and marks the machine dirty.
        this.blueprintInventory.setStackInSlot(0, blueprintStack);

        if (clickData.isShiftClick) {
            moveBlueprintToStorage();
        }
        sendStatus(player, "susy.warhead_workshop.blueprint.created");
    }

    private AssembledPayload buildDesignPayload() {
        if (this.selectedEnvelope == null) {
            throw new IllegalArgumentException("No payload envelope is selected");
        }
        List<PayloadComponent> components = new ArrayList<>(this.designInventory.getSlots());
        for (int slot = 0; slot < this.designInventory.getSlots(); slot++) {
            ItemStack stack = this.designInventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                components.add(EmptySpaceComponentType.INSTANCE.create());
                continue;
            }
            PayloadComponent component;
            try {
                component = PayloadComponentTypeRegistry.createFromItemStack(stack);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Design slot " + (slot + 1) + " is not a valid component");
            }
            if (component == null) {
                throw new IllegalArgumentException("Design slot " + (slot + 1) + " is not a valid component");
            }
            components.add(component);
        }
        return new AssembledPayload(this.selectedEnvelope.getId(), components);
    }

    private void moveBlueprintToStorage() {
        ItemStack blueprintStack = this.blueprintInventory.getStackInSlot(0);
        if (blueprintStack.isEmpty()) {
            return;
        }
        for (int slot = 0; slot < this.blueprintStorageInventory.getSlots(); slot++) {
            if (this.blueprintStorageInventory.getStackInSlot(slot).isEmpty()) {
                this.blueprintStorageInventory.setStackInSlot(slot, blueprintStack);
                this.blueprintInventory.setStackInSlot(0, ItemStack.EMPTY);
                return;
            }
        }
    }

    private static @Nullable Material getCasingMaterial(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        UnificationEntry entry = OreDictUnifier.getUnificationEntry(stack);
        if (entry == null || entry.orePrefix != OrePrefix.plate || entry.material == null) {
            return null;
        }
        return entry.material;
    }

    private static boolean isPayloadComponentItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        try {
            return PayloadComponentTypeRegistry.createFromItemStack(stack) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean isFuzeItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return SuSyMetaItems.IMPACT_FUZE.getStackForm().isItemEqual(stack) ||
                SuSyMetaItems.DISTANCE_FUZE.getStackForm().isItemEqual(stack) ||
                SuSyMetaItems.ALTITUDE_FUZE.getStackForm().isItemEqual(stack) ||
                SuSyMetaItems.DELAYED_FUZE.getStackForm().isItemEqual(stack);
    }

    private static boolean isWarheadBlueprintItem(ItemStack stack) {
        return !stack.isEmpty() && SuSyMetaItems.WARHEAD_BLUEPRINT.getStackForm().isItemEqual(stack);
    }

    private static boolean isCasingPlateItem(ItemStack stack) {
        return getCasingMaterial(stack) != null;
    }

    private static void sendStatus(EntityPlayer player, String translationKey, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation(translationKey, args), true);
    }

    protected void addDesignSlotGroup(ModularUI.Builder builder, IItemHandlerModifiable itemHandler) {
        int itemsSlotsCount = itemHandler.getSlots();

        int startInputsX = 10;
        int startInputsY = 50;

        for (int i = 0; i < itemsSlotsCount; i++) {
            int x = startInputsX + 18 * i;
            addSlot(builder, x, startInputsY, i, itemHandler, "susy.warhead_workshop.slot.design", false);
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
                addSlot(builder, startInputsX + 18 * j, startInputsY + 18 * i, slot, itemHandler,
                        "susy.warhead_workshop.slot.blueprint_storage", true);
                slot++;
            }
        }
    }

    protected void addSlot(ModularUI.Builder builder, int x, int y, int slotIndex,
                           IItemHandlerModifiable itemHandler, String tooltip, boolean storageSlot) {
        SlotWidget widget;
        if (storageSlot) {
            widget = new HighlightedSlotWidget(itemHandler, slotIndex, x, y,
                    () -> getSelectedSlotIndex() == slotIndex);
        } else {
            widget = new SlotWidget(itemHandler, slotIndex, x, y, true, true)
                    .setBackgroundTexture(GuiTextures.SLOT);
        }
        if (tooltip != null) {
            widget.setTooltipText(tooltip);
        }
        builder.widget(widget);
    }

    private void setFuzeValue(String value, IntConsumer setter) {
        if (value.isEmpty()) {
            return;
        }
        try {
            setter.accept(Integer.parseInt(value));
        } catch (NumberFormatException ignored) {}
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setTag(NBT_DESIGN_INVENTORY, this.designInventory.serializeNBT());
        data.setTag(NBT_FUZE_INVENTORY, this.fuzeInventory.serializeNBT());
        data.setTag(NBT_BLUEPRINT_INVENTORY, this.blueprintInventory.serializeNBT());
        data.setTag(NBT_CASING_INVENTORY, this.casingInventory.serializeNBT());
        data.setTag(NBT_BLUEPRINT_STORAGE_INVENTORY, this.blueprintStorageInventory.serializeNBT());
        if (this.selectedEnvelopeType != null) {
            data.setString(NBT_ENVELOPE_TYPE, this.selectedEnvelopeType.getId().toString());
        }
        if (this.selectedEnvelope != null) {
            data.setString(NBT_ENVELOPE, this.selectedEnvelope.getId().toString());
        }
        data.setInteger(NBT_FUZE_VALUE, Math.max(0, this.fuzeValue));
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        if (data.hasKey(NBT_DESIGN_INVENTORY, Constants.NBT.TAG_COMPOUND)) {
            this.designInventory.deserializeNBT(data.getCompoundTag(NBT_DESIGN_INVENTORY));
        }
        if (data.hasKey(NBT_FUZE_INVENTORY, Constants.NBT.TAG_COMPOUND)) {
            this.fuzeInventory.deserializeNBT(data.getCompoundTag(NBT_FUZE_INVENTORY));
        }
        if (data.hasKey(NBT_BLUEPRINT_INVENTORY, Constants.NBT.TAG_COMPOUND)) {
            this.blueprintInventory.deserializeNBT(data.getCompoundTag(NBT_BLUEPRINT_INVENTORY));
        }
        if (data.hasKey(NBT_CASING_INVENTORY, Constants.NBT.TAG_COMPOUND)) {
            this.casingInventory.deserializeNBT(data.getCompoundTag(NBT_CASING_INVENTORY));
        }
        if (data.hasKey(NBT_BLUEPRINT_STORAGE_INVENTORY, Constants.NBT.TAG_COMPOUND)) {
            this.blueprintStorageInventory.deserializeNBT(data.getCompoundTag(NBT_BLUEPRINT_STORAGE_INVENTORY));
        }

        PayloadEnvelopeType storedType = null;
        if (data.hasKey(NBT_ENVELOPE_TYPE, Constants.NBT.TAG_STRING)) {
            storedType = parseEnvelopeType(data.getString(NBT_ENVELOPE_TYPE));
        }
        if (storedType != null) {
            this.selectedEnvelopeType = storedType;
        }

        PayloadEnvelope storedEnvelope = null;
        if (data.hasKey(NBT_ENVELOPE, Constants.NBT.TAG_STRING)) {
            storedEnvelope = parseEnvelope(data.getString(NBT_ENVELOPE));
        }
        if (storedEnvelope != null && storedEnvelope.getType() == this.selectedEnvelopeType) {
            this.selectedEnvelope = storedEnvelope;
        } else if (this.selectedEnvelopeType != null) {
            List<PayloadEnvelope> envelopes = PayloadEnvelopeRegistry.getEnvelopes(this.selectedEnvelopeType);
            this.selectedEnvelope = envelopes.isEmpty() ? null : envelopes.getFirst();
        } else {
            this.selectedEnvelope = null;
        }
        refreshEnvelopeSizeNames();
        this.fuzeValue = Math.max(0, data.getInteger(NBT_FUZE_VALUE));
    }

    @Override
    public void clearMachineInventory(NonNullList<ItemStack> itemBuffer) {
        super.clearMachineInventory(itemBuffer);
        clearInventory(itemBuffer, this.designInventory);
        clearInventory(itemBuffer, this.fuzeInventory);
        clearInventory(itemBuffer, this.blueprintInventory);
        clearInventory(itemBuffer, this.casingInventory);
        clearInventory(itemBuffer, this.blueprintStorageInventory);
    }

    private static @Nullable PayloadEnvelopeType parseEnvelopeType(String rawId) {
        if (rawId.isEmpty()) {
            return null;
        }
        try {
            return PayloadEnvelopeRegistry.getType(new ResourceLocation(rawId));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static @Nullable PayloadEnvelope parseEnvelope(String rawId) {
        if (rawId.isEmpty()) {
            return null;
        }
        try {
            return PayloadEnvelopeRegistry.get(new ResourceLocation(rawId));
        } catch (RuntimeException e) {
            return null;
        }
    }

    // Implemented as separate method to highlight in GUI
    @Override
    public int getSelectedSlotIndex() {
        int redstoneLevel = this.getInputRedstoneSignal(this.getFrontFacing(), false);
        this.highlightIndex = Math.max(0, Math.min(redstoneLevel, this.blueprintStorageInventory.getSlots() - 1));
        return this.highlightIndex;
    }

    private ItemStack getSelectedBlueprint() {
        return this.blueprintStorageInventory.getStackInSlot(getSelectedSlotIndex());
    }

    /**
     * Computes the cost of the items from the selected blueprint
     * @return List containing the inputs of the recipe
     */
    @Override
    public List<GTRecipeInput> getRecipeInputs() {
        try {
            Payload payload = WarheadBlueprintData.readPayload(getSelectedBlueprint());
            List<GTRecipeInput> inputs = new ArrayList<GTRecipeInput>();

            // First we add all the component ingredients and costs
            for (PayloadComponent component : payload.getComponents()) {
                ItemStack inputStack = component.getItemStack();
                if (inputStack.isEmpty()) continue;
                inputStack.setCount(component.getItemCost(payload.getEnvelope()));
                inputs.add(new GTRecipeItemInput(inputStack));
            }

            // Then the casing material cost
            inputs.add(new GTRecipeOreInput(
                    OrePrefix.plate,
                    WarheadBlueprintData.getCasingMaterial(getSelectedBlueprint()),
                    payload.getEnvelope().getCasingPlateCount()
            ));

            // If the selected blueprint has a fuze, we add it
            ItemStack fuze = WarheadBlueprintData.getFuze(getSelectedBlueprint());
            if (fuze != null) {
                inputs.add(new GTRecipeItemInput(fuze));
            }
            return inputs;
        } catch (IllegalArgumentException e) {
            return new ArrayList<GTRecipeInput>() {};
        }
    }

    @Override
    public ItemStack getOutput() {
        ItemStack blueprint = getSelectedBlueprint();
        Payload payload = WarheadBlueprintData.readPayload(blueprint);
        ItemStack out = payload.getEnvelope().getMetaitem().getStackForm();
        ShellItemData.write(out, payload, WarheadBlueprintData.getCasingMaterial(blueprint),
                WarheadBlueprintData.getFuze(blueprint), WarheadBlueprintData.getFuzeValue(blueprint));
        return out;
    }

    @Override
    public int getDuration() {
        return (int) Math.max(WarheadBlueprintData.readPayload(getSelectedBlueprint()).getEnvelope().getVolumeCubicMetres() * 200, 20);
    }

    @Override
    public boolean shouldLookForRecipe() {
        return !getSelectedBlueprint().isEmpty();
    }

    /**
     * Item handler for the workbench's internal template and storage slots. It accepts only the
     * items allowed by its predicate and limits each slot to a single template item. The handler
     * stays internal to the machine's GUI; it is not an automation import or export inventory.
     */
    protected static final class ValidatedItemStackHandler extends GTItemStackHandler {

        private final int slotLimit;
        private final Predicate<ItemStack> validator;

        ValidatedItemStackHandler(MetaTileEntity metaTileEntity, int slots, int slotLimit,
                                  Predicate<ItemStack> validator) {
            super(metaTileEntity, slots);
            this.slotLimit = slotLimit;
            this.validator = Objects.requireNonNull(validator, "Item stack validator must not be null");
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return !stack.isEmpty() && validator.test(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slotLimit;
        }

        @Override
        public int getStackLimit(int slot, @NotNull ItemStack stack) {
            return Math.min(slotLimit, super.getStackLimit(slot, stack));
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (!stack.isEmpty() && !validator.test(stack)) {
                return;
            }
            super.setStackInSlot(slot, stack);
        }
    }
}
