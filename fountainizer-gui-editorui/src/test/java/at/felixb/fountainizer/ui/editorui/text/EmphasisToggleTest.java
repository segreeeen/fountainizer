package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.text.EmphasisScanner.Kind;
import at.felixb.fountainizer.ui.editorui.text.EmphasisToggle.Action;
import at.felixb.fountainizer.ui.editorui.text.EmphasisToggle;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Emphasis as a switch: on where it is off, off where it is on. */
class EmphasisToggleTest {

    /** Toggles like the toolbar: removes if the whole selection has it, else adds. [ and ] mark the selection. */
    private static String toggle(String marked, Kind kind) {
        int start = marked.indexOf('[');
        int end = marked.indexOf(']') - 1;
        String line = marked.replace("[", "").replace("]", "");
        Action action = EmphasisToggle.has(line, start, end, kind) ? Action.REMOVE : Action.ADD;
        EmphasisToggle.Result result = EmphasisToggle.apply(line, start, end, kind, action);
        return result.line().substring(0, result.selectionStart()) + "["
                + result.line().substring(result.selectionStart(), result.selectionEnd()) + "]"
                + result.line().substring(result.selectionEnd());
    }

    @Test
    void addsAroundTheSelection() {
        assertEquals("ein *[test]* hier", toggle("ein [test] hier", Kind.ITALIC));
        assertEquals("ein **[test]** hier", toggle("ein [test] hier", Kind.BOLD));
        assertEquals("ein _[test]_ hier", toggle("ein [test] hier", Kind.UNDERLINE));
    }

    @Test
    void removesWithOrWithoutTheMarkupSelected() {
        assertEquals("[test]", toggle("[*test*]", Kind.ITALIC));
        assertEquals("[test]", toggle("*[test]*", Kind.ITALIC));
        assertEquals("a [test] b", toggle("a **[test]** b", Kind.BOLD));
    }

    @Test
    void aPartTakenOutSplitsTheEmphasis() {
        assertEquals("*das ist* [ein] *test*", toggle("*das ist [ein] test*", Kind.ITALIC));
        assertEquals("[ein] *test*", toggle("*[ein] test*", Kind.ITALIC));
        assertEquals("*ein* [test]", toggle("*ein [test]*", Kind.ITALIC));
    }

    @Test
    void blanksAtTheEndsStayOutside() {
        assertEquals("*[test]* hier", toggle("[test ]hier", Kind.ITALIC));
        assertEquals("a *[b]* c", toggle("a[ b ]c", Kind.ITALIC));
    }

    @Test
    void addedNextToTheSameKindJoinsIt() {
        assertEquals("**was the ghost [of a thief, the usual] bait wasn't**",
                toggle("**was the ghost** [of a thief, the usual] **bait wasn't**", Kind.BOLD));
        assertEquals("*a [b]* c", toggle("*a* [b] c", Kind.ITALIC));
        assertEquals("a *[b] c*", toggle("a [b] *c*", Kind.ITALIC));
        // not across other text, and not with a different kind
        assertEquals("*a*, *[b]*", toggle("*a*, [b]", Kind.ITALIC));
        assertEquals("**a** *[b]*", toggle("**a** [b]", Kind.ITALIC));
    }

    @Test
    void partlyEmphasizedBecomesOneEmphasis() {
        assertEquals("*[das ist]*", toggle("[*das* ist]", Kind.ITALIC));
        assertEquals("*[das ist ein]* test", toggle("[*das* ist *ein*] test", Kind.ITALIC));
    }

    @Test
    void boldAndItalicCombine() {
        assertEquals("***[text]***", toggle("*[text]*", Kind.BOLD));
        assertEquals("**[text]**", toggle("***[text]***", Kind.ITALIC));
        assertEquals("*[text]*", toggle("***[text]***", Kind.BOLD));
        assertEquals("_*[text]*_", toggle("_[text]_", Kind.ITALIC));
    }

    @Test
    void nestedEmphasisIsKeptAsWritten() {
        assertEquals("**fett *[kursiv]* fett**", toggle("**fett [kursiv] fett**", Kind.ITALIC));
        assertEquals("**fett [kursiv] fett**", toggle("**fett *[kursiv]* fett**", Kind.ITALIC));
    }

    @Test
    void whatFountainCannotNestIsWrittenInSpans() {
        // italic over "fett kursiv" where only "fett" is bold: "***fett** kursiv*" would not be read
        String result = toggle("[**fett** kursiv]", Kind.ITALIC);
        assertEquals("***[fett*** *kursiv]*", result);
        String line = result.replace("[", "").replace("]", "");
        assertTrue(EmphasisToggle.has(line, 0, line.length(), Kind.ITALIC));
    }

    @Test
    void atTheCursor() {
        EmphasisToggle.Result empty = EmphasisToggle.atCursor("ab", 1, Kind.BOLD);
        assertEquals("a****b", empty.line());
        assertEquals(3, empty.selectionStart());
        assertEquals("ein test", EmphasisToggle.atCursor("ein *test*", 6, Kind.ITALIC).line());
        assertEquals("*ein* test", EmphasisToggle.atCursor("*ein* *test*", 10, Kind.ITALIC).line());
    }

    @Test
    void kindsAtTheCursorAndTheSelection() {
        assertEquals(EnumSet.of(Kind.BOLD), EmphasisToggle.kindsAt("**fett** x", 4, 4));
        assertEquals(EnumSet.noneOf(Kind.class), EmphasisToggle.kindsAt("**fett** x", 10, 10));
        assertEquals(EnumSet.of(Kind.BOLD, Kind.ITALIC), EmphasisToggle.kindsAt("***a b***", 0, 9));
        assertEquals(EnumSet.of(Kind.ITALIC), EmphasisToggle.kindsAt("***a*** *b*", 0, 11));
        assertFalse(EmphasisToggle.hasText("a   b", 1, 4));
    }
}
