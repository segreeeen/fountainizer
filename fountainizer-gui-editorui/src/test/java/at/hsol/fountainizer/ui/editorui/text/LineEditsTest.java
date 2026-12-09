package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.ui.editorui.text.LineEdits;
import at.hsol.fountainizer.ui.editorui.text.ScriptEdits;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Enter starts a new element (spec, 4.38); lines and takes move (4.39). */
class LineEditsTest {

    private static String apply(String text, ScriptEdits.Edit edit) {
        return text.substring(0, edit.from()) + edit.replacement() + text.substring(edit.to());
    }

    private static String enter(String text, int at, Map<Integer, LineType> types) {
        return apply(text, LineEdits.enter(text, at, at, types, false));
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
        String shift = "Hello.";
        assertEquals("Hello.\n", apply(shift, LineEdits.enter(shift, 6, 6, Map.of(), true)), "Umschalt+Enter");
    }

    @Test
    void aLineMoves() {
        String text = "a\nb\nc";
        ScriptEdits.Edit up = LineEdits.move(text, 3, 3, true, Map.of()).orElseThrow();
        assertEquals("b\na\nc", apply(text, up));
        assertEquals(1, up.selectionStart(), "the cursor goes along");
        ScriptEdits.Edit down = LineEdits.move(text, 2, 3, false, Map.of()).orElseThrow();
        assertEquals("a\nc\nb", apply(text, down));
        assertEquals(4, down.selectionStart());
        assertEquals(5, down.selectionEnd());
        assertEquals(Optional.empty(), LineEdits.move(text, 0, 0, true, Map.of()), "nothing above the first line");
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
}
