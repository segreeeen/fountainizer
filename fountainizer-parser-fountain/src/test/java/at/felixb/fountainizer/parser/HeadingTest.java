package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Scene headings (https://fountain.io/syntax#scene-headings): INT, EXT, EST, INT./EXT, INT/EXT or I/E, followed by
 * a dot or a space, case-insensitive. A single leading period followed by a letter or digit forces a heading.
 */
class HeadingTest {

    /** Parses "Action.\n\n" + heading + "\n\nMore action." and returns the heading line. */
    private static Line heading(String text) {
        return FountainParserFactory.create(new TestOptions()).parse("Action.\n\n" + text + "\n\nMore action.")
                .content().get(2);
    }

    private static void assertHeading(String text, HeadingType type) {
        Line l = heading(text);
        assertEquals(LineType.HEADING, l.getLineType(), text);
        assertEquals(type, l.getHeadingType(), text);
    }

    @Test
    void prefixesWithDot() {
        assertHeading("INT. HOUSE - DAY", HeadingType.INT);
        assertHeading("EXT. GARDEN - DAY", HeadingType.EXT);
        assertHeading("EST. CITY", HeadingType.EST);
        assertHeading("INT./EXT. CAR - MOVING", HeadingType.INT_EXT);
        assertHeading("I/E. BOAT", HeadingType.INT_EXT);
    }

    @Test
    void prefixesWithSpace() {
        assertHeading("INT HOUSE - DAY", HeadingType.INT);
        assertHeading("EXT GARDEN - DAY", HeadingType.EXT);
        assertHeading("EST CITY", HeadingType.EST);
        assertHeading("INT/EXT CAR - MOVING", HeadingType.INT_EXT);
        assertHeading("I/E BOAT", HeadingType.INT_EXT);
    }

    @Test
    void caseInsensitive() {
        assertHeading("ext. brick's pool - day", HeadingType.EXT);
        assertHeading("Int. House - Day", HeadingType.INT);
    }

    @Test
    void wordsStartingWithAPrefixAreNoHeading() {
        assertEquals(LineType.ACTION, heading("Interesting things happen.").getLineType());
        assertEquals(LineType.ACTION, heading("External forces.").getLineType());
        assertEquals(LineType.ACTION, heading("Establishing shot of nothing.").getLineType());
    }

    @Test
    void forcedHeadingLosesItsPeriod() {
        Line l = heading(".FLASHBACK");
        assertEquals(LineType.HEADING, l.getLineType());
        assertEquals(HeadingType.CUSTOM, l.getHeadingType());
        assertEquals("FLASHBACK", l.getText());
    }

    @Test
    void periodWithoutLetterOrDigitIsNoHeading() {
        assertEquals(LineType.ACTION, heading("...and then nothing.").getLineType());
        assertEquals("...and then nothing.", heading("...and then nothing.").getText());
    }

    @Test
    void headingNeedsAnEmptyLineBefore() {
        Line l = FountainParserFactory.create(new TestOptions()).parse("Action.\nINT. HOUSE - DAY\n\nMore.")
                .content().get(1);
        assertEquals(LineType.ACTION, l.getLineType());
    }
}
