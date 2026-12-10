package at.hsol.fountainizer.ui.editorui.details;

import at.hsol.fountainizer.core.api.parser.Note;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.details.DetailsList;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The view "Notizen" of the script details (spec, 4.19): the notes of the script in front, in their order in the
 * script, numbered, with their text and line. Choosing a note puts the cursor before its {@code [[} and shows it in
 * the editor ({@link DetailsList}). The list follows the text: it changes whenever the script has been parsed.
 */
final class NotesView implements DetailsContent {

    /** Longer notes are cut, so an entry is at most about three lines high. */
    private static final int MAX_TEXT = 160;
    private static final String ELLIPSIS = "…";

    private final DetailsList<Note> list = new DetailsList<>("notes-list", Messages.get(MessageKey.NOTES_NONE),
            NoteEntry::new, this::goTo, (note, query) -> DetailsList.numbered(number(note), note.getText(), query));
    private final ChangeListener<List<Note>> notesChanged = (observable, oldNotes, notes) -> show(notes);
    /** All notes of the script, for their numbers (the filter shows only some of them). */
    private List<Note> notes = List.of();
    private ScriptDocument document;

    @Override
    public Node node() {
        return list.node();
    }

    /** Shows the notes of {@code shown}, the script in front, and follows them; none without a script. */
    @Override
    public void follow(ScriptDocument shown) {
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

    private void show(List<Note> all) {
        notes = all;
        list.show(all);
    }

    /** The number of a note: its place in the script, from 1. */
    private int number(Note note) {
        return notes.indexOf(note) + 1;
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
    private final class NoteEntry implements DetailsList.Entry<Note> {

        private final Label number = new Label();
        private final Label line = new Label();
        private final Label text = new Label();
        private final VBox box;

        NoteEntry() {
            number.getStyleClass().add("details-number");
            line.getStyleClass().add("details-line");
            text.getStyleClass().add("note-text");
            text.setWrapText(true);
            Region space = new Region();
            HBox.setHgrow(space, Priority.ALWAYS);
            HBox top = new HBox(number, space, line);
            top.setAlignment(Pos.BASELINE_LEFT);
            box = new VBox(top, text);
            box.getStyleClass().add("note-entry");
        }

        @Override
        public Node node() {
            return box;
        }

        @Override
        public void show(Note note, int index) {
            number.setText(Integer.toString(number(note)));
            // as the line numbers of the editor
            line.setText(Messages.get(MessageKey.DETAILS_LINE, note.getLine() + 1));
            text.setText(note.getText().isBlank() ? Messages.get(MessageKey.NOTES_EMPTY) : shortText(note.getText()));
        }
    }
}
