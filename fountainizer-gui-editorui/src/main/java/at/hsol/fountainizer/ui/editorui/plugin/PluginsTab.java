package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.PluginInfo;
import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * The tab "Plugins" in the settings (plugin spec, 4.3): the installed plugins with their status and permissions;
 * installing from a file, switching on and off, removing. What is done here is done at once, whether the settings are
 * confirmed or not, and takes effect with the next start: the tab says so and can restart the editor.
 */
public final class PluginsTab {

    private static final double LIST_WIDTH = 560;
    private static final double LIST_HEIGHT = 320;

    private final PluginHost host;
    /** Set when the user asks for a restart; the editor restarts once the settings are closed. */
    private boolean restartAsked;
    private final ListView<InstalledPlugin> list = new ListView<>();
    private final Button switchOnOff = new Button();
    private final Button remove = new Button(Messages.get(MessageKey.PLUGINS_REMOVE));
    private final VBox node;

    public PluginsTab(PluginHost host) {
        this.host = host;
        list.setCellFactory(view -> new PluginCell());
        list.setPlaceholder(new Label(Messages.get(MessageKey.PLUGINS_NONE)));
        list.setPrefSize(LIST_WIDTH, LIST_HEIGHT);
        VBox.setVgrow(list, Priority.ALWAYS);

        Button install = new Button(Messages.get(MessageKey.PLUGINS_INSTALL));
        install.setOnAction(event -> install());
        switchOnOff.setOnAction(event -> selected().ifPresent(plugin -> {
            host.switchOn(plugin, !plugin.on());
            refresh();
        }));
        remove.setOnAction(event -> selected().ifPresent(this::remove));
        switchOnOff.disableProperty().bind(Bindings.createBooleanBinding(
                () -> selected().flatMap(InstalledPlugin::info).isEmpty(),
                list.getSelectionModel().selectedItemProperty()));
        remove.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        list.getSelectionModel().selectedItemProperty().addListener((observable, old, plugin) -> showButtons());
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox buttons = new HBox(DialogParts.GAP, install, space, switchOnOff, remove);

        node = new VBox(DialogParts.GAP, list, buttons, restartBar());
        node.setPadding(new Insets(DialogParts.GAP));
        refresh();
    }

    public Node node() {
        return node;
    }

    /** "Changes take effect after a restart", with a button that restarts; shown once something changed. */
    private Node restartBar() {
        Button now = new Button(Messages.get(MessageKey.PLUGINS_RESTART));
        now.setOnAction(event -> askForRestart());
        Label note = new Label(Messages.get(MessageKey.PLUGINS_RESTART_NOTE));
        HBox bar = new HBox(DialogParts.GAP, note, now);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("plugins-restart-bar");
        bar.visibleProperty().bind(host.restartNeededProperty());
        bar.managedProperty().bind(host.restartNeededProperty());
        return bar;
    }

    /**
     * Whether the user asked for a restart: then the editor restarts when the settings are closed. It cannot while
     * they are open: the dialog waits in an event loop of its own, which quitting would cut off.
     */
    public boolean isRestartAsked() {
        return restartAsked;
    }

    /** Closes the settings as with OK, so that what else was changed there is kept too, and asks for a restart. */
    private void askForRestart() {
        restartAsked = true;
        if (node.getScene().getRoot() instanceof DialogPane pane
                && pane.lookupButton(ButtonType.OK) instanceof Button ok && !ok.isDisabled()) {
            ok.fire();
        } else {
            window().hide(); // the other settings cannot be kept as they are: closed as with Cancel
        }
    }

    private Optional<InstalledPlugin> selected() {
        return Optional.ofNullable(list.getSelectionModel().getSelectedItem());
    }

    /** Shows the plugins as they are now, with the same one selected. */
    private void refresh() {
        Optional<Path> folder = selected().map(InstalledPlugin::folder);
        List<InstalledPlugin> installed = host.installed();
        list.getItems().setAll(installed);
        folder.flatMap(selected -> installed.stream().filter(plugin -> plugin.folder().equals(selected)).findFirst())
                .ifPresent(plugin -> list.getSelectionModel().select(plugin));
        showButtons();
    }

    private void showButtons() {
        switchOnOff.setText(Messages.get(selected().filter(InstalledPlugin::on).isPresent()
                ? MessageKey.PLUGINS_SWITCH_OFF : MessageKey.PLUGINS_SWITCH_ON));
    }

    // ---- Installing and removing ----

    private Window window() {
        return node.getScene().getWindow();
    }

    /** Chooses a JAR, checks it, asks, and installs it. */
    private void install() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.get(MessageKey.PLUGINS_CHOOSE_TITLE));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(Messages.get(MessageKey.PLUGINS_FILTER),
                "*.jar"));
        File file = chooser.showOpenDialog(window());
        if (file == null) {
            return;
        }
        Path jar = file.toPath();
        PluginInfo info;
        String checksum;
        try {
            info = host.inspect(jar);
            checksum = PluginFiles.checksum(jar);
        } catch (PluginLoader.NotAPlugin e) {
            error(Messages.get(MessageKey.PLUGINS_NOT_INSTALLABLE, jar.getFileName()),
                    Messages.get(MessageKey.PLUGINS_NOT_INSTALLABLE_TEXT, e.getMessage()));
            return;
        } catch (IOException e) {
            error(Messages.get(MessageKey.PLUGINS_NOT_INSTALLABLE, jar.getFileName()),
                    Messages.get(MessageKey.PLUGINS_INSTALL_FAILED, e.getMessage()));
            return;
        }
        if (!InstallDialog.ask(window(), info, checksum, host.installedWithId(info))) {
            return;
        }
        try {
            host.install(info, jar);
        } catch (IOException e) {
            error(Messages.get(MessageKey.PLUGINS_NOT_INSTALLABLE, jar.getFileName()),
                    Messages.get(MessageKey.PLUGINS_INSTALL_FAILED, e.getMessage()));
        }
        refresh();
    }

    /** Asks, also whether the plugin's data and settings go too, and removes it. */
    private void remove(InstalledPlugin plugin) {
        Alert question = new Alert(Alert.AlertType.CONFIRMATION);
        question.initOwner(window());
        question.setHeaderText(Messages.get(MessageKey.PLUGINS_REMOVE_QUESTION, plugin.name()));
        CheckBox withData = new CheckBox(Messages.get(MessageKey.PLUGINS_REMOVE_DATA));
        Label text = DialogParts.note(new Label(Messages.get(MessageKey.PLUGINS_REMOVE_TEXT)));
        question.getDialogPane().setContent(new VBox(DialogParts.GAP, text, withData));
        ButtonType removeIt = new ButtonType(Messages.get(MessageKey.PLUGINS_REMOVE_DO),
                ButtonBar.ButtonData.OK_DONE);
        question.getButtonTypes().setAll(removeIt, ButtonType.CANCEL);
        Theme.openAtContentSize(question);
        if (question.showAndWait().filter(removeIt::equals).isEmpty()) {
            return;
        }
        try {
            host.remove(plugin, withData.isSelected());
        } catch (IOException e) {
            error(Messages.get(MessageKey.PLUGINS_REMOVE_QUESTION, plugin.name()),
                    Messages.get(MessageKey.PLUGINS_REMOVE_FAILED, e.getMessage()));
        }
        refresh();
    }

    private void error(String header, String text) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(window());
        alert.setHeaderText(header);
        alert.getDialogPane().setContent(DialogParts.note(new Label(text)));
        Theme.openAtContentSize(alert);
        alert.showAndWait();
    }

    // ---- One plugin in the list ----

    /** Name and version, author, description, status, permissions. */
    private static final class PluginCell extends ListCell<InstalledPlugin> {

        @Override
        protected void updateItem(InstalledPlugin plugin, boolean empty) {
            super.updateItem(plugin, empty);
            if (empty || plugin == null) {
                setGraphic(null);
                return;
            }
            Label title = new Label(plugin.name() + plugin.info().map(info -> " " + info.version()).orElse(""));
            title.getStyleClass().add("plugin-title");
            VBox lines = new VBox(2, title);
            plugin.info().filter(info -> !info.author().isEmpty())
                    .ifPresent(info -> lines.getChildren().add(line(Messages.get(MessageKey.PLUGINS_BY,
                            info.author()), "plugin-detail")));
            plugin.info().filter(info -> !info.description().isEmpty())
                    .ifPresent(info -> lines.getChildren().add(line(info.description(), "plugin-description")));
            lines.getChildren().add(line(status(plugin), plugin.status() == InstalledPlugin.Status.INCOMPATIBLE
                    || plugin.status() == InstalledPlugin.Status.FAILED ? "plugin-problem" : "plugin-status"));
            plugin.change().ifPresent(change -> lines.getChildren().add(line(change(change), "plugin-change")));
            lines.getChildren().add(line(permissions(plugin), "plugin-detail"));
            if (!plugin.notGranted().isEmpty()) {
                lines.getChildren().add(line(Messages.get(MessageKey.PLUGINS_NOT_GRANTED,
                        String.join(", ", plugin.notGranted())), "plugin-problem"));
            }
            lines.setMaxWidth(LIST_WIDTH - 40);
            setGraphic(lines);
        }

        private static Label line(String text, String styleClass) {
            Label label = new Label(text);
            label.setWrapText(true);
            label.getStyleClass().add(styleClass);
            return label;
        }

        private static String status(InstalledPlugin plugin) {
            return switch (plugin.status()) {
                case ACTIVE -> Messages.get(MessageKey.PLUGINS_STATUS_ACTIVE);
                case OFF -> Messages.get(MessageKey.PLUGINS_STATUS_OFF);
                case INCOMPATIBLE -> Messages.get(MessageKey.PLUGINS_STATUS_INCOMPATIBLE, plugin.detail());
                case FAILED -> Messages.get(MessageKey.PLUGINS_STATUS_FAILED, plugin.detail());
                case NEW -> Messages.get(MessageKey.PLUGINS_STATUS_NEW);
            };
        }

        private static String change(InstalledPlugin.Change change) {
            return Messages.get(switch (change) {
                case INSTALLED -> MessageKey.PLUGINS_CHANGE_INSTALLED;
                case UPDATED -> MessageKey.PLUGINS_CHANGE_UPDATED;
                case SWITCHED_ON -> MessageKey.PLUGINS_CHANGE_SWITCHED_ON;
                case SWITCHED_OFF -> MessageKey.PLUGINS_CHANGE_SWITCHED_OFF;
            });
        }

        private static String permissions(InstalledPlugin plugin) {
            return plugin.granted().isEmpty() ? Messages.get(MessageKey.PLUGINS_PERMISSIONS_NONE)
                    : Messages.get(MessageKey.PLUGINS_PERMISSIONS, String.join(", ", plugin.granted()));
        }
    }
}
