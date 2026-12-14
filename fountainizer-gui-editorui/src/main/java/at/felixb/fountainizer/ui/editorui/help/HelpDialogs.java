package at.felixb.fountainizer.ui.editorui.help;

import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.log.EditorLog;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.net.URI;
import java.util.function.Consumer;

/** The dialogs of the menu Help. */
public final class HelpDialogs {

    /** How many lines of the log "Copy log" takes. */
    static final int COPIED_LINES = 200;
    private static final URI WEBSITE = URI.create("https://segreeeen.github.io/fountainizer/");
    private static final URI SOURCE = URI.create("https://github.com/segreeeen/fountainizer");
    private static final double WIDTH = 460;

    private HelpDialogs() {
    }

    /** About the editor: its version, how it was installed, Java, the license and where it lives. */
    public static void about(Window owner, Environment environment, Consumer<URI> browse) {
        Label name = new Label("Fountainizer Editor");
        name.setStyle("-fx-font-size: 1.6em; -fx-font-weight: bold;");
        Label version = new Label(Messages.get(MessageKey.HELP_ABOUT_VERSION, environment.version())
                + (environment.installation().isEmpty() ? ""
                : " · " + Messages.get(MessageKey.HELP_ABOUT_INSTALLATION, environment.installation())));
        Label java = DialogParts.note(new Label("Java " + environment.java()));
        Label license = new Label(Messages.get(MessageKey.HELP_ABOUT_LICENSE));
        license.setWrapText(true);
        license.setPrefWidth(WIDTH);
        VBox content = new VBox(DialogParts.GAP, name, version, java, license,
                link(WEBSITE, browse), link(SOURCE, browse));
        Alert alert = alert(owner, Messages.get(MessageKey.HELP_ABOUT), content);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    /**
     * Reporting a problem: what goes into a report and that the log helps; a new issue on GitHub, the folder of the
     * log, the last lines of the log to the clipboard.
     */
    public static void reportProblem(Window owner, Environment environment, boolean german, Consumer<URI> browse) {
        Label explanation = new Label(Messages.get(MessageKey.HELP_REPORT_TEXT));
        explanation.setWrapText(true);
        explanation.setPrefWidth(WIDTH);
        Button github = new Button(Messages.get(MessageKey.HELP_REPORT_GITHUB));
        github.setDefaultButton(true);
        github.setOnAction(event -> browse.accept(ProblemReport.issue(environment, german)));
        Button folder = new Button(Messages.get(MessageKey.HELP_LOG_FOLDER));
        folder.setOnAction(event -> openLogFolder(browse));
        Label copied = DialogParts.note(new Label());
        Button copy = new Button(Messages.get(MessageKey.HELP_REPORT_COPY_LOG));
        copy.setOnAction(event -> {
            ClipboardContent log = new ClipboardContent();
            log.putString(String.join(System.lineSeparator(), environment.lines()) + System.lineSeparator()
                    + System.lineSeparator() + EditorLog.lastLines(COPIED_LINES));
            Clipboard.getSystemClipboard().setContent(log);
            copied.setText(Messages.get(MessageKey.HELP_REPORT_COPIED));
        });
        HBox buttons = new HBox(DialogParts.GAP, github, folder, copy);
        buttons.setAlignment(Pos.CENTER_LEFT);
        Label privacy = DialogParts.note(new Label(Messages.get(MessageKey.HELP_REPORT_PRIVACY)));
        privacy.setWrapText(true);
        privacy.setPrefWidth(WIDTH);
        Alert alert = alert(owner, Messages.get(MessageKey.HELP_REPORT),
                new VBox(DialogParts.GAP, explanation, buttons, copied, privacy));
        alert.setHeaderText(Messages.get(MessageKey.HELP_REPORT_HEADER));
        alert.showAndWait();
    }

    /** Opens the folder of the log files in the file manager of the system. */
    public static void openLogFolder(Consumer<URI> browse) {
        if (EditorLog.directory() != null) {
            browse.accept(EditorLog.directory().toUri());
        }
    }

    /** Looking for a newer version now: the same as in the settings. */
    public static void checkForUpdates(Window owner, Node checkNow) {
        Alert alert = alert(owner, Messages.withoutEllipsis(MessageKey.HELP_CHECK_UPDATES), checkNow);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private static Hyperlink link(URI address, Consumer<URI> browse) {
        Hyperlink link = new Hyperlink(address.toString());
        link.setOnAction(event -> browse.accept(address));
        link.setPadding(javafx.geometry.Insets.EMPTY);
        return link;
    }

    private static Alert alert(Window owner, String title, Node content) {
        Alert alert = new Alert(Alert.AlertType.NONE, "", ButtonType.CLOSE);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.getDialogPane().setContent(content);
        return alert;
    }
}
