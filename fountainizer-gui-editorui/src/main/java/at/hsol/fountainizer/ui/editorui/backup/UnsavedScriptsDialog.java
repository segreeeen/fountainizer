package at.hsol.fountainizer.ui.editorui.backup;

import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.parser.FountainParserFactory;
import at.hsol.fountainizer.ui.editorui.backup.BackupStore;
import at.hsol.fountainizer.ui.editorui.backup.Backups;
import at.hsol.fountainizer.ui.editorui.backup.VersionsDialog;
import at.hsol.fountainizer.ui.editorui.common.ListWithTextDialog;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.common.Question;
import at.hsol.fountainizer.ui.editorui.preview.PreviewDocument;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * The scripts with changes that are in no file (spec, 4.7): never saved and not open, or files closed without
 * saving. One can be opened again or discarded.
 */
public final class UnsavedScriptsDialog {

    private final Parser parser = FountainParserFactory.create(PreviewDocument.previewOptions());
    private final Backups backups;
    private final ListWithTextDialog<BackupStore.UnsavedScript> dialog;

    private UnsavedScriptsDialog(Stage owner, Backups backups, Consumer<BackupStore.UnsavedScript> open) {
        this.backups = backups;
        dialog = new ListWithTextDialog<>(owner, Messages.get(MessageKey.UNSAVED_TITLE),
                Messages.get(MessageKey.UNSAVED_NONE),
                this::label, (script, result) -> result.accept(script.text()));
        dialog.addAction(Messages.get(MessageKey.UNSAVED_OPEN), (script, text) -> {
            open.accept(script);
            dialog.close();
        });
        dialog.addAction(Messages.get(MessageKey.UNSAVED_DISCARD), (script, text) -> discard(script));
    }

    /** Shows the unsaved scripts; they are found in the background. {@code open} opens one in a tab. */
    public static void show(Stage owner, Backups backups, Consumer<BackupStore.UnsavedScript> open) {
        UnsavedScriptsDialog unsaved = new UnsavedScriptsDialog(owner, backups, open);
        unsaved.dialog.show();
        unsaved.refresh();
    }

    private void refresh() {
        backups.unsavedScripts(dialog::setEntries);
    }

    private void discard(BackupStore.UnsavedScript script) {
        String question = script.file() == null
                ? Messages.get(MessageKey.UNSAVED_DISCARD_DELETED, name(script))
                : Messages.get(MessageKey.UNSAVED_DISCARD_KEPT, name(script));
        if (Question.of(dialog.stage(), Messages.get(MessageKey.UNSAVED_DISCARD_HEADER), question).ask()) {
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
