package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.ui.editorui.text.EmphasisScanner.Kind;
import at.hsol.fountainizer.ui.editorui.text.ScriptEdits.LineMark;
import at.hsol.fountainizer.ui.editorui.text.ScriptEdits;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The toolbar's changes on the whole text (spec, 4.12). « and » mark the selection, | the cursor. */
class ScriptEditsTest {

    private static String run(String marked, BiFunction<String, int[], ScriptEdits.Edit> edit) {
        int cursor = marked.indexOf('|');
        int start = cursor >= 0 ? cursor : marked.indexOf('«');
        int end = cursor >= 0 ? cursor : marked.indexOf('»') - 1;
        String text = marked.replace("«", "").replace("»", "").replace("|", "");
        ScriptEdits.Edit e = edit.apply(text, new int[]{start, end});
        if (e == null) {
            return marked;
        }
        String changed = text.substring(0, e.from()) + e.replacement() + text.substring(e.to());
        if (e.selectionStart() == e.selectionEnd()) {
            return changed.substring(0, e.selectionStart()) + "|" + changed.substring(e.selectionStart());
        }
        return changed.substring(0, e.selectionStart()) + "«" + changed.substring(e.selectionStart(),
                e.selectionEnd()) + "»" + changed.substring(e.selectionEnd());
    }

    private static String emphasis(String marked, Kind kind) {
        return run(marked, (text, s) -> ScriptEdits.toggleEmphasis(text, s[0], s[1], kind).orElseThrow());
    }

    private static String around(String marked, String open, String close) {
        return run(marked, (text, s) -> ScriptEdits.toggleAround(text, s[0], s[1], open, close));
    }

    private static String mark(String marked, LineMark mark) {
        return run(marked, (text, s) -> ScriptEdits.toggleLineMark(text, s[0], s[1], mark));
    }

    @Test
    void emphasisLineByLine() {
        assertEquals("Ein *«Satz.*\n*Und noch einer»*.", emphasis("Ein «Satz.\nUnd noch einer».", Kind.ITALIC));
        assertEquals("«Satz.\nUnd noch einer».", emphasis("«*Satz.*\n*Und noch einer*».", Kind.ITALIC));
        // a line that has it and one that does not: all of it gets it
        assertEquals("*«Satz.*\n*Und»*", emphasis("«*Satz.*\nUnd»", Kind.ITALIC));
    }

    @Test
    void emphasisAtTheCursor() {
        assertEquals("ab**|**c", emphasis("ab|c", Kind.BOLD));
        assertEquals("ein te|st", emphasis("ein *te|st*", Kind.ITALIC));
    }

    @Test
    void onlyBlanksSelectedChangesNothing() {
        assertEquals(Optional.empty(), ScriptEdits.toggleEmphasis("a   b", 1, 4, Kind.BOLD));
    }

    @Test
    void notesAndBoneyardAroundTheSelection() {
        assertEquals("Text [[«Idee»]] mehr", around("Text «Idee» mehr", "[[", "]]"));
        assertEquals("Text «Idee» mehr", around("Text [[«Idee»]] mehr", "[[", "]]")); // marks not selected
        assertEquals("Text «Idee» mehr", around("Text «[[Idee]]» mehr", "[[", "]]")); // marks selected
        assertEquals("a /*«b\nc»*/ d", around("a «b\nc» d", "/*", "*/"));
        assertEquals("a «b\nc» d", around("a /*«b\nc»*/ d", "/*", "*/"));
        assertEquals("a [[|]] b", around("a | b", "[[", "]]"));
        assertEquals("a Id|ee b", around("a [[Id|ee]] b", "[[", "]]"));
        assertEquals("[[x]] a [[|]]", around("[[x]] a |", "[[", "]]"));
    }

    @Test
    void forcedElementsForTheLines() {
        assertEquals(".INT|ERIOR", mark("INT|ERIOR", LineMark.HEADING));
        assertEquals("INT|ERIOR", mark(".INT|ERIOR", LineMark.HEADING));
        assertEquals("@McCL|ANE", mark("McCL|ANE", LineMark.CHARACTER));
        assertEquals("> SCHNITT A|UF:", mark("SCHNITT A|UF:", LineMark.TRANSITION));
        assertEquals("SCHNITT A|UF:", mark("> SCHNITT A|UF:", LineMark.TRANSITION));
        assertEquals("> ENDE| <", mark("ENDE|", LineMark.CENTERED));
        assertEquals("EN|DE", mark("> EN|DE <", LineMark.CENTERED));
        assertEquals("~La la| la", mark("La la| la", LineMark.LYRICS));
        // another forced element is replaced
        assertEquals(".BOB|", mark("@BOB|", LineMark.HEADING));
        // over several lines, empty lines stay
        assertEquals("~«Eins\n\n~Zwei»", mark("«Eins\n\nZwei»", LineMark.LYRICS));
        assertEquals("«Eins\n\nZwei»", mark("«~Eins\n\n~Zwei»", LineMark.LYRICS));
    }

    @Test
    void pageBreakAsALineOfItsOwn() {
        assertEquals("Text\n===|\nmehr", run("Te|xt\nmehr", (t, s) -> ScriptEdits.togglePageBreak(t, s[0])));
        assertEquals("a\n===|\nb", run("a\n|\nb", (t, s) -> ScriptEdits.togglePageBreak(t, s[0])));
        assertEquals("a\n|b", run("a\n==|=\nb", (t, s) -> ScriptEdits.togglePageBreak(t, s[0])));
    }
}
