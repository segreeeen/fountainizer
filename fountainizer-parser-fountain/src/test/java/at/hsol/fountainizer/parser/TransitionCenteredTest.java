package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The markup characters of transitions (">") and centered text ("> <") leave no spaces behind. */
class TransitionCenteredTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new Options() {}).parse(text).content();
    }

    @Test
    void forcedTransitionHasNoLeadingSpace() {
        Content c = parse("Some action.\n\n> FADE OUT.\n\nMore action.");
        assertEquals(LineType.TRANSITION, c.get(2).getLineType());
        assertEquals("FADE OUT.", c.get(2).getText());
    }

    @Test
    void centeredTextHasNoSurroundingSpaces() {
        Content c = parse("Some action.\n\n> THE END <");
        assertEquals(LineType.CENTERED, c.get(2).getLineType());
        assertEquals("THE END", c.get(2).getText());
    }

    @Test
    void centeredTextKeepsItsCase() {
        Content c = parse("Some action.\n\n>Das Ende<");
        assertEquals(LineType.CENTERED, c.get(2).getLineType());
        assertEquals("Das Ende", c.get(2).getText());
    }
}
