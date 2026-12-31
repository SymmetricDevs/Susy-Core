package supersymmetry.common.mui.widget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;

import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.Rectangle;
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
import supersymmetry.common.mui.widget.ProgramSyncHandler.Edit;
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
    private static final int INDEX_WIDTH = 32;
    static final float TEXT_SCALE = 0.75F;

    /** From the most to the least useful one in programs. All others come after these. */
    private static final List<String> INSTRUMENT_ORDER = List.of("arm", "lander", "lander_one_way",
            "earth_landing_system", "sensors", "camera", "collector", "solar_panel", "fuel_cell", "nuclear_reactor",
            "main_engine", "chemical_thruster", "battery", "fuel_tank", "oxidizer_tank");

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
        int dividerY = flying ? TOP - 2 : 5;
        int dividerX = (7 + LIST_WIDTH + EDITOR_X) / 2 - 1;
        panel.child(new Rectangle().color(0xFF7F7F7F).asWidget().pos(dividerX, dividerY).size(1, 159 - dividerY));
        panel.child(new Rectangle().color(0xFFFFFFFF).asWidget().pos(dividerX + 1, dividerY).size(1, 159 - dividerY));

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
            panel.child(button(() -> translate("button." + button), () -> editList(button))
                    .pos(7 + i * 35, buttonY).size(34, 14));
        }

        if (flying) {
            addFlightControls(panel, buttonY + LINE);
        }
        addStepEditor(panel);
    }

    private void addFlightControls(ModularPanel panel, int y) {
        panel.child(button(() -> translate(getProgram().isPaused() ? "button.resume" : "button.pause"),
                () -> this.handler.edit(getProgram().isPaused() ? Edit.RESUME : Edit.PAUSE, 0, null))
                .pos(7, y).size(34, 14));
        // Confirming is nothing but skipping the step that waits for it
        panel.child(button(() -> translate(needsConfirmation() ? "button.confirm" : "button.skip"),
                () -> this.handler.edit(Edit.SKIP, 0, null))
                .pos(42, y).size(34, 14)
                .tooltipDynamic(tooltip -> tooltip
                        .addLine(IKey.str(translate(needsConfirmation() ? "confirm_info" : "skip_info"))))
                .tooltipAutoUpdate(true));
        panel.child(button(() -> translate("button.clear"), () -> this.handler.edit(Edit.CLEAR, 0, null))
                .pos(77, y).size(34, 14));
        panel.child(button(() -> translate("button.run"), () -> {
            if (getStep() != null) {
                this.handler.edit(Edit.RUN, 0, getStep());
            }
        }).pos(112, y).size(34, 14).setEnabledIf(w -> isStep(ProgramStep.Type.ACTION))
                .tooltip(tooltip -> tooltip.addLine(IKey.lang("susy.spacecraft.gui.run_info"))));
        panel.child(IKey.dynamic(() -> format(this.handler.getStatus())).alignment(Alignment.TopLeft).scale(TEXT_SCALE)
                .asWidget().pos(7, 5).size(WIDTH - 14, 20));
    }

    private boolean needsConfirmation() {
        SpacecraftProgram program = getProgram();
        return !program.isFinished() &&
                program.getSteps().get(program.getCurrent()).getType() == ProgramStep.Type.WAIT_CONFIRMATION;
    }

    private ButtonWidget<?> stepRow(int index) {
        int width = LIST_WIDTH - 6;
        return button(() -> "", () -> this.selected = index)
                .overlay(leftAligned(() -> getRowText(index), width))
                .size(width, 14)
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
        // Without the formatting codes, which would reset the color
        String text = (index + 1) + ". " + program.getSteps().get(index).describe(this.handler.getInstruments())
                .getUnformattedText();
        if (index == program.getCurrent()) {
            text = "> " + text;
        }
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
        panel.child(choice("step_type", 0, EDITOR_WIDTH, ProgramStep::getType,
                () -> List.of(ProgramStep.Type.values()),
                type -> translate("type." + type.name().toLowerCase(Locale.ROOT)),
                (step, type) -> type == step.getType() ? step : withDefaults(ProgramStep.create(type)))
                .setEnabledIf(w -> getStep() != null));

        // The kind of instrument, and which one of them if there are several
        panel.child(instrumentChoice("instrument", EDITOR_WIDTH)
                .setEnabledIf(w -> usesInstrument() && getSameInstruments().size() <= 1));
        panel.child(instrumentChoice("numbered_instrument", EDITOR_WIDTH - INDEX_WIDTH - 1)
                .setEnabledIf(w -> usesInstrument() && getSameInstruments().size() > 1));
        panel.child(choice("instrument_index", 1, INDEX_WIDTH, ProgramStep::getInstrument, this::getSameInstruments,
                index -> "#" + (getSameInstruments().indexOf(index) + 1), ProgramStep::withInstrument)
                .left(EDITOR_X + EDITOR_WIDTH - INDEX_WIDTH)
                .setEnabledIf(w -> usesInstrument() && getSameInstruments().size() > 1));
        panel.child(choice("action", 2, EDITOR_WIDTH, ProgramStep::getAction, () -> {
            SpacecraftInstrument instrument = getStep() == null ? null : getInstrument(getStep());
            return instrument == null ? Collections.emptyList() : instrument.getCommands();
        }, action -> I18n.format("susy.spacecraft.action." + action), ProgramStep::withAction)
                .setEnabledIf(w -> isStep(ProgramStep.Type.ACTION)));

        panel.child(choice("destination", 1, EDITOR_WIDTH, ProgramStep::getDestination, ProgramPanel::getDestinations,
                dimension -> format(ProgramStep.getBodyName(dimension)), ProgramStep::withDestination)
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

    private ChoiceButton<String> instrumentChoice(String name, int width) {
        return choice(name, 1, width, step -> getInstrumentName(step.getInstrument()),
                () -> getStep() == null ? Collections.emptyList() : getInstrumentNames(getStep().getType()),
                instrument -> I18n.format("susy.spacecraft.instrument." + instrument), (step, instrument) -> {
                    ProgramStep changed = step.withInstrument(this.handler.getInstruments().indexOf(instrument));
                    return changed.getType() == ProgramStep.Type.ACTION ? withFirstAction(changed) : changed;
                });
    }

    private boolean usesInstrument() {
        return isStep(ProgramStep.Type.ACTION) || isStep(ProgramStep.Type.WAIT_INSTRUMENT);
    }

    private String getInstrumentName(int index) {
        List<String> names = this.handler.getInstruments();
        return index < 0 || index >= names.size() ? "unknown" : names.get(index);
    }

    /**
     * @return the different instruments that are suitable for a type of step, with the most useful ones first
     */
    private List<String> getInstrumentNames(ProgramStep.Type type) {
        return this.handler.getInstruments().stream().distinct()
                .filter(name -> type != ProgramStep.Type.WAIT_INSTRUMENT ||
                        SpacecraftInstrument.create(name).canBeBusy())
                .sorted(Comparator.comparingInt(name -> {
                    int order = INSTRUMENT_ORDER.indexOf(name);
                    return order < 0 ? INSTRUMENT_ORDER.size() : order;
                })).collect(Collectors.toList());
    }

    /**
     * @return the indices of all instruments with the same name as the one of the selected step
     */
    private List<Integer> getSameInstruments() {
        if (getStep() == null) {
            return Collections.emptyList();
        }
        String name = getInstrumentName(getStep().getInstrument());
        List<String> names = this.handler.getInstruments();
        return IntStream.range(0, names.size()).filter(i -> names.get(i).equals(name)).boxed()
                .collect(Collectors.toList());
    }

    /**
     * GregTech only has these controls for its own older kind of GUI.
     */
    private void addCargoFilter(ModularPanel panel) {
        panel.child(choice("cargo_filter", 4, EDITOR_WIDTH, step -> getFilter().getKind(),
                () -> List.of(CargoFilter.Kind.values()),
                kind -> translate("filter." + kind.name().toLowerCase(Locale.ROOT)),
                (step, kind) -> withFilter(step,
                        filter -> filter.getKind() == kind ? filter : CargoFilter.create(kind)))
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
                () -> setFilter(getFilter().withBlacklist(!getFilter().isBlacklist())))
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
                () -> setFilter(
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

    /**
     * A dropdown menu for something about the selected step.
     */
    private <T> ChoiceButton<T> choice(String name, int line, int width, Function<ProgramStep, T> getter,
                                       Supplier<List<T>> options, Function<T, String> toText, StepChange<T> setter) {
        return new ChoiceButton<>(name, width,
                () -> getStep() == null ? "" : toText.apply(getter.apply(getStep())), options, toText,
                value -> changeStep(step -> setter.apply(step, value)))
                .pos(EDITOR_X, TOP + line * LINE);
    }

    /**
     * @param width
     *              of the whole widget, where longer text is cut off
     */
    static IDrawable leftAligned(Supplier<String> text, int width) {
        int margin = 4;
        return IKey.dynamic(() -> {
            FontRenderer font = Minecraft.getMinecraft().fontRenderer;
            int available = (int) ((width - 2 * margin) / TEXT_SCALE);
            String full = text.get();
            return font.getStringWidth(full) <= available ? full :
                    font.trimStringToWidth(full, available - font.getStringWidth("...")) + "...";
        }).alignment(Alignment.CenterLeft).scale(TEXT_SCALE).asIcon().margin(margin, 0);
    }

    private static ButtonWidget<?> button(Supplier<String> text, Runnable action) {
        ButtonWidget<?> button = new ButtonWidget<>();
        button.overlay(IKey.dynamic(text::get).scale(TEXT_SCALE));
        button.onMousePressed(mouse -> {
            // Stores what was typed before anything else changes
            button.getContext().removeFocus();
            action.run();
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
            case ACTION, WAIT_INSTRUMENT -> {
                List<String> names = getInstrumentNames(step.getType());
                ProgramStep changed = names.isEmpty() ? step :
                        step.withInstrument(this.handler.getInstruments().indexOf(names.get(0)));
                yield step.getType() == ProgramStep.Type.ACTION ? withFirstAction(changed) : changed;
            }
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

    private static String translate(String key) {
        return I18n.format("susy.spacecraft.gui." + key);
    }

    private static String format(@Nullable ITextComponent text) {
        return text == null ? "" : text.getFormattedText();
    }
}
