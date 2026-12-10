package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.PluginInfo;
import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;
import java.util.Set;

/**
 * Asks before a plugin is installed (plugin spec, 4.3, 4.4): what it is, whether it replaces an installed version, the
 * checksum of the file with a field for the one the author published, and the permissions it asks for. It is
 * installed only if the user agrees, and never if the checksums differ.
 */
final class InstallDialog {

    private static final double WIDTH = 520;

    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final TextField given = new TextField();

    /**
     * @param checksum  the checksum of the file
     * @param installed the plugin with the same id that is installed, if there is one
     */
    private InstallDialog(Window owner, PluginInfo info, String checksum, Optional<InstalledPlugin> installed) {
        dialog.initOwner(owner);
        dialog.setTitle(Messages.get(MessageKey.INSTALL_TITLE));
        dialog.setHeaderText(info.name() + " " + info.version());

        VBox content = new VBox(DialogParts.GAP);
        content.setPrefWidth(WIDTH);
        if (!info.author().isEmpty()) {
            content.getChildren().add(new Label(Messages.get(MessageKey.PLUGINS_BY, info.author())));
        }
        if (!info.description().isEmpty()) {
            content.getChildren().add(DialogParts.note(new Label(info.description())));
        }
        info.website().ifPresent(website -> content.getChildren().add(selectable(website)));
        installed.flatMap(InstalledPlugin::info).ifPresent(old -> content.getChildren().add(replaces(info, old)));

        content.getChildren().add(spacedAbove(DialogParts.section(MessageKey.INSTALL_CHECKSUM)));
        content.getChildren().add(selectable(checksum));
        content.getChildren().add(new Label(Messages.get(MessageKey.INSTALL_GIVEN_CHECKSUM)));
        given.setPromptText(Messages.get(MessageKey.INSTALL_GIVEN_PROMPT));
        content.getChildren().addAll(given, checksumNote(checksum));

        content.getChildren().add(spacedAbove(DialogParts.section(info.permissions().isEmpty()
                ? MessageKey.INSTALL_PERMISSIONS_NONE : MessageKey.INSTALL_PERMISSIONS)));
        Set<String> grantedBefore = installed.map(InstalledPlugin::granted).orElse(Set.of());
        for (String permission : info.permissions()) {
            boolean isNew = installed.isPresent() && !grantedBefore.contains(permission);
            Label line = DialogParts.note(new Label("• " + permission + (isNew
                    ? " (" + Messages.get(MessageKey.INSTALL_PERMISSION_NEW) + ")" : "") + ": "
                    + Permissions.explanation(permission)));
            if (isNew) {
                line.getStyleClass().add("install-new-permission");
            }
            content.getChildren().add(line);
        }
        dialog.getDialogPane().setContent(content);

        ButtonType install = new ButtonType(Messages.get(info.permissions().isEmpty()
                ? MessageKey.INSTALL_DO : MessageKey.INSTALL_AGREE), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(install, ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(install).disableProperty().bind(Bindings.createBooleanBinding(
                () -> !given.getText().isBlank() && !PluginFiles.sameChecksum(checksum, given.getText()),
                given.textProperty()));
        dialog.getDialogPane().lookupButton(ButtonType.CANCEL).requestFocus();
        Theme.openAtContentSize(dialog);
    }

    /**
     * Asks the user; true if the plugin is to be installed.
     *
     * @param checksum  the checksum of the file
     * @param installed the plugin with the same id that is installed, if there is one
     */
    static boolean ask(Window owner, PluginInfo info, String checksum, Optional<InstalledPlugin> installed) {
        InstallDialog asking = new InstallDialog(owner, info, checksum, installed);
        return asking.dialog.showAndWait().map(button -> button.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                .orElse(false);
    }

    /** What happens to the installed version: replaced by a newer one, the same, or an older one (a warning). */
    private static Node replaces(PluginInfo info, PluginInfo old) {
        int compared = Versions.compare(info.version(), old.version());
        Label note = DialogParts.note(new Label(compared > 0 ? Messages.get(MessageKey.INSTALL_REPLACES, old.version())
                : compared == 0 ? Messages.get(MessageKey.INSTALL_SAME)
                : Messages.get(MessageKey.INSTALL_OLDER, old.version())));
        if (compared < 0) {
            note.getStyleClass().add("install-warning");
        }
        return note;
    }

    /** Says whether the checksums match, or that the origin is not checked while none is given. */
    private Node checksumNote(String checksum) {
        Label note = DialogParts.note(new Label());
        note.textProperty().bind(Bindings.createStringBinding(() -> {
            if (given.getText().isBlank()) {
                return Messages.get(MessageKey.INSTALL_UNCHECKED);
            }
            return Messages.get(PluginFiles.sameChecksum(checksum, given.getText())
                    ? MessageKey.INSTALL_MATCH : MessageKey.INSTALL_MISMATCH);
        }, given.textProperty()));
        given.textProperty().addListener((observable, oldText, text) -> {
            note.getStyleClass().removeAll("install-warning", "install-ok");
            note.getStyleClass().add(text.isBlank() || !PluginFiles.sameChecksum(checksum, text)
                    ? "install-warning" : "install-ok");
        });
        note.getStyleClass().add("install-warning");
        return note;
    }

    /** A section title with space above it, as in the other dialogs. */
    private static Label spacedAbove(Label title) {
        VBox.setMargin(title, new Insets(DialogParts.GAP, 0, 0, 0));
        return title;
    }

    /** A text the user can select and copy, such as the checksum. */
    private static TextField selectable(String text) {
        TextField field = new TextField(text);
        field.setEditable(false);
        field.getStyleClass().add("selectable-text");
        return field;
    }
}
