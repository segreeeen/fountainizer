package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.Symbols;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.MenuButton;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.util.EnumMap;
import java.util.Map;

/**
 * The size of the text in the editors, in the bar under an editor: smaller, the size with a list
 * of the steps to choose from, larger. Its buttons never take the focus from the editor.
 */
public final class ZoomControls {

    private final HBox node = new HBox();
    private final Map<EditorAction, Tooltip> tooltips = new EnumMap<>(EditorAction.class);
    /** Held here: the shortcuts know it only weakly, so a closed tab can go. */
    private final ChangeListener<Shortcuts> shortcutsChanged = (observable, oldShortcuts, shortcuts) ->
            showShortcuts(shortcuts);

    public ZoomControls() {
        ReadOnlyIntegerProperty zoom = Theme.editorZoomProperty();
        Button smaller = zoomButton(EditorAction.ZOOM_OUT, Symbols.SMALLER,
                () -> Theme.useEditorZoom(EditorZoom.smaller(zoom.get())));
        smaller.disableProperty().bind(zoom.lessThanOrEqualTo(EditorZoom.smallest()));
        Button larger = zoomButton(EditorAction.ZOOM_IN, Symbols.PLUS,
                () -> Theme.useEditorZoom(EditorZoom.larger(zoom.get())));
        larger.disableProperty().bind(zoom.greaterThanOrEqualTo(EditorZoom.largest()));

        MenuButton size = new MenuButton();
        size.getStyleClass().add("toolbar-zoom");
        size.textProperty().bind(
                Bindings.createStringBinding(() -> Messages.get(MessageKey.TOOLBAR_ZOOM, zoom.get()), zoom));
        size.setFocusTraversable(false);
        size.setMinWidth(Region.USE_PREF_SIZE);
        size.setTooltip(new Tooltip(Messages.get(Shortcuts.onMac()
                ? MessageKey.TOOLBAR_ZOOM_TIP_MAC : MessageKey.TOOLBAR_ZOOM_TIP)));
        ToggleGroup steps = new ToggleGroup();
        EditorZoom.steps().forEach(step -> {
            RadioMenuItem item = new RadioMenuItem(Messages.get(MessageKey.TOOLBAR_ZOOM, step));
            item.setToggleGroup(steps);
            item.setUserData(step);
            item.setOnAction(event -> Theme.useEditorZoom(step));
            size.getItems().add(item);
        });
        // the step in use is marked when the list opens
        size.setOnShowing(event -> steps.getToggles().forEach(
                toggle -> toggle.setSelected(toggle.getUserData().equals(zoom.get()))));

        node.getChildren().setAll(smaller, size, larger);
        node.setAlignment(Pos.CENTER_LEFT);
        node.getStyleClass().add("status-zoom");
        showShortcuts(Shortcuts.current());
        Shortcuts.property().addListener(new WeakChangeListener<>(shortcutsChanged));
    }

    public Node node() {
        return node;
    }

    private Button zoomButton(EditorAction action, String text, Runnable run) {
        Button button = new Button(text);
        button.getStyleClass().add("toolbar-zoom-step");
        button.setOnAction(event -> run.run());
        button.setFocusTraversable(false);
        button.setMinWidth(Region.USE_PREF_SIZE);
        Tooltip tooltip = new Tooltip();
        tooltips.put(action, tooltip);
        button.setTooltip(tooltip);
        return button;
    }

    /** The tooltips name the current shortcuts. */
    private void showShortcuts(Shortcuts shortcuts) {
        tooltips.forEach((action, tooltip) -> tooltip.setText(shortcuts.tooltip(action)));
    }
}
