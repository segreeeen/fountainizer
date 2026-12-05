package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Lines starting with ~ are lyrics (https://fountain.io/syntax#lyrics); the ~ is markup and not printed. */
class LyricsTest {

    private static ParserResult parse(String text) {
        return FountainParserFactory.create(new Options() {}).parse(text);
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
}
