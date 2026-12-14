package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;

/**
 * The dialog of the export settings of a script: what the print contains and how it looks. Preview and export follow
 * them. It is opened from the export, the properties of a script and a new script, so each setting is in one place.
 */
final class ExportOptionsDialog {

    private static final double NOTE_WIDTH = 420;

    private ExportOptionsDialog() {
    }

    /**
     * Asks for the export settings, starting from {@code current}; empty if the dialog is cancelled.
     *
     * @param characters the characters of the script, for those to mark
     */
    static Optional<ScriptOptions> ask(Window owner, ScriptOptions current, List<String> characters) {
        PrintOptionsForm form = new PrintOptionsForm(current, characters);
        GridPane grid = new GridPane();
        grid.setHgap(DialogParts.GAP);
        grid.setVgap(DialogParts.GAP);
        grid.setPadding(new Insets(DialogParts.GAP));
        int row = form.addTo(grid);
        grid.add(DialogParts.spacedAbove(DialogParts.note(MessageKey.PROPERTIES_PRINT_NOTE, NOTE_WIDTH)), 0, row);

        Dialog<ScriptOptions> dialog = new Dialog<>();
        dialog.setTitle(Messages.withoutEllipsis(MessageKey.EXPORT_OPTIONS));
        dialog.initOwner(owner);
        dialog.getDialogPane().setContent(grid);
        ButtonType ok = new ButtonType(ButtonType.OK.getText(), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ok, ButtonType.CANCEL);
        Node okButton = dialog.getDialogPane().lookupButton(ok);
        okButton.disableProperty().bind(form.highlightIncomplete());
        Theme.openAtContentSize(dialog);
        dialog.setResultConverter(button -> button == ok ? form.options() : null);
        return dialog.showAndWait();
    }
}
