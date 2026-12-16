package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The Fountainizer dialect counts lyrics. */
class LyricsTest {

    private static ParserResult parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text);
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

    private static List<LineType> bodyTypes(ParserResult r) {
        List<LineType> types = new ArrayList<>();
        for (int i = 0; i < r.content().getLineCount(); i++) {
            types.add(r.content().get(i).getLineType());
        }
        return types;
    }

}
