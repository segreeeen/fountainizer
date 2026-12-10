package at.hsol.fountainizer.ui.editorui.backup;

import at.hsol.fountainizer.ui.editorui.backup.Session;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.Optional;

/**
 * Asks at the start whether the last session is restored (spec, 4.8), with a box to give the same answer at every
 * start without asking.
 */
public final class SessionDialog {

    private static final double SPACING = 12;

    /**
     * @param restore whether to restore the last session
     * @param always  whether this answer holds for every start
     */
    public record Answer(boolean restore, boolean always) {
    }

    private SessionDialog() {
    }

    /** Asks; none if the dialog was closed without an answer. */
    public static Optional<Answer> ask(Session session) {
        ButtonType restore = new ButtonType(Messages.get(MessageKey.SESSION_RESTORE), ButtonBar.ButtonData.YES);
        ButtonType fresh = new ButtonType(Messages.get(MessageKey.SESSION_FRESH), ButtonBar.ButtonData.NO);
        CheckBox always = new CheckBox(Messages.get(MessageKey.SESSION_ALWAYS));
        Label text = new Label(Messages.get(MessageKey.SESSION_TEXT, session.tabCount(), session.windows().size()));

        Alert question = new Alert(Alert.AlertType.CONFIRMATION, null, restore, fresh);
        question.setTitle(Messages.get(MessageKey.SESSION_TITLE));
        question.setHeaderText(Messages.get(MessageKey.SESSION_HEADER));
        question.getDialogPane().setContent(new VBox(SPACING, text, always));
        Theme.openAtContentSize(question);
        return question.showAndWait().map(button -> new Answer(button == restore, always.isSelected()));
    }
}
