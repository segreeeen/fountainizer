package at.felixb.fountainizer.ui.editorui.editor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The editor's own history on a plain text, with a clock of its own. */
class UndoHistoryTest {

    private final StringBuilder text = new StringBuilder();
    private long now;
    private long version;
    private final UndoHistory history = new UndoHistory(this::makeSplices, text::toString, () -> now);

    /** Makes the changes in the text and tells the history, as the editor does. */
    private void makeSplices(List<Splice> changes, ChangeOrigin origin) {
        List<TextChange> made = new ArrayList<>();
        for (Splice change : changes) {
            TextChange withText = new TextChange(change.from(), text.substring(change.from(), change.end()),
                    change.inserted());
            text.replace(change.from(), change.end(), change.inserted());
            made.add(withText);
        }
        history.changed(new ChangeSet(++version, made, origin, Optional.empty()));
    }

    private void make(List<TextChange> changes, ChangeOrigin origin) {
        makeSplices(changes.stream().map(Splice::of).toList(), origin);
    }

    private void type(int at, String typed) {
        for (int i = 0; i < typed.length(); i++) {
            make(List.of(new TextChange(at + i, "", typed.substring(i, i + 1))), ChangeOrigin.TYPED);
            now += 100_000_000L; // a key every tenth of a second
        }
    }

    private void backspace(int at) {
        make(List.of(new TextChange(at - 1, text.substring(at - 1, at), "")), ChangeOrigin.TYPED);
        now += 100_000_000L;
    }

    @Test
    void textChangesMergeAsInRichTextFx() {
        TextChange typed = new TextChange(3, "", "ab");
        assertEquals(Optional.of(new TextChange(3, "", "abc")), typed.mergedWith(new TextChange(5, "", "c")));
        assertEquals(Optional.of(new TextChange(3, "", "a")), typed.mergedWith(new TextChange(4, "b", "")));
        assertEquals(Optional.of(new TextChange(2, "x", "")), typed.mergedWith(new TextChange(2, "xab", "")));
        assertEquals(Optional.empty(), typed.mergedWith(new TextChange(1, "", "c")));
    }

    @Test
    void keysInARowAreOneStepUntilWritingTurnsToRemoving() {
        type(0, "Annax");
        backspace(5);
        backspace(4);
        type(3, "i");
        assertEquals("Anni", text.toString());
        history.undo();
        assertEquals("Ann", text.toString());
        history.undo();
        assertEquals("Annax", text.toString()); // both backspaces at once
        history.undo();
        assertEquals("", text.toString());
        assertFalse(history.canUndo());
        history.redo();
        history.redo();
        history.redo();
        assertEquals("Anni", text.toString());
    }

    @Test
    void aPauseOfHalfASecondStartsANewStep() {
        type(0, "Anna");
        now += UndoHistory.MERGE_PAUSE_NANOS;
        type(4, "!");
        history.undo();
        assertEquals("Anna", text.toString());
    }

    @Test
    void preventedMergingAndUndoStartNewSteps() {
        type(0, "ab");
        history.preventMerge();
        type(2, "c");
        history.undo();
        assertEquals("ab", text.toString());
        type(2, "d"); // right after the undo: a new step, and c cannot be redone
        assertFalse(history.canRedo());
        history.undo();
        assertEquals("ab", text.toString());
    }

    @Test
    void stepsOfSeveralChangesAreUndoneFromTheLast() {
        type(0, "Anna und Anna");
        history.preventMerge();
        make(List.of(new TextChange(9, "Anna", "Bert"), new TextChange(0, "Anna", "Bert")), ChangeOrigin.TYPED);
        assertEquals("Bert und Bert", text.toString());
        history.undo();
        assertEquals("Anna und Anna", text.toString());
    }

    @Test
    void hooksRunAfterUndoAndRedo() {
        List<String> hooked = new ArrayList<>();
        type(0, "ANNA");
        history.preventMerge();
        make(List.of(new TextChange(0, "ANNA", "BERT")), ChangeOrigin.TYPED);
        history.preventMerge();
        history.hookLastStep(new UndoHook(() -> hooked.add("undone " + text), () -> hooked.add("redone " + text)));
        history.undo();
        history.redo();
        assertEquals(List.of("undone ANNA", "redone BERT"), hooked);
    }

    @Test
    void loadingForgetsEverything() {
        type(0, "Anna");
        make(List.of(new TextChange(0, "Anna", "Bert")), ChangeOrigin.LOAD);
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
    }

    @Test
    void remoteChangesAreNoSteps() {
        type(0, "Anna");
        now += UndoHistory.MERGE_PAUSE_NANOS;
        make(List.of(new TextChange(0, "", "x")), ChangeOrigin.REMOTE);
        history.undo();
        assertEquals("x", text.toString()); // only the typing was a step
        assertFalse(history.canUndo());
    }

    private void remote(int at, String removed, String inserted) {
        make(List.of(new TextChange(at, removed, inserted)), ChangeOrigin.REMOTE);
    }

    @Test
    void undoTakesBackOnlyTheOwnChangesThroughThoseFromElsewhere() {
        type(0, "Anna");
        now += UndoHistory.MERGE_PAUSE_NANOS;
        type(4, " geht");
        remote(0, "", "Heute: ");
        remote(16, "", ".");
        assertEquals("Heute: Anna geht.", text.toString());
        history.undo();
        assertEquals("Heute: Anna.", text.toString());
        history.undo(); // moved through them only now
        assertEquals("Heute: .", text.toString());
        history.redo();
        history.redo();
        assertEquals("Heute: Anna geht.", text.toString());
    }

    @Test
    void redoIsMovedThroughChangesFromElsewhere() {
        type(0, "Anna");
        history.undo();
        remote(0, "", "XX");
        history.redo();
        assertEquals("XXAnna", text.toString());
    }

    @Test
    void typingStillMergesAcrossChangesFromElsewhere() {
        type(0, "An");
        remote(0, "", "X");
        type(3, "na");
        assertEquals("XAnna", text.toString());
        history.undo();
        assertEquals("X", text.toString());
        assertFalse(history.canUndo());
    }

    @Test
    void aStepWhoseTextWasRemovedElsewhereGoes() {
        type(0, "Bert ");
        now += UndoHistory.MERGE_PAUSE_NANOS;
        type(5, "Anna");
        remote(5, "Anna", "");
        assertTrue(history.canUndo());
        history.undo(); // the step of Anna is gone: undo takes back the one before
        assertEquals("", text.toString());
        assertFalse(history.canUndo());
    }

    @Test
    void whatTheEditorWritesWhenSavingIsNoStep() {
        type(0, "Anna");
        now += UndoHistory.MERGE_PAUSE_NANOS;
        make(List.of(new TextChange(0, "", "Title: x\n\n")), ChangeOrigin.SAVE);
        history.undo();
        assertEquals("Title: x\n\n", text.toString()); // only the typing was a step, moved through the saving
        assertFalse(history.canUndo());
    }
}
