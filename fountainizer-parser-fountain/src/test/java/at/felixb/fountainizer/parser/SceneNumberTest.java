package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The number at the end of a scene heading (https://fountain.io/syntax#scene-headings): #12A#. */
class SceneNumberTest {

    private static Line line(String text) {
        return FountainParserFactory.create(new TestOptions()).parse("Action.\n\n" + text + "\n\nMore action.")
                .content().get(2);
    }

    private static void assertNumber(String written, String heading, String number) {
        Line l = line(written);
        assertEquals(LineType.HEADING, l.getLineType(), written);
        assertEquals(heading, l.getText(), written);
        assertEquals(Optional.ofNullable(number), l.getSceneNumber(), written);
    }

    @Test
    void theNumberIsTakenOutOfTheHeading() {
        assertNumber("INT. HOUSE - DAY #1#", "INT. HOUSE - DAY", "1");
        assertNumber("INT. HOUSE - DAY #12A#", "INT. HOUSE - DAY", "12A");
        assertNumber("EXT. GARDEN - NIGHT #I-1-A#", "EXT. GARDEN - NIGHT", "I-1-A");
        assertNumber("INT. KÜCHE - TAG #110.#", "INT. KÜCHE - TAG", "110.");
        assertNumber("INT. HOUSE - DAY#5#", "INT. HOUSE - DAY", "5");
        assertNumber(".FLASHBACK #3#", "FLASHBACK", "3");
    }

    @Test
    void withoutANumberAtTheEndTheHeadingStaysAsItIs() {
        assertNumber("INT. HOUSE - DAY", "INT. HOUSE - DAY", null);
        assertNumber("INT. ROOM #4 - DAY", "INT. ROOM #4 - DAY", null);
        assertNumber("INT. ROOM #4# - DAY", "INT. ROOM #4# - DAY", null);
        assertNumber("INT. HOUSE - DAY #1 2#", "INT. HOUSE - DAY #1 2#", null);
    }

    @Test
    void otherLinesHaveNoSceneNumber() {
        Line action = FountainParserFactory.create(new TestOptions()).parse("He wins #1#.").content().get(0);
        assertEquals(LineType.ACTION, action.getLineType());
        assertEquals("He wins #1#.", action.getText());
        assertEquals(Optional.empty(), action.getSceneNumber());
    }
}
