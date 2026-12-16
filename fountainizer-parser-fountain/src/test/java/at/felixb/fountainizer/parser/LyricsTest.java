package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lines starting with ~ are lyrics (https://fountain.io/syntax#lyrics); the ~ is markup and not printed. */
class LyricsTest {

    private static ParserResult parse(String text) {
        return FountainParserFactory.create(new TestOptions()).parse(text);
    }

    @Test
    void tildeLinesAreLyricsWithoutTilde() {
        ParserResult r = parse("Some action.\n\n~Singing a song\n~ with two lines");
        assertEquals(LineType.LYRICS, r.content().get(2).getLineType());
        assertEquals("Singing a song", r.content().get(2).getText());
        assertEquals(LineType.LYRICS, r.content().get(3).getLineType());
        assertEquals("with two lines", r.content().get(3).getText());
        assertEquals(2, r.metaData().getLyrics());
    }

    @Test
    void tildeInsideTextIsNotLyrics() {
        ParserResult r = parse("Some action.\n\nAbout ~ 5 minutes later.");
        assertEquals(LineType.ACTION, r.content().get(2).getLineType());
        assertEquals("About ~ 5 minutes later.", r.content().get(2).getText());
    }

    private static List<LineType> bodyTypes(ParserResult r) {
        List<LineType> types = new ArrayList<>();
        for (int i = 0; i < r.content().getLineCount(); i++) {
            types.add(r.content().get(i).getLineType());
        }
        return types;
    }

    @Test
    void dialogueContinuesAfterLyrics() {
        ParserResult r = parse("Some action.\n\nALICE\n~Singing a song\n~with two lines\nAnd then she speaks.");
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.CHARACTER, LineType.LYRICS, LineType.LYRICS,
                LineType.DIALOGUE), bodyTypes(r));
    }

    @Test
    void dialogueAndParentheticalAroundLyrics() {
        ParserResult r = parse("Some action.\n\nALICE\nShe starts.\n~La la la\n(softly)\nAnd stops.");
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.CHARACTER, LineType.DIALOGUE, LineType.LYRICS,
                LineType.PARENTHETICAL, LineType.DIALOGUE), bodyTypes(r));
    }

    @Test
    void textAfterStandaloneLyricsStaysAction() {
        ParserResult r = parse("Some action.\n~La la la\nMore action.");
        assertEquals(List.of(LineType.ACTION, LineType.LYRICS, LineType.ACTION), bodyTypes(r));
    }

    @Test
    void lyricsInsideDualDialogueAreMarked() {
        ParserResult r = parse("Some action.\n\nALICE\n~La la la\nLeft side.\n\nBOB ^\n~Lo lo lo\nRight side.\n\nAfter.");
        for (int i = 2; i <= 9; i++) {
            if (r.content().get(i).getLineType() != LineType.EMPTY) {
                assertTrue(r.content().get(i).isDualDialogue(), "line " + i + " should be dual");
            }
        }
        assertFalse(r.content().get(10).isDualDialogue()); // "After."
    }
}
