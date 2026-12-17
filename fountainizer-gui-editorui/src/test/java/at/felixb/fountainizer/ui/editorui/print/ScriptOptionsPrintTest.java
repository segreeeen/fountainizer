package at.felixb.fountainizer.ui.editorui.print;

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
            Set.of(LineType.HEADING, LineType.CHARACTER, LineType.ACTION),
            Set.of(TextEmphasis.BOLD, TextEmphasis.UNDERLINE), true);

    @Test
    void theyAreWrittenInWordsAndReadBack() {
        assertEquals("numbered scenes action, character names bold underlined, single blank lines", CHOSEN.format());
        assertEquals(CHOSEN, ScriptOptions.parse(CHOSEN.format()));
        assertEquals("", ScriptOptions.DEFAULTS.format());
    }

    @Test
    void theyGoIntoTheOptionsOfThePrint() {
        PrintOptions options = CHOSEN.toOptions();
        assertEquals(EnumSet.of(LineType.HEADING, LineType.ACTION, LineType.CHARACTER), options.numbered());
        assertTrue(options.printTakeNumber());
        assertEquals(EnumSet.of(TextEmphasis.BOLD, TextEmphasis.UNDERLINE), options.characterStyle());
        PrintOptions withoutTakes = new ScriptOptions(true, true, CharacterOrder.BY_NAME, false, true, "")
                .toOptions();
        assertFalse(withoutTakes.printTakeNumber());
    }

    @Test
    void emptyLinesAreJoinedOnlyIfChosenAndNotInThePreview() {
        assertTrue(CHOSEN.toOptions().singleBlankLines());
        assertFalse(ScriptOptions.DEFAULTS.toOptions().singleBlankLines());
        assertFalse(CHOSEN.forPreview().toOptions().singleBlankLines());
    }

    @Test
    void theExportKeepsThem() {
        ExportSettings settings = ExportSettings.of(true, false, CHOSEN, false);
        assertEquals(CHOSEN, settings.scriptOptions());
    }

    @Test
    void markedCharactersWithTheirColoursAreReadBackInTheirOrder() {
        java.util.Map<String, at.felixb.fountainizer.core.api.types.Rgb> marks = new java.util.LinkedHashMap<>();
        marks.put("YOUNG EDWARD", at.felixb.fountainizer.ui.editorui.common.Colour.of("#123456"));
        marks.put("ANNA", MarkColours.PALETTE.getFirst());
        ScriptOptions options = ScriptOptions.DEFAULTS.withMarks(marks, true);
        assertEquals("mark YOUNG EDWARD #123456, mark ANNA #fff59d, one script per character", options.format());
        ScriptOptions read = ScriptOptions.parse(options.format());
        assertEquals(options, read);
        assertEquals(java.util.List.of("YOUNG EDWARD", "ANNA"), java.util.List.copyOf(read.marks().keySet()));
    }

    @Test
    void aMarkWithoutAColourGetsTheNextFreeOne() {
        ScriptOptions read = ScriptOptions.parse("mark ANNA, mark BEN #zzz, highlight KÖNIG");
        assertEquals(java.util.List.of(MarkColours.PALETTE.get(0), MarkColours.PALETTE.get(1),
                MarkColours.PALETTE.get(2)), java.util.List.copyOf(read.marks().values()));
        assertEquals(java.util.List.of("ANNA", "BEN", "KÖNIG"), java.util.List.copyOf(read.marks().keySet()));
    }

    @Test
    void theNextColourIsTheFirstFreeOne() {
        assertEquals(MarkColours.PALETTE.get(1), MarkColours.next(java.util.List.of(MarkColours.PALETTE.get(0))));
        assertEquals(MarkColours.PALETTE.get(0), MarkColours.next(java.util.List.of(MarkColours.PALETTE.get(1))));
        assertEquals(MarkColours.PALETTE.get(0), MarkColours.next(MarkColours.PALETTE));
    }
}
