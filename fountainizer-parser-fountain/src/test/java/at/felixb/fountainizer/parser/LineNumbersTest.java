package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineNumbers;
import at.felixb.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The numbers beside the lines of a parsed script: each kind counts on its own, a paragraph once. */
class LineNumbersTest {

    private static final String SCRIPT = """
            INT. A - DAY

            Jim sits.
            He waits.

            [[a note]]

            Ann comes in.

            CUT TO:

            INT. B - DAY #12A#

            > THE END <

            ~La la la
            ~La la lo

            JIM
            ~Sung in dialogue

            INT. C - DAY

            INT. D - DAY #I-1-A#

            INT. E - DAY
            """;

    /** "text = number" for each numbered line, in the order of the script. */
    private static List<String> numbered(Set<LineType> kinds) {
        ParserResult parsed = FountainParserFactory.create(new Options() {}).parse(SCRIPT);
        LineNumbers numbers = LineNumbers.of(parsed.content(), kinds);
        List<String> found = new ArrayList<>();
        for (Line line : parsed.content()) {
            numbers.of(line).ifPresent(number -> found.add(line.getText() + " = " + number));
        }
        return found;
    }

    @Test
    void everyKindCountsOnItsOwnAndAParagraphOnce() {
        assertEquals(List.of("INT. A - DAY = 1", "Jim sits. = 1", "Ann comes in. = 2", "CUT TO: = 1",
                        "INT. B - DAY = 12A", "THE END = 1", "La la la = 1", "INT. C - DAY = 13",
                        "INT. D - DAY = I-1-A", "INT. E - DAY = 14"),
                numbered(EnumSet.of(LineType.HEADING, LineType.ACTION, LineType.TRANSITION, LineType.CENTERED,
                        LineType.LYRICS)));
    }

    @Test
    void withoutNumberedScenesOnlyTheWrittenNumbersStay() {
        assertEquals(List.of("INT. B - DAY = 12A", "INT. D - DAY = I-1-A"), numbered(Set.of()));
        assertEquals(List.of("INT. B - DAY = 12A", "CUT TO: = 1", "INT. D - DAY = I-1-A").stream().sorted().toList(),
                numbered(Set.of(LineType.TRANSITION)).stream().sorted().toList());
    }
}
