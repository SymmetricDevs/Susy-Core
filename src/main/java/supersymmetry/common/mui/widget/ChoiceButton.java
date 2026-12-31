package supersymmetry.common.mui.widget;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.menu.AbstractMenuButton;
import com.cleanroommc.modularui.widgets.menu.Menu;

/**
 * A scrollable dropdown menu. Unlike ModularUI's own one, both the options and the current choice may change at any
 * time.
 */
class ChoiceButton<T> extends AbstractMenuButton<ChoiceButton<T>> {

    private static final int OPTION_HEIGHT = 13;
    private static final int MAX_MENU_HEIGHT = 8 * OPTION_HEIGHT;
    private static final int ARROW_WIDTH = 10;

    private final int width;
    private final Supplier<List<T>> options;
    private final Function<T, String> toText;
    private final Consumer<T> onChosen;

    /**
     * @param name
     *                unique within the GUI
     * @param current
     *                the text for the current choice
     * @param options
     *                looked up whenever the menu is opened
     */
    ChoiceButton(String name, int width, Supplier<String> current, Supplier<List<T>> options,
                 Function<T, String> toText, Consumer<T> onChosen) {
        super(name);
        this.width = width;
        this.options = options;
        this.toText = toText;
        this.onChosen = onChosen;
        this.openOnHover = false;
        size(width, 14);
        overlay(ProgramPanel.leftAligned(current, width - ARROW_WIDTH),
                GuiTextures.MOVE_DOWN.asIcon().size(8, 4).alignment(Alignment.CenterRight).margin(0, 3, 0, 0));
    }

    @Override
    public @NotNull Result onMousePressed(int mouseButton) {
        if (!isOpen()) {
            // Stores what was typed before anything else changes
            getContext().removeFocus();
            setMenu(null);
        }
        return super.onMousePressed(mouseButton);
    }

    @Override
    protected Menu<?> createMenu() {
        ListWidget<IWidget, ?> list = new ListWidget<>();
        list.widthRel(1).maxSize(MAX_MENU_HEIGHT);
        List<T> values = this.options.get();
        for (T value : values) {
            ButtonWidget<?> option = new ButtonWidget<>();
            list.child(option.widthRel(1).height(OPTION_HEIGHT)
                    .overlay(ProgramPanel.leftAligned(() -> this.toText.apply(value), this.width - 4))
                    .onMousePressed(mouse -> {
                        this.onChosen.accept(value);
                        closeMenu(false);
                        return true;
                    }));
        }
        if (values.isEmpty()) {
            list.child(IKey.lang("susy.spacecraft.gui.no_options").scale(ProgramPanel.TEXT_SCALE)
                    .alignment(Alignment.Center).asWidget().widthRel(1).height(OPTION_HEIGHT));
        }
        return new Menu<>().widthRel(1).coverChildrenHeight().child(list);
    }
}
