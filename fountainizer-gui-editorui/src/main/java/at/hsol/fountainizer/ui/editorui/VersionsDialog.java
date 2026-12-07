package at.hsol.fountainizer.ui.editorui;

import javafx.stage.Stage;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

/**
 * The kept versions of a script (spec, 4.7): a list by time, the text of the chosen one, and a button that puts it
 * into the editor. Restoring can be undone there.
 */
final class VersionsDialog {

    /** How the time of a backup is shown, in the language of the system. */
    static final DateTimeFormatter TIME =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault());

    private VersionsDialog() {
    }

    /** Shows the versions of {@code document}; they are read in the background. */
    static void show(Stage owner, ScriptDocument document, Backups backups) {
        ListWithTextDialog<BackupStore.Version> dialog = new ListWithTextDialog<>(owner,
                Messages.get("versions.title", document.nameProperty().get()), Messages.get("versions.none"),
                VersionsDialog::label, backups::read);
        dialog.addAction(Messages.get("versions.restore"), (version, text) -> {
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
            case OPENED -> Messages.get("versions.opened", time);
            case UNSAVED -> Messages.get("versions.unsaved", time);
        };
    }
}
