package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The numbers the parser gives the lines of a script: each kind counts on its own, a paragraph once. */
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

    /** "text = number" for each line with a number, in the order of the script. */
    private static List<String> numbered() {
        ParserResult parsed = FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(SCRIPT);
        List<String> found = new ArrayList<>();
        for (Line line : parsed.content()) {
            line.getNumber().ifPresent(number -> found.add(line.getText() + " = " + number));
        }
        return found;
    }

    @Test
    void everyKindCountsOnItsOwnAndAParagraphOnce() {
        assertEquals(List.of("INT. A - DAY = 1", "Jim sits. = 1", "Ann comes in. = 2", "CUT TO: = 1",
                        "INT. B - DAY = 12A", "THE END = 1", "La la la = 1", "JIM = 1", "INT. C - DAY = 13",
                        "INT. D - DAY = I-1-A", "INT. E - DAY = 14"),
                numbered());
    }
}
