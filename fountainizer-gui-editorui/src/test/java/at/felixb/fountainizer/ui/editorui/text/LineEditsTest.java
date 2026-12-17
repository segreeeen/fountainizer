package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.text.LineEdits;
import at.felixb.fountainizer.ui.editorui.text.ScriptEdits;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Enter starts a new element; lines and takes move. */
class LineEditsTest {

    private static String apply(String text, ScriptEdits.Edit edit) {
        return text.substring(0, edit.from()) + edit.replacement() + text.substring(edit.to());
    }

    private static String enter(String text, int at, Map<Integer, LineType> types) {
        return apply(text, LineEdits.enter(text, at, at, types, false));
    }

    /**
     * Enter right after a scene heading was typed: the parse at hand still knows the line as its first letter, which
     * it took for action. The heading starts a new paragraph all the same, where the list of characters opens.
     */
    @Test
    void aHeadingStartsANewParagraphBeforeItIsParsed() {
        String text = "Er geht.\n\nINT. KÜCHE - NACHT";
        Map<Integer, LineType> stale = Map.of(0, LineType.ACTION, 1, LineType.EMPTY, 2, LineType.ACTION);
        assertEquals(text + "\n\n", enter(text, text.length(), stale));
        String inAction = "Er geht.\nINT. ist ein Wort";
        assertEquals(inAction + "\n", enter(inAction, inAction.length(), Map.of(0, LineType.ACTION, 1,
                LineType.ACTION)), "in a paragraph of action it is no heading");
    }

    @Test
    void enterMakesAnEmptyLineBetweenElements() {
        assertEquals("INT. HOUSE\n\n", enter("INT. HOUSE", 10, Map.of()));
        assertEquals("He runs.\n\n", enter("He runs.", 8, Map.of()));
    }

    @Test
    void oneBreakWhereTheNextLineBelongsRightUnder() {
        assertEquals("\nJIM\n", enter("\nJIM", 4, Map.of()), "after a character, even before the parse");
        assertEquals("ROB\n(leise)\n", enter("ROB\n(leise)", 11, Map.of(0, LineType.CHARACTER)));
        assertEquals("Title: X\n", enter("Title: X", 8, Map.of()), "on the title page");
        assertEquals("A\n\n\n", enter("A\n\n", 2, Map.of()), "in an empty line");
        assertEquals("He runs.\n", enter("He runs.", 8, Map.of(0, LineType.ACTION)), "after action");
        String shift = "Hello.";
        assertEquals("Hello.\n", apply(shift, LineEdits.enter(shift, 6, 6, Map.of(), true)), "Umschalt+Enter");
    }

    @Test
    void theSelectedLinesMovePastOneLine() {
        String text = "a\nb\nc";
        ScriptEdits.Edit up = LineEdits.move(text, 2, 3, true, Map.of()).orElseThrow();
        assertEquals("b\na\nc", apply(text, up));
        assertEquals(0, up.selectionStart(), "the selection goes along");
        assertEquals(1, up.selectionEnd());
        ScriptEdits.Edit down = LineEdits.move(text, 2, 3, false, Map.of()).orElseThrow();
        assertEquals("a\nc\nb", apply(text, down));
        assertEquals(4, down.selectionStart());
        assertEquals(5, down.selectionEnd());
        assertEquals(Optional.empty(), LineEdits.move(text, 0, 1, true, Map.of()), "nothing above the first line");
    }

    @Test
    void aTakeMovesPastTheBlockBeforeOrAfterIt() {
        String text = "JIM\nHi.\n\nANNA\n(leise)\nHo.\n\nShe leaves.";
        Map<Integer, LineType> types = Map.of(0, LineType.CHARACTER, 3, LineType.CHARACTER);

        ScriptEdits.Edit up = LineEdits.move(text, 10, 10, true, types).orElseThrow(); // in "ANNA"
        assertEquals("ANNA\n(leise)\nHo.\n\nJIM\nHi.\n\nShe leaves.", apply(text, up));
        assertEquals(1, up.selectionStart());

        ScriptEdits.Edit down = LineEdits.move(text, 10, 10, false, types).orElseThrow();
        assertEquals("JIM\nHi.\n\nShe leaves.\n\nANNA\n(leise)\nHo.", apply(text, down));
        assertEquals(23, down.selectionStart(), "still after the A of ANNA");
    }

    @Test
    void withoutASelectionTheWholeBlockMovesWhateverLineTheCursorIsIn() {
        String text = "INT. HOUSE\n\nShe runs.\nShe falls.\n\nJIM\nHi.\n\nThe end.";
        Map<Integer, LineType> types = Map.of(5, LineType.CHARACTER, 6, LineType.DIALOGUE);

        ScriptEdits.Edit up = LineEdits.move(text, 23, 23, true, types).orElseThrow(); // in "She falls."
        assertEquals("She runs.\nShe falls.\n\nINT. HOUSE\n\nJIM\nHi.\n\nThe end.", apply(text, up));
        assertEquals(11, up.selectionStart(), "the cursor stays in its line");

        ScriptEdits.Edit down = LineEdits.move(text, 39, 39, false, types).orElseThrow(); // in "Hi.", the dialogue
        assertEquals("INT. HOUSE\n\nShe runs.\nShe falls.\n\nThe end.\n\nJIM\nHi.", apply(text, down));

        assertEquals(Optional.empty(), LineEdits.move(text, 0, 0, true, types), "the first block");
        assertEquals(Optional.empty(), LineEdits.move(text, 45, 45, false, types), "the last block");
    }

    @Test
    void severalEmptyLinesStayBetweenTheBlocks() {
        String text = "A\n\n\nB";
        assertEquals("B\n\n\nA", apply(text, LineEdits.move(text, 4, 4, true, Map.of()).orElseThrow()));
    }

    @Test
    void onTheTitlePageLinesMoveByThemselvesAndNoBlockGoesAheadOfIt() {
        String text = "Title: X\nAuthor: Y\n\nINT. HOUSE";
        Map<Integer, LineType> types = Map.of(0, LineType.TITLEPAGE_TITLE, 1, LineType.TITLEPAGE_CENTERED,
                3, LineType.HEADING);
        assertEquals("Author: Y\nTitle: X\n\nINT. HOUSE",
                apply(text, LineEdits.move(text, 12, 12, true, types).orElseThrow()));
        assertEquals(Optional.empty(), LineEdits.move(text, 22, 22, true, types));
        assertEquals(Optional.empty(), LineEdits.blockAt(text, 0, types), "the title page is not dragged");
    }

    @Test
    void aDraggedBlockGoesBeforeOrAfterTheBlockItIsDroppedOn() {
        String text = "A\n\nB1\nB2\n\nC\n\nD";
        LineEdits.Block b = LineEdits.blockAt(text, 3, Map.of()).orElseThrow();
        assertEquals(new LineEdits.Block(2, 3), b);

        assertEquals(OptionalInt.of(0), LineEdits.dropLine(text, b, 0, true, Map.of()), "upper half of A");
        assertEquals(OptionalInt.empty(), LineEdits.dropLine(text, b, 0, false, Map.of()), "after A: where it is");
        assertEquals(OptionalInt.empty(), LineEdits.dropLine(text, b, 5, true, Map.of()), "before C: where it is");
        assertEquals(OptionalInt.of(7), LineEdits.dropLine(text, b, 5, false, Map.of()), "after C");
        assertEquals(OptionalInt.of(7), LineEdits.dropLine(text, b, 6, true, Map.of()), "an empty line: before D");
        assertEquals(OptionalInt.of(8), LineEdits.dropLine(text, b, 7, false, Map.of()), "after the last block");

        ScriptEdits.Edit first = LineEdits.moveTo(text, b, 0);
        assertEquals("B1\nB2\n\nA\n\nC\n\nD", apply(text, first));
        assertEquals(0, first.selectionStart());
        ScriptEdits.Edit between = LineEdits.moveTo(text, b, 7);
        assertEquals("A\n\nC\n\nB1\nB2\n\nD", apply(text, between));
        assertEquals(6, between.selectionStart(), "the cursor at the start of the block");
        assertEquals("A\n\nC\n\nD\n\nB1\nB2", apply(text, LineEdits.moveTo(text, b, 8)));
    }

    @Test
    void theLastBlockTakesTheEmptyLinesBeforeItAndTheEndOfTheTextStays() {
        String text = "A\n\nB\n";
        LineEdits.Block b = LineEdits.blockAt(text, 2, Map.of()).orElseThrow();
        assertEquals("B\n\nA\n", apply(text, LineEdits.moveTo(text, b, 0)));
        LineEdits.Block a = LineEdits.blockAt(text, 0, Map.of()).orElseThrow();
        assertEquals(OptionalInt.of(4), LineEdits.dropLine(text, a, 3, true, Map.of()), "the empty last line");
        assertEquals("B\n\nA\n", apply(text, LineEdits.moveTo(text, a, 4)));
    }

    @Test
    void noBlockIsDroppedAheadOfTheTitlePage() {
        String text = "Title: X\n\nA\n\nB";
        Map<Integer, LineType> types = Map.of(0, LineType.TITLEPAGE_TITLE);
        LineEdits.Block b = LineEdits.blockAt(text, 4, types).orElseThrow();
        assertEquals(OptionalInt.of(2), LineEdits.dropLine(text, b, 0, true, types), "over the title page: after it");
    }
}
