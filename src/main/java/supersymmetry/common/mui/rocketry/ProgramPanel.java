package supersymmetry.common.mui.rocketry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;

import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;

import supersymmetry.api.space.Planetoid;
import supersymmetry.api.space.dimension.WorldProviderSpace;
import supersymmetry.common.mui.rocketry.ProgramSyncHandler.Edit;
import supersymmetry.common.rocketry.spacecraft.ActionSetting;
import supersymmetry.common.rocketry.spacecraft.CargoFilter;
import supersymmetry.common.rocketry.spacecraft.ProgramStep;
import supersymmetry.common.rocketry.spacecraft.SpacecraftInstrument;
import supersymmetry.common.rocketry.spacecraft.SpacecraftProgram;

/**
 * The editor for a {@link SpacecraftProgram}, with the list of steps on the left and the selected step on the right.
 * This is the same for the rocket configurer and for spacecraft in flight.
 */
public final class ProgramPanel {

    private static final int WIDTH = 276;
    private static final int HEIGHT = 246;
    private static final int LIST_WIDTH = 140;
    private static final int EDITOR_X = 154;
    private static final int EDITOR_WIDTH = 115;
    private static final int TOP = 26;
    private static final int LINE = 16;

    private final ProgramSyncHandler handler;
    private final PanelSyncManager syncManager;
    /** Only used on the client. */
    private int selected = 0;

    private ProgramPanel(ProgramSyncHandler handler, PanelSyncManager syncManager) {
        this.handler = handler;
        this.syncManager = syncManager;
    }

    /**
     * @param target
     *               null on the client
     * @param flying
     *               whether the program is running right now, which adds the controls for that
     */
    public static ModularPanel build(String name, PanelSyncManager syncManager,
                                     ProgramSyncHandler.@Nullable Target target, boolean flying) {
        ProgramSyncHandler handler = new ProgramSyncHandler(target);
        syncManager.syncValue("program", handler);
        ModularPanel panel = ModularPanel.defaultPanel(name, WIDTH, HEIGHT);
        new ProgramPanel(handler, syncManager).addWidgets(panel, flying);
        return panel.child(SlotGroupWidget.playerInventory(true));
    }

    private void addWidgets(ModularPanel panel, boolean flying) {
        ListWidget<IWidget, ?> list = new ListWidget<>();
        list.pos(7, TOP).size(LIST_WIDTH, 98);
        for (int i = 0; i < SpacecraftProgram.MAX_STEPS; i++) {
            list.child(stepRow(i));
        }
        panel.child(list);

        int buttonY = TOP + 101;
        String[] listButtons = { "add", "up", "down", "remove" };
        for (int i = 0; i < listButtons.length; i++) {
            String button = listButtons[i];
            panel.child(button(() -> translate("button." + button), forward -> editList(button))
                    .pos(7 + i * 35, buttonY).size(34, 14));
        }

        if (flying) {
            addFlightControls(panel, buttonY + LINE);
        }
        addStepEditor(panel);
    }

    private void addFlightControls(ModularPanel panel, int y) {
        panel.child(button(() -> translate(getProgram().isPaused() ? "button.resume" : "button.pause"),
                forward -> this.handler.edit(getProgram().isPaused() ? Edit.RESUME : Edit.PAUSE, 0, null))
                .pos(7, y).size(34, 14));
        panel.child(button(() -> translate("button.skip"), forward -> this.handler.edit(Edit.SKIP, 0, null))
                .pos(42, y).size(34, 14)
                .tooltip(tooltip -> tooltip.addLine(IKey.lang("susy.spacecraft.gui.skip_info"))));
        panel.child(button(() -> translate("button.clear"), forward -> this.handler.edit(Edit.CLEAR, 0, null))
                .pos(77, y).size(34, 14));
        panel.child(button(() -> translate("button.run"), forward -> {
            if (getStep() != null) {
                this.handler.edit(Edit.RUN, 0, getStep());
            }
        }).pos(112, y).size(34, 14).setEnabledIf(w -> isStep(ProgramStep.Type.ACTION))
                .tooltip(tooltip -> tooltip.addLine(IKey.lang("susy.spacecraft.gui.run_info"))));
        panel.child(IKey.dynamic(() -> format(this.handler.getStatus())).alignment(Alignment.TopLeft).scale(0.75F)
                .asWidget().pos(7, 5).size(WIDTH - 14, 20));
    }

    private ButtonWidget<?> stepRow(int index) {
        return button(() -> getRowText(index), forward -> this.selected = index)
                .size(LIST_WIDTH - 6, 14)
                .setEnabledIf(w -> index < getProgram().getSteps().size())
                .tooltipDynamic(tooltip -> {
                    if (index < getProgram().getSteps().size()) {
                        tooltip.addLine(IKey.str(format(getProgram().getSteps().get(index)
                                .describe(this.handler.getInstruments()))));
                        ITextComponent problem = getProblem(index);
                        if (problem != null) {
                            tooltip.addLine(IKey.str(TextFormatting.RED + format(problem)));
                        }
                    }
                }).tooltipAutoUpdate(true);
    }

    private @Nullable ITextComponent getProblem(int index) {
        return index == getProgram().getCurrent() && getProgram().getFault() != null ? getProgram().getFault() :
                this.handler.getProblems().get(index);
    }

    private String getRowText(int index) {
        SpacecraftProgram program = getProgram();
        if (index >= program.getSteps().size()) {
            return "";
        }
        String text = (index + 1) + ". " + format(program.getSteps().get(index).describe(
                this.handler.getInstruments()));
        if (index == program.getCurrent()) {
            text = "> " + text;
        }
        text = Minecraft.getMinecraft().fontRenderer.trimStringToWidth(text, LIST_WIDTH - 12);
        TextFormatting color = getProblem(index) != null ? TextFormatting.RED :
                index < program.getCurrent() ? TextFormatting.GRAY :
                        index == this.selected ? TextFormatting.YELLOW : TextFormatting.WHITE;
        return color + text;
    }

    private void editList(String button) {
        int size = getProgram().getSteps().size();
        switch (button) {
            case "add" -> {
                // After the selected step if that is still possible
                int index = Math.max(getProgram().getCurrent(), Math.min(this.selected + 1, size));
                if (size < SpacecraftProgram.MAX_STEPS) {
                    this.handler.edit(Edit.INSERT, index, ProgramStep.create(ProgramStep.Type.WAIT_TIME));
                    this.selected = index;
                }
            }
            case "up" -> {
                if (getStep() != null && getProgram().canEdit(this.selected - 1)) {
                    this.handler.edit(Edit.SWAP_WITH_NEXT, this.selected - 1, null);
                    this.selected--;
                }
            }
            case "down" -> {
                if (getStep() != null && getProgram().canEdit(this.selected + 1)) {
                    this.handler.edit(Edit.SWAP_WITH_NEXT, this.selected, null);
                    this.selected++;
                }
            }
            case "remove" -> {
                if (getStep() != null) {
                    this.handler.edit(Edit.REMOVE, this.selected, null);
                    this.selected = Math.max(0, Math.min(this.selected, size - 2));
                }
            }
            default -> {}
        }
    }

    private void addStepEditor(ModularPanel panel) {
        panel.child(editorButton(0, () -> translate("type." + getStep().getType().name().toLowerCase(Locale.ROOT)),
                forward -> changeStep(step -> withDefaults(
                        ProgramStep.create(cycle(List.of(ProgramStep.Type.values()), step.getType(), forward)))))
                .setEnabledIf(w -> getStep() != null));

        // The instrument, which steps that wait for one need as well
        panel.child(editorButton(1,
                () -> format(SpacecraftInstrument.getDisplayName(this.handler.getInstruments(),
                        getStep().getInstrument())),
                forward -> changeStep(step -> {
                    int count = this.handler.getInstruments().size();
                    if (count == 0) {
                        return step;
                    }
                    ProgramStep changed = step
                            .withInstrument(Math.floorMod(step.getInstrument() + (forward ? 1 : -1), count));
                    return changed.getType() == ProgramStep.Type.ACTION ? withFirstAction(changed) : changed;
                })).setEnabledIf(
                        w -> isStep(ProgramStep.Type.ACTION) || isStep(ProgramStep.Type.WAIT_INSTRUMENT)));
        panel.child(editorButton(2,
                () -> format(new TextComponentTranslation(
                        "susy.spacecraft.action." + getStep().getAction())),
                forward -> changeStep(step -> {
                    SpacecraftInstrument instrument = getInstrument(step);
                    return instrument == null ? step :
                            step.withAction(cycle(instrument.getCommands(), step.getAction(), forward));
                })).setEnabledIf(w -> isStep(ProgramStep.Type.ACTION)));

        panel.child(editorButton(1, () -> format(ProgramStep.getBodyName(getStep().getDestination())),
                forward -> changeStep(step -> step
                        .withDestination(cycle(getDestinations(), step.getDestination(), forward))))
                .setEnabledIf(w -> isStep(ProgramStep.Type.TRAVEL)));

        addNumber(panel, 1, EDITOR_X, EDITOR_WIDTH, "seconds", 0, 1_000_000, () -> isStep(ProgramStep.Type.WAIT_TIME),
                ProgramStep::getSeconds, ProgramStep::withSeconds);
        addNumber(panel, 1, EDITOR_X, EDITOR_WIDTH, "percent", 0, 100, () -> isStep(ProgramStep.Type.WAIT_CHARGE),
                ProgramStep::getPercent, ProgramStep::withPercent);

        int half = EDITOR_WIDTH / 2;
        addNumber(panel, 3, EDITOR_X, half, "landing_x", -29_999_000, 29_999_000,
                () -> hasSetting(ActionSetting.LANDING_X), step -> (Integer) step.getSetting(ActionSetting.LANDING_X),
                (step, value) -> step.withSetting(ActionSetting.LANDING_X, value));
        addNumber(panel, 3, EDITOR_X + half + 1, half, "landing_z", -29_999_000, 29_999_000,
                () -> hasSetting(ActionSetting.LANDING_Z), step -> (Integer) step.getSetting(ActionSetting.LANDING_Z),
                (step, value) -> step.withSetting(ActionSetting.LANDING_Z, value));

        addCargoFilter(panel);
    }

    /**
     * GregTech only has these controls for its own older kind of GUI.
     */
    private void addCargoFilter(ModularPanel panel) {
        panel.child(editorButton(4, () -> translate("filter." + getFilter().getKind().name().toLowerCase(Locale.ROOT)),
                forward -> setFilter(CargoFilter
                        .create(cycle(List.of(CargoFilter.Kind.values()), getFilter().getKind(), forward))))
                .setEnabledIf(w -> hasSetting(ActionSetting.CARGO)));

        int y = TOP + 5 * LINE;
        for (int i = 0; i < 9; i++) {
            int slot = i;
            ButtonWidget<?> button = new ButtonWidget<>();
            panel.child(button.pos(EDITOR_X + 18 * (i % 3), y + 18 * (i / 3)).size(18)
                    .background(GuiTextures.SLOT_ITEM).hoverBackground(GuiTextures.SLOT_ITEM)
                    .overlay(new DynamicDrawable(
                            () -> new ItemDrawable(getFilter().getItem(slot)).asIcon().size(16)))
                    .onMousePressed(mouse -> {
                        setFilter(getFilter().withItem(slot, this.syncManager.getPlayer().inventory.getItemStack()));
                        return true;
                    }).setEnabledIf(w -> isFilter(CargoFilter.Kind.ITEMS))
                    .tooltipDynamic(tooltip -> {
                        ItemStack stack = getFilter().getItem(slot);
                        tooltip.addLine(stack.isEmpty() ? IKey.lang("susy.spacecraft.gui.filter_slot") :
                                IKey.str(stack.getDisplayName()));
                    }).tooltipAutoUpdate(true));
        }
        int toggleX = EDITOR_X + 57;
        addFilterToggle(panel, toggleX, y, "IgnoreDamage", "ignore_damage", CargoFilter.Kind.ITEMS);
        addFilterToggle(panel, toggleX, y + LINE, "IgnoreNBT", "ignore_nbt", CargoFilter.Kind.ITEMS);

        TextFieldWidget expression = new StepTextField(
                () -> getFilter().getSettings().getString("OreDictionaryFilter"),
                (step, text) -> withFilter(step,
                        filter -> filter.withSettings(tag -> tag.setString("OreDictionaryFilter", text))));
        panel.child(expression.setMaxLength(64).pos(EDITOR_X, y).size(EDITOR_WIDTH, 14)
                .setEnabledIf(w -> isFilter(CargoFilter.Kind.ORE_DICTIONARY)));
        addFilterToggle(panel, EDITOR_X, y + LINE, "caseSensitive", "case_sensitive",
                CargoFilter.Kind.ORE_DICTIONARY);
        addFilterToggle(panel, toggleX, y + LINE, "matchAll", "match_all", CargoFilter.Kind.ORE_DICTIONARY);

        panel.child(button(() -> translate(getFilter().isBlacklist() ? "filter.blacklist" : "filter.whitelist"),
                forward -> setFilter(getFilter().withBlacklist(!getFilter().isBlacklist())))
                .pos(toggleX, y + 2 * LINE).size(58, 14)
                .setEnabledIf(w -> hasSetting(ActionSetting.CARGO) &&
                        getFilter().getKind() != CargoFilter.Kind.EVERYTHING));
    }

    /**
     * @param key
     *            in the settings of the filter
     */
    private void addFilterToggle(ModularPanel panel, int x, int y, String key, String name, CargoFilter.Kind kind) {
        panel.child(button(
                () -> (getFilter().getSettings().getBoolean(key) ? TextFormatting.GREEN : TextFormatting.GRAY) +
                        translate("filter." + name),
                forward -> setFilter(
                        getFilter().withSettings(tag -> tag.setBoolean(key, !tag.getBoolean(key)))))
                .pos(x, y).size(kind == CargoFilter.Kind.ITEMS ? 58 : 56, 14)
                .setEnabledIf(w -> isFilter(kind))
                .tooltip(tooltip -> tooltip
                        .addLine(IKey.lang("susy.spacecraft.gui.filter." + name + ".tooltip"))));
    }

    @FunctionalInterface
    private interface StepChange<T> {

        ProgramStep apply(ProgramStep step, T value);
    }

    private void addNumber(ModularPanel panel, int line, int x, int width, String name, int min, int max,
                           BooleanSupplier enabled, ToIntFunction<ProgramStep> getter,
                           StepChange<Integer> setter) {
        TextFieldWidget field = new StepTextField(
                () -> getStep() == null ? "" : String.valueOf(getter.applyAsInt(getStep())), (step, text) -> {
                    try {
                        return setter.apply(step, Math.max(min, Math.min(max, Integer.parseInt(text))));
                    } catch (NumberFormatException e) {
                        return step;
                    }
                });
        panel.child(field.setNumbers(min, max).pos(x, TOP + line * LINE).size(width, 14)
                .setEnabledIf(w -> enabled.getAsBoolean())
                .tooltipStatic(tooltip -> tooltip.addLine(IKey.lang("susy.spacecraft.gui." + name))));
    }

    /**
     * Text fields only store their text once they lose focus, which might be because another step was selected. So this
     * remembers which step it belongs to.
     */
    private final class StepTextField extends TextFieldWidget {

        private int editedStep = -1;

        private StepTextField(Supplier<String> getter, StepChange<String> setter) {
            value(new StringValue.Dynamic(() -> {
                String text = getStep() == null ? "" : getter.get();
                return text == null ? "" : text;
            }, text -> {
                if (this.editedStep == ProgramPanel.this.selected && !text.equals(getter.get())) {
                    changeStep(step -> setter.apply(step, text));
                }
            }));
        }

        @Override
        public void onFocus(ModularGuiContext context) {
            super.onFocus(context);
            this.editedStep = ProgramPanel.this.selected;
        }
    }

    private ButtonWidget<?> editorButton(int line, Supplier<String> text, Consumer<Boolean> action) {
        return button(() -> getStep() == null ? "" : text.get(), forward -> {
            if (getStep() != null) {
                action.accept(forward);
            }
        }).pos(EDITOR_X, TOP + line * LINE).size(EDITOR_WIDTH, 14);
    }

    /**
     * @param action
     *               called with whether this was not a right click
     */
    private static ButtonWidget<?> button(Supplier<String> text, Consumer<Boolean> action) {
        ButtonWidget<?> button = new ButtonWidget<>();
        button.overlay(IKey.dynamic(text::get).scale(0.75F));
        button.onMousePressed(mouse -> {
            // Stores what was typed before anything else changes
            button.getContext().removeFocus();
            action.accept(mouse != 1);
            return true;
        });
        return button;
    }

    private SpacecraftProgram getProgram() {
        return this.handler.getProgram();
    }

    /**
     * @return the selected step, or null if it cannot be edited
     */
    private @Nullable ProgramStep getStep() {
        return getProgram().canEdit(this.selected) ? getProgram().getSteps().get(this.selected) : null;
    }

    private boolean isStep(ProgramStep.Type type) {
        return getStep() != null && getStep().getType() == type;
    }

    private void changeStep(UnaryOperator<ProgramStep> change) {
        if (getStep() != null) {
            this.handler.edit(Edit.SET, this.selected, change.apply(getStep()));
        }
    }

    private @Nullable SpacecraftInstrument getInstrument(ProgramStep step) {
        List<String> names = this.handler.getInstruments();
        return step.getInstrument() < 0 || step.getInstrument() >= names.size() ? null :
                SpacecraftInstrument.create(names.get(step.getInstrument()));
    }

    private ProgramStep withDefaults(ProgramStep step) {
        return switch (step.getType()) {
            case ACTION -> withFirstAction(step);
            case TRAVEL -> getDestinations().isEmpty() ? step : step.withDestination(getDestinations().get(0));
            default -> step;
        };
    }

    /**
     * Prefers what is special about the instrument, rather than turning it on or off.
     */
    private ProgramStep withFirstAction(ProgramStep step) {
        SpacecraftInstrument instrument = getInstrument(step);
        if (instrument == null) {
            return step;
        }
        String action = instrument.getCommands().stream()
                .filter(name -> instrument.getActions().get(name).kind() == SpacecraftInstrument.ActionKind.SINGLE_USE)
                .findFirst().orElse("enable");
        ProgramStep changed = ProgramStep.action(step.getInstrument(), action);
        for (ActionSetting setting : instrument.getActions().get(action).settings()) {
            changed = changed.withSetting(setting, step.getSetting(setting));
        }
        return changed;
    }

    private boolean hasSetting(ActionSetting setting) {
        if (!isStep(ProgramStep.Type.ACTION)) {
            return false;
        }
        SpacecraftInstrument instrument = getInstrument(getStep());
        SpacecraftInstrument.Action action = instrument == null ? null :
                instrument.getActions().get(getStep().getAction());
        return action != null && action.settings().contains(setting);
    }

    private CargoFilter getFilter() {
        return getStep() == null ? CargoFilter.EVERYTHING : (CargoFilter) getStep().getSetting(ActionSetting.CARGO);
    }

    private boolean isFilter(CargoFilter.Kind kind) {
        return hasSetting(ActionSetting.CARGO) && getFilter().getKind() == kind;
    }

    private void setFilter(CargoFilter filter) {
        changeStep(step -> step.withSetting(ActionSetting.CARGO, filter));
    }

    private static ProgramStep withFilter(ProgramStep step, UnaryOperator<CargoFilter> change) {
        return step.withSetting(ActionSetting.CARGO,
                change.apply((CargoFilter) step.getSetting(ActionSetting.CARGO)));
    }

    private static List<Integer> getDestinations() {
        List<Integer> destinations = new ArrayList<>();
        for (int dimension : Planetoid.PLANETOIDS.values()) {
            if (WorldProviderSpace.getOrbitDimension(dimension) != null) {
                destinations.add(dimension);
            }
        }
        destinations.sort(null);
        return destinations;
    }

    private static <T> T cycle(List<T> values, T current, boolean forward) {
        if (values.isEmpty()) {
            return current;
        }
        int index = values.indexOf(current);
        return values.get(index < 0 ? 0 : Math.floorMod(index + (forward ? 1 : -1), values.size()));
    }

    private static String translate(String key) {
        return I18n.format("susy.spacecraft.gui." + key);
    }

    private static String format(@Nullable ITextComponent text) {
        return text == null ? "" : text.getFormattedText();
    }
}
