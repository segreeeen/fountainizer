package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.ui.editorui.editor.TakeNumbers;
import at.felixb.fountainizer.ui.editorui.script.ScriptProcessor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** The take numbers beside the editor: those of the character lines, as the preview prints them. */
class TakeNumbersTest {

    private static final String SCRIPT = "INT. HAUS - TAG\n\nANNA\nHallo.\n\nBOB\nNa?\n\nANNA\nGut.";

    private static Content parse(String text) {
        return new ScriptProcessor().process(text).parsed().content();
    }

    @Test
    void everyCharacterLineHasTheNumberOfItsTake() {
        assertArrayEquals(new int[] {0, 0, 1, 0, 0, 2, 0, 0, 3, 0}, TakeNumbers.of(parse(SCRIPT), 10, true));
    }

    @Test
    void noneWhenTheScriptPrintsNone() {
        assertArrayEquals(new int[10], TakeNumbers.of(parse(SCRIPT), 10, false));
    }
}
