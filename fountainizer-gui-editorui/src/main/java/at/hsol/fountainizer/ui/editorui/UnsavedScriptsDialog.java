package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.parser.FountainParserFactory;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * The scripts with changes that are in no file (spec, 4.7): never saved and not open, or files closed without
 * saving. One can be opened again or discarded.
 */
final class UnsavedScriptsDialog {

    private final Parser parser = FountainParserFactory.create(PreviewDocument.previewOptions());
    private final Backups backups;
    private final ListWithTextDialog<BackupStore.UnsavedScript> dialog;

    private UnsavedScriptsDialog(Stage owner, Backups backups, Consumer<BackupStore.UnsavedScript> open) {
        this.backups = backups;
        dialog = new ListWithTextDialog<>(owner, Messages.get("unsaved.title"), Messages.get("unsaved.none"),
                this::label, (script, result) -> result.accept(script.text()));
        dialog.addAction(Messages.get("unsaved.open"), (script, text) -> {
            open.accept(script);
            dialog.close();
        });
        dialog.addAction(Messages.get("unsaved.discard"), (script, text) -> discard(script));
    }

    /** Shows the unsaved scripts; they are found in the background. {@code open} opens one in a tab. */
    static void show(Stage owner, Backups backups, Consumer<BackupStore.UnsavedScript> open) {
        UnsavedScriptsDialog unsaved = new UnsavedScriptsDialog(owner, backups, open);
        unsaved.dialog.show();
        unsaved.refresh();
    }

    private void refresh() {
        backups.unsavedScripts(dialog::setEntries);
    }

    private void discard(BackupStore.UnsavedScript script) {
        String question = script.file() == null
                ? Messages.get("unsaved.discard.deleted", name(script))
                : Messages.get("unsaved.discard.kept", name(script));
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(Messages.get("unsaved.discard.header"));
        confirm.initOwner(dialog.stage());
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            backups.discard(script, this::refresh);
        }
    }

    /** Name and time, and for a file its folder. */
    private String label(BackupStore.UnsavedScript script) {
        String label = name(script) + "\n" + VersionsDialog.TIME.format(script.lastEdited());
        return script.file() == null ? label : label + "\n" + script.file().getParent();
    }

    private String name(BackupStore.UnsavedScript script) {
        return script.file() != null
                ? script.file().getFileName().toString()
                : ScriptDocument.placeholderName(parser.parse(script.text()), script.text());
    }
}
