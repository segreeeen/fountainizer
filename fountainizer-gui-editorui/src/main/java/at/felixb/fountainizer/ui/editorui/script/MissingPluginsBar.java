package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Map;

/**
 * The bar above the editor that says which plugins the script names but are not there to read it, so some lines
 * look different. It stays until the plugins are there or the user closes it; closed, it comes back only when other
 * plugins are missing.
 */
final class MissingPluginsBar {

    private final VBox texts = new VBox();
    private final HBox node;
    /** What the bar shows, or showed when it was closed. */
    private Map<String, PluginPresence> shown = Map.of();
    private boolean closedByUser;

    MissingPluginsBar() {
        Button close = new Button("×");
        close.getStyleClass().add("missing-plugins-close");
        close.setTooltip(new Tooltip(Messages.get(MessageKey.DIALOG_CLOSE)));
        close.setOnAction(event -> {
            closedByUser = true;
            setVisible(false);
        });
        HBox.setHgrow(texts, Priority.ALWAYS);
        node = new HBox(texts, close);
        node.setAlignment(Pos.CENTER_LEFT);
        node.getStyleClass().add("missing-plugins");
        setVisible(false);
    }

    Node node() {
        return node;
    }

    /** Shows {@code missing}, the plugins the script names that are not running, by their ids; none hides the bar. */
    void show(Map<String, PluginPresence> missing) {
        if (missing.equals(shown)) {
            return;
        }
        shown = Map.copyOf(missing);
        closedByUser = false;
        texts.getChildren().clear();
        missing.forEach((id, presence) -> {
            Label text = new Label(Messages.get(presence == PluginPresence.NOT_INSTALLED
                    ? MessageKey.PLUGIN_MISSING_NOT_INSTALLED : MessageKey.PLUGIN_MISSING_NOT_RUNNING, id));
            text.setWrapText(true);
            texts.getChildren().add(text);
        });
        setVisible(!missing.isEmpty() && !closedByUser);
    }

    private void setVisible(boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
