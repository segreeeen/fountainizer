package at.felixb.fountainizer.ui.editorui.common;

import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/**
 * A question to the user with two answers, yes and no, such as "EDWARD gibt es schon. Zusammenführen?". Unless
 * given, the answers are OK and Cancel; closing the window answers no.
 * <pre>
 * boolean merge = Question.of(window, header, text).titled(title).yes(Messages.get("characters.merge.do")).ask();
 * </pre>
 */
public final class Question {

    private final Alert alert;
    private ButtonType yes = ButtonType.OK;
    private ButtonType no = ButtonType.CANCEL;

    private Question(Window owner, String header, String text) {
        alert = new Alert(Alert.AlertType.CONFIRMATION, text);
        alert.initOwner(owner);
        alert.setHeaderText(header);
    }

    /** The question in bold ({@code header}) and what it means ({@code text}), over {@code owner}. */
    public static Question of(Window owner, String header, String text) {
        return new Question(owner, header, text);
    }

    /** The title of its window. */
    public Question titled(String title) {
        alert.setTitle(title);
        return this;
    }

    /** The button that answers yes, with this text: "Zusammenführen". */
    public Question yes(String text) {
        return yes(new ButtonType(text, ButtonBar.ButtonData.OK_DONE));
    }

    /** The button that answers yes, such as {@link ButtonType#YES}. */
    public Question yes(ButtonType button) {
        yes = button;
        return this;
    }

    /** The button that answers no, with this text: "Behalten". */
    public Question no(String text) {
        no = new ButtonType(text, ButtonBar.ButtonData.NO);
        return this;
    }

    /** Shows the question and waits; true if the user answers yes. */
    public boolean ask() {
        alert.getButtonTypes().setAll(yes, no);
        Theme.openAtContentSize(alert);
        return alert.showAndWait().filter(yes::equals).isPresent();
    }
}
