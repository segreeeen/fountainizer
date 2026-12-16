package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Fountain's marks at the start of a line ({@code !}, {@code #}, {@code =}) also hold in the Fountainizer dialect. */
class MarkedLinesTest {

    private static ParserResult parse(String script) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(script);
    }

    @Test
    void forcedActionIsNoGermanTransition() {
        Line line = parse("Jim sitzt.\n\n!SCHNITT ZU:\n\nJim steht.").content().get(2);
        assertEquals(LineType.ACTION, line.getLineType());
        assertEquals("SCHNITT ZU:", line.getText());
    }

    @Test
    void forcedActionIsNoKnownName() {
        ParserResult parsed = parse("JIM\nHallo.\n\n!JIM\nsitzt.");
        assertEquals(LineType.ACTION, parsed.content().get(3).getLineType());
        assertEquals(LineType.ACTION, parsed.content().get(4).getLineType());
    }

    @Test
    void sectionsAndSynopsesAreNeitherCountedAsActionNorNumbered() {
        ParserResult parsed = parse("# Akt 1\n\n= Worum es geht\n\nJim sitzt.\n");
        assertEquals(1, parsed.metaData().getAction());
        assertEquals(Optional.empty(), parsed.content().get(0).getNumber());
        assertEquals(Optional.empty(), parsed.content().get(2).getNumber());
        assertEquals(Optional.of("1"), parsed.content().get(4).getNumber());
    }
}
