package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Sections ({@code # Act 1}), synopses ({@code = …}) and forced action ({@code !}), as Fountain describes them
 * (https://fountain.io/syntax#sections-synopses, https://fountain.io/syntax#action).
 */
class SectionSynopsisTest {

    private static Line line(String script, int index) {
        return FountainParserFactory.create().parse(script).content().get(index);
    }

    private static String typeAndText(Line line) {
        return line.getLineType() + ":" + line.getText();
    }

    @Test
    void aLineStartingWithHashesIsASectionOfThatLevel() {
        String script = "# Act 1\n\n## Arrival\n\n#Act 2\n";
        assertEquals("SECTION:Act 1", typeAndText(line(script, 0)));
        assertEquals(1, line(script, 0).getSectionLevel());
        assertEquals("SECTION:Arrival", typeAndText(line(script, 2)));
        assertEquals(2, line(script, 2).getSectionLevel());
        assertEquals("SECTION:Act 2", typeAndText(line(script, 4)));
        assertEquals(1, line(script, 4).getSectionLevel());
    }

    @Test
    void otherLinesHaveNoSectionLevel() {
        assertEquals(0, line("Jim sits.", 0).getSectionLevel());
    }

    @Test
    void aSceneNumberAtTheEndOfAHeadingIsNoSection() {
        Line heading = line("INT. HOUSE - DAY #12#\n\nJim sits.", 0);
        assertEquals("HEADING:INT. HOUSE - DAY", typeAndText(heading));
        assertEquals(Optional.of("12"), heading.getSceneNumber());
    }

    @Test
    void aLineStartingWithAnEqualsSignIsASynopsis() {
        assertEquals("SYNOPSIS:Jim comes home.", typeAndText(line("= Jim comes home.", 0)));
        assertEquals("SYNOPSIS:Jim comes home.", typeAndText(line("Jim sits.\n=Jim comes home.", 1)));
    }

    @Test
    void threeEqualsSignsStayAPageBreak() {
        assertEquals(LineType.PAGEBREAK, line("Jim sits.\n\n===\n\nJim stands.", 2).getLineType());
    }

    @Test
    void anExclamationMarkForcesActionAndIsNotPrinted() {
        assertEquals("ACTION:JIM", typeAndText(line("Jim sits.\n\n!JIM\nHello.", 2)));
        assertEquals("ACTION:INT. NO SCENE", typeAndText(line("Jim sits.\n\n!INT. NO SCENE\n\nJim stands.", 2)));
        assertEquals("ACTION:CUT TO:", typeAndText(line("Jim sits.\n\n!CUT TO:\n\nJim stands.", 2)));
    }

    @Test
    void forcedActionEndsADialogue() {
        ParserResult parsed = FountainParserFactory.create().parse("JIM\nHello.\n!He leaves.");
        assertEquals(LineType.DIALOGUE, parsed.content().get(1).getLineType());
        assertEquals("ACTION:He leaves.", typeAndText(parsed.content().get(2)));
    }

    @Test
    void theMarksOfFountainComeBeforeTheRulesOfExtensions() {
        CustomLineType any = CustomLineTypeBuilder.lineType("all.any", "Any").build();
        ParserExtension greedy = ParserExtensionBuilder.extension("all").lineType(any)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, l -> Optional.of(l.match(any, 0))).build();
        List<LineType> types = new ArrayList<>();
        for (Line l : FountainParserFactory.create(List.of(greedy)).parse("# Act 1\n\n= About\n\n!Action\n\nOther")
                .content()) {
            types.add(l.getLineType());
        }
        assertEquals(List.of(LineType.SECTION, LineType.EMPTY, LineType.SYNOPSIS, LineType.EMPTY, LineType.ACTION,
                LineType.EMPTY, LineType.CUSTOM), types);
    }
}
