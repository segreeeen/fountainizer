package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.Note;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The view "Notizen" of the script details (spec, 4.19): the notes of the script in front, in their order in the
 * script, numbered, with their text and line. A click on a note puts the cursor before its {@code [[} and shows it
 * in the editor; so does Enter, in the list reached with the Tab key. The list follows the text: it changes whenever the script has been parsed.
 */
final class NotesView {

    /** Longer notes are cut, so an entry is at most about three lines high. */
    private static final int MAX_TEXT = 160;
    private static final String ELLIPSIS = "…";

    private final ListView<Note> list = new ListView<>();
    /** Around the list, to keep presses on its notes from it. */
    private final StackPane node = new StackPane(list);
    private final ChangeListener<List<Note>> notesChanged = (observable, oldNotes, notes) -> show(notes);
    private ScriptDocument document;

    NotesView() {
        Label none = new Label(Messages.get("notes.none"));
        none.setWrapText(true);
        none.getStyleClass().add("notes-none");
        list.setPlaceholder(none);
        list.getStyleClass().add("notes-list");
        list.setCellFactory(view -> new NoteCell());
        // pressing a note does nothing: the list would take the focus from the editor until the click gives it back,
        // and that flickers; the click chooses the note and jumps, the editor keeps the focus all along
        node.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() == MouseButton.PRIMARY && onNote(event)) {
                event.consume();
            }
        });
        list.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER && list.getSelectionModel().getSelectedItem() != null) {
                goTo(list.getSelectionModel().getSelectedItem());
                event.consume();
            }
        });
    }

    Node node() {
        return node;
    }

    /** Whether the mouse is on a note, not on the scroll bar or below the last note. */
    private static boolean onNote(MouseEvent event) {
        for (Node at = event.getPickResult().getIntersectedNode(); at != null; at = at.getParent()) {
            if (at instanceof NoteCell cell) {
                return !cell.isEmpty();
            }
        }
        return false;
    }

    /** Shows the notes of {@code shown}, the script in front, and follows them; none without a script. */
    void follow(ScriptDocument shown) {
        if (document != null) {
            document.notesProperty().removeListener(notesChanged);
        }
        document = shown;
        if (document != null) {
            document.notesProperty().addListener(notesChanged);
            show(document.notesProperty().get());
        } else {
            show(List.of());
        }
    }

    private void show(List<Note> notes) {
        list.getItems().setAll(notes);
    }

    private void goTo(Note note) {
        if (document != null) {
            document.goTo(note.getLine(), note.getColumn());
        }
    }

    /** The text of a note in one paragraph, cut when long. */
    static String shortText(String text) {
        String oneParagraph = text.strip().replaceAll("\\s+", " ");
        return oneParagraph.length() <= MAX_TEXT ? oneParagraph
                : oneParagraph.substring(0, MAX_TEXT).stripTrailing() + ELLIPSIS;
    }

    /** Number and line above, the text below. */
    private final class NoteCell extends ListCell<Note> {

        private final Label number = new Label();
        private final Label line = new Label();
        private final Label text = new Label();
        private final VBox box;

        NoteCell() {
            number.getStyleClass().add("note-number");
            line.getStyleClass().add("note-line");
            text.getStyleClass().add("note-text");
            text.setWrapText(true);
            Region space = new Region();
            HBox.setHgrow(space, Priority.ALWAYS);
            HBox top = new HBox(number, space, line);
            top.setAlignment(Pos.BASELINE_LEFT);
            box = new VBox(top, text);
            box.getStyleClass().add("note-entry");
            setPrefWidth(0); // as wide as the list, never wider: the text wraps instead
            setOnMouseClicked(event -> {
                if (!isEmpty() && getItem() != null && event.getButton() == MouseButton.PRIMARY) {
                    list.getSelectionModel().select(getIndex());
                    goTo(getItem());
                }
            });
        }

        @Override
        protected void updateItem(Note note, boolean empty) {
            super.updateItem(note, empty);
            if (empty || note == null) {
                setGraphic(null);
                return;
            }
            number.setText(Integer.toString(getIndex() + 1));
            line.setText(Messages.get("notes.line", note.getLine() + 1)); // as the line numbers of the editor
            text.setText(note.getText().isBlank() ? Messages.get("notes.empty") : shortText(note.getText()));
            setGraphic(box);
        }
    }
}
