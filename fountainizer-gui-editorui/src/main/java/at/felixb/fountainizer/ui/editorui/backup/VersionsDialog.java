package at.felixb.fountainizer.ui.editorui.backup;

import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import at.felixb.fountainizer.ui.editorui.backup.Backups;
import at.felixb.fountainizer.ui.editorui.common.ListWithTextDialog;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import javafx.stage.Stage;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

/**
 * The kept versions of a script: a list by time, the text of the chosen one, and a button that puts it
 * into the editor. Restoring can be undone there.
 */
public final class VersionsDialog {

    /** How the time of a backup is shown, in the language of the system. */
    public static final DateTimeFormatter TIME =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault());

    private VersionsDialog() {
    }

    /** Shows the versions of {@code document}; they are read in the background. */
    public static void show(Stage owner, ScriptDocument document, Backups backups) {
        ListWithTextDialog<BackupStore.Version> dialog = new ListWithTextDialog<>(owner,
                Messages.get(MessageKey.VERSIONS_TITLE, document.nameProperty().get()),
                Messages.get(MessageKey.VERSIONS_NONE),
                VersionsDialog::label, backups::read);
        dialog.addAction(Messages.get(MessageKey.VERSIONS_RESTORE), (version, text) -> {
            document.replaceText(text);
            dialog.close();
        });
        dialog.show();
        backups.versions(document, dialog::setEntries);
    }

    private static String label(BackupStore.Version version) {
        String time = TIME.format(version.time());
        return switch (version.kind()) {
            case EDITS -> time;
            case OPENED -> Messages.get(MessageKey.VERSIONS_OPENED, time);
            case UNSAVED -> Messages.get(MessageKey.VERSIONS_UNSAVED, time);
        };
    }
}
