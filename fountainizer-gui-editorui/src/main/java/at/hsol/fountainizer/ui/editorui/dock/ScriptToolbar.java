package at.hsol.fountainizer.ui.editorui.dock;

import at.hsol.fountainizer.ui.editorui.settings.Shortcuts;
import at.hsol.fountainizer.ui.editorui.window.ActionTarget;
import at.hsol.fountainizer.ui.editorui.window.EditorWindow;
import at.hsol.fountainizer.ui.editorui.window.ToolbarEntry;
import at.hsol.fountainizer.ui.editorui.window.WindowAction;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Region;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The toolbar of a window (spec, 4.12, 4.31): the buttons of the {@link ToolbarEntry entries} it is given, at first
 * emphasis and Fountain elements for the script in front. A button of an action with a state is pressed while the
 * state is on; the emphasis buttons show so what applies at the cursor. The buttons never take the focus, so typing
 * goes on in the editor. Lies across (top, bottom, floating) or upright (left, right) as its {@link DockBars} says.
 */
public final class ScriptToolbar implements DockBars.Bar {

    /** Where a button keeps the listener that makes it follow the state of its action. */
    private static final String STATE_LISTENER = "script-toolbar-state";

    private final ToolBar toolBar = new ToolBar();
    private final Map<Tooltip, WindowAction> tooltips = new HashMap<>();
    private boolean upright;
    /** Held here: the shortcuts know it only weakly, so a closed window can go. */
    private final ChangeListener<Shortcuts> shortcutsChanged = (observable, oldShortcuts, shortcuts) ->
            showShortcuts(shortcuts);

    public ScriptToolbar() {
        toolBar.getStyleClass().add("script-toolbar");
        orient(false);
        Shortcuts.property().addListener(new WeakChangeListener<>(shortcutsChanged));
    }

    /** Shows the buttons of {@code entries}; their actions run in {@code window}. */
    public void show(List<ToolbarEntry> entries, EditorWindow window) {
        tooltips.clear();
        toolBar.getItems().setAll(entries.stream().map(entry -> switch (entry) {
            case ToolbarEntry.ActionButton button -> button(button, window);
            case ToolbarEntry.Separator separator -> new Separator();
        }).toList());
        orient(upright);
        showShortcuts(Shortcuts.current());
    }

    /** The tooltips name the current shortcuts (spec, 4.13). */
    private void showShortcuts(Shortcuts shortcuts) {
        tooltips.forEach((tooltip, action) -> tooltip.setText(shortcuts.tooltip(action.tip(), action.command())));
    }

    @Override
    public Node node() {
        return toolBar;
    }

    /** Upright, the buttons one below the other and all as wide, or across, side by side (spec, 4.31). */
    @Override
    public void orient(boolean upright) {
        this.upright = upright;
        toolBar.setOrientation(upright ? Orientation.VERTICAL : Orientation.HORIZONTAL);
        toolBar.getItems().stream()
                .filter(item -> item instanceof Region && !(item instanceof Separator))
                .map(Region.class::cast)
                .forEach(region -> region.setMaxWidth(upright ? Double.MAX_VALUE : Region.USE_PREF_SIZE));
        toolBar.setMinWidth(upright ? Region.USE_PREF_SIZE : 0);
        toolBar.setMinHeight(upright ? 0 : Region.USE_PREF_SIZE);
    }

    /** Without a script the buttons cannot be used. */
    public void setEditing(boolean possible) {
        toolBar.setDisable(!possible);
    }

    private ButtonBase button(ToolbarEntry.ActionButton entry, EditorWindow window) {
        WindowAction action = entry.action();
        ButtonBase button = action.state(window)
                .<ButtonBase>map(state -> toggle(entry.text(), state, () -> action.run(ActionTarget.inFront(window))))
                .orElseGet(() -> action.isHeld() ? held(entry.text(), action, window) : plain(entry.text(), action,
                        window));
        if (entry.symbol() != null) {
            button.setText(null); // the name is in the tooltip
            button.setGraphic(entry.symbol().get());
        }
        action.enabled(ActionTarget.inFront(window)).ifPresent(enabled -> button.disableProperty().bind(
                Bindings.createBooleanBinding(() -> Boolean.FALSE.equals(enabled.getValue()), enabled)));
        if (entry.styleClass() != null) {
            button.getStyleClass().add(entry.styleClass());
        }
        button.setFocusTraversable(false); // a click must not take the focus from the editor
        button.setMinWidth(Region.USE_PREF_SIZE); // no room: into the menu (»), not cut short
        Tooltip tooltip = new Tooltip();
        tooltips.put(tooltip, action);
        button.setTooltip(tooltip);
        return button;
    }

    private static Button plain(String text, WindowAction action, EditorWindow window) {
        Button button = new Button(text);
        button.setOnAction(event -> action.run(ActionTarget.inFront(window)));
        return button;
    }

    /** A button for an action that is held: pressed with the mouse button, released with it. */
    private static Button held(String text, WindowAction action, EditorWindow window) {
        Button button = new Button(text);
        ActionTarget[] pressed = new ActionTarget[1]; // the target it was pressed for, until it is released
        button.setOnMousePressed(event -> {
            if (event.getButton() == MouseButton.PRIMARY && pressed[0] == null) {
                ActionTarget target = ActionTarget.inFront(window);
                if (action.press(target)) {
                    pressed[0] = target;
                }
            }
        });
        button.setOnMouseReleased(event -> {
            if (event.getButton() == MouseButton.PRIMARY && pressed[0] != null) {
                action.release(pressed[0]);
                pressed[0] = null;
            }
        });
        return button;
    }

    /**
     * A button that shows {@code state}, not its own: a click runs the action, and the state says afterwards whether
     * it is pressed.
     */
    private static ToggleButton toggle(String text, ObservableValue<Boolean> state, Runnable run) {
        ToggleButton button = new ToggleButton(text);
        button.setSelected(Boolean.TRUE.equals(state.getValue()));
        ChangeListener<Boolean> follow = (observable, was, on) -> button.setSelected(Boolean.TRUE.equals(on));
        button.getProperties().put(STATE_LISTENER, follow); // as long as the button is there
        state.addListener(new WeakChangeListener<>(follow));
        button.setOnAction(event -> {
            run.run();
            button.setSelected(Boolean.TRUE.equals(state.getValue()));
        });
        return button;
    }
}
