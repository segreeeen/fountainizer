package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.internal.Scope;
import at.hsol.fountainizer.plugin.ui.NoticeLevel;
import at.hsol.fountainizer.plugin.ui.StatusItem;
import at.hsol.fountainizer.plugin.ui.Ui;
import at.hsol.fountainizer.ui.editorui.window.Notices;
import javafx.scene.Node;
import javafx.scene.control.Label;

import java.util.Objects;

/**
 * What one plugin shows in the windows (plugin spec, 7): elements of the bar under each editor, and notices. The
 * texts of an element are computed for the script of its editor, on the plugin's thread, and shown on the JavaFX
 * thread.
 */
final class PluginUi implements Ui {

    private final RunningPlugin plugin;

    PluginUi(RunningPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Registration addStatusItem(StatusItem item) {
        Objects.requireNonNull(item);
        String id = "plugin." + plugin.info().id() + "." + item.id();
        at.hsol.fountainizer.ui.editorui.editor.StatusItem shown =
                new at.hsol.fountainizer.ui.editorui.editor.StatusItem(id, scope -> node(scope, item));
        return plugin.parts().add(() -> plugin.extensions().statusItems().add(plugin.origin(), shown));
    }

    /** The element in the bar of one editor: hidden until it is known whether it is shown, and what. */
    private static Node node(Scope scope, StatusItem item) {
        Label label = new Label();
        label.getStyleClass().add("plugin-status-item");
        label.setVisible(false);
        label.setManaged(false);
        OnFx.follow(scope.live(item.text()), text -> label.setText(Objects.toString(text, "")));
        OnFx.follow(scope.live(item.visible()), visible -> {
            label.setVisible(Boolean.TRUE.equals(visible));
            label.setManaged(Boolean.TRUE.equals(visible));
        });
        return label;
    }

    @Override
    public void showNotice(NoticeLevel level, String text) {
        plugin.showNotice(switch (Objects.requireNonNull(level)) {
            case INFO -> Notices.Level.INFO;
            case WARNING -> Notices.Level.WARNING;
            case ERROR -> Notices.Level.ERROR;
        }, Objects.requireNonNull(text));
    }
}
