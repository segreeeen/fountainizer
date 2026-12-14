package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is numbered, how names are set apart and the joined empty lines are kept in the script and printed. */
class ScriptOptionsPrintTest {

    private static final ScriptOptions CHOSEN = ScriptOptions.DEFAULTS.withPrint(
            Set.of(LineType.HEADING, LineType.ACTION), Set.of(TextEmphasis.BOLD, TextEmphasis.UNDERLINE), true);

    @Test
    void theyAreWrittenInWordsAndReadBack() {
        assertEquals("numbered scenes action, character names bold underlined, single blank lines", CHOSEN.format());
        assertEquals(CHOSEN, ScriptOptions.parse(CHOSEN.format()));
        assertEquals("", ScriptOptions.DEFAULTS.format());
    }

    @Test
    void theyGoIntoTheOptionsOfThePrint() {
        Options options = CHOSEN.applyTo(new Options() { });
        assertEquals(EnumSet.of(LineType.HEADING, LineType.ACTION, LineType.CHARACTER), options.numbered());
        assertTrue(options.printTakeNumber());
        assertEquals(EnumSet.of(TextEmphasis.BOLD, TextEmphasis.UNDERLINE), options.characterStyle());
        Options withoutTakes = new ScriptOptions(true, true, Options.SortMode.BY_NAME, false, true, "")
                .applyTo(new Options() { });
        assertFalse(withoutTakes.printTakeNumber());
    }

    @Test
    void theTextIsJoinedOnlyIfChosen() {
        assertEquals("A.\n\nB.\n", CHOSEN.printedText("A.\n\n\n\nB.\n"));
        assertEquals("A.\n\n\n\nB.\n", ScriptOptions.DEFAULTS.printedText("A.\n\n\n\nB.\n"));
    }

    @Test
    void theExportKeepsThem() {
        ExportSettings settings = ExportSettings.of(true, false, CHOSEN, false);
        assertEquals(CHOSEN, settings.scriptOptions());
    }
}
