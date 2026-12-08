package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.ui.editorui.EmphasisScanner.Kind;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.Region;
import javafx.scene.control.Tooltip;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The toolbar over the editor (spec, 4.12): emphasis and Fountain elements. The emphasis buttons show what applies
 * at the cursor. The buttons never take the focus, so typing goes on in the editor.
 */
final class ScriptToolbar {

    private final ToolBar toolBar = new ToolBar();
    private final Map<Kind, ToggleButton> emphasis = new EnumMap<>(Kind.class);
    private final Map<EditorAction, Tooltip> tooltips = new EnumMap<>(EditorAction.class);
    /** Held here: the shortcuts know it only weakly, so a closed tab can go. */
    private final ChangeListener<Shortcuts> shortcutsChanged = (observable, oldShortcuts, shortcuts) ->
            showShortcuts(shortcuts);

    /** @param run does an action on the editor */
    ScriptToolbar(Consumer<EditorAction> run) {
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
        showShortcuts(Shortcuts.current());
        Shortcuts.property().addListener(new WeakChangeListener<>(shortcutsChanged));
    }

    /** The tooltips name the current shortcuts (spec, 4.13). */
    private void showShortcuts(Shortcuts shortcuts) {
        tooltips.forEach((action, tooltip) -> {
            String tip = Messages.get(action.messageKey() + ".tip");
            String shortcut = shortcuts.displayText(action);
            tooltip.setText(shortcut.isEmpty() ? tip : tip + " (" + shortcut + ")");
        });
    }

    ToolBar node() {
        return toolBar;
    }

    /** Shows which emphasis applies at the cursor or to the selection. */
    void showEmphasis(Set<Kind> kinds) {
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
