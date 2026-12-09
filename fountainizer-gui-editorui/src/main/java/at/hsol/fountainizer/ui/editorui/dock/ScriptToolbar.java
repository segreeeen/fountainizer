package at.hsol.fountainizer.ui.editorui.dock;

import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.dock.DockBars;
import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import at.hsol.fountainizer.ui.editorui.settings.Shortcuts;
import at.hsol.fountainizer.ui.editorui.text.EmphasisScanner.Kind;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The toolbar of a window (spec, 4.12, 4.31): emphasis and Fountain elements for the script in front. The emphasis
 * buttons show what applies at the cursor. The buttons never take the focus, so typing
 * goes on in the editor. Lies across (top, bottom, floating) or upright (left, right) as its {@link DockBar} says.
 */
public final class ScriptToolbar implements DockBars.Bar {

    private final ToolBar toolBar = new ToolBar();
    private final Map<Kind, ToggleButton> emphasis = new EnumMap<>(Kind.class);
    private final Map<EditorAction, Tooltip> tooltips = new EnumMap<>(EditorAction.class);
    /** Held here: the shortcuts know it only weakly, so a closed tab can go. */
    private final ChangeListener<Shortcuts> shortcutsChanged = (observable, oldShortcuts, shortcuts) ->
            showShortcuts(shortcuts);

    /** @param run does an action on the editor */
    public ScriptToolbar(Consumer<EditorAction> run) {
        emphasis.put(Kind.BOLD, toggle(EditorAction.BOLD, "B", "toolbar-bold", run));
        emphasis.put(Kind.ITALIC, toggle(EditorAction.ITALIC, "I", "toolbar-italic", run));
        emphasis.put(Kind.UNDERLINE, toggle(EditorAction.UNDERLINE, "U", "toolbar-underline", run));
        toolBar.getItems().addAll(emphasis.values());
        toolBar.getItems().add(new Separator());
        toolBar.getItems().addAll(button(EditorAction.NOTE, run), button(EditorAction.BONEYARD, run));
        toolBar.getItems().add(new Separator());
        toolBar.getItems().addAll(button(EditorAction.HEADING, run), button(EditorAction.CHARACTER, run),
                button(EditorAction.TRANSITION, run), button(EditorAction.CENTERED, run),
                button(EditorAction.LYRICS, run));
        toolBar.getItems().add(new Separator());
        toolBar.getItems().add(button(EditorAction.PAGE_BREAK, run));
        toolBar.getStyleClass().add("script-toolbar");
        orient(false);
        showShortcuts(Shortcuts.current());
        Shortcuts.property().addListener(new WeakChangeListener<>(shortcutsChanged));
    }

    /** The tooltips name the current shortcuts (spec, 4.13). */
    private void showShortcuts(Shortcuts shortcuts) {
        tooltips.forEach((action, tooltip) -> tooltip.setText(shortcuts.tooltip(action)));
    }

    @Override
    public Node node() {
        return toolBar;
    }

    /** Upright, the buttons one below the other and all as wide, or across, side by side (spec, 4.31). */
    @Override
    public void orient(boolean upright) {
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

    /** Shows which emphasis applies at the cursor or to the selection. */
    public void showEmphasis(Set<Kind> kinds) {
        emphasis.forEach((kind, button) -> button.setSelected(kinds.contains(kind)));
    }

    private ToggleButton toggle(EditorAction action, String text, String styleClass, Consumer<EditorAction> run) {
        ToggleButton button = new ToggleButton(text);
        button.getStyleClass().add(styleClass);
        // the button shows the state of the text, not its own: run, and the editor reports the new state
        button.setOnAction(event -> {
            button.setSelected(!button.isSelected());
            run.accept(action);
        });
        return prepare(button, action);
    }

    private Button button(EditorAction action, Consumer<EditorAction> run) {
        Button button = new Button(Messages.get(action.messageKey()));
        button.setOnAction(event -> run.accept(action));
        return prepare(button, action);
    }

    private <B extends ButtonBase> B prepare(B button, EditorAction action) {
        button.setFocusTraversable(false); // a click must not take the focus from the editor
        button.setMinWidth(Region.USE_PREF_SIZE); // no room: into the menu (»), not cut short
        Tooltip tooltip = new Tooltip();
        tooltips.put(action, tooltip);
        button.setTooltip(tooltip);
        return button;
    }
}
