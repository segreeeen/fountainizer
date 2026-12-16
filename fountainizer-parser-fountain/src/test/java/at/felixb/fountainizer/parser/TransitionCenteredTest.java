package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The markup characters of transitions (">") and centered text ("> <") leave no spaces behind. The end of the script
 * counts as an empty line, so the last line can be a transition.
 */
class TransitionCenteredTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new TestOptions()).parse(text).content();
    }

    @Test
    void forcedTransitionHasNoLeadingSpace() {
        Content c = parse("Some action.\n\n> FADE OUT.\n\nMore action.");
        assertEquals(LineType.TRANSITION, c.get(2).getLineType());
        assertEquals("FADE OUT.", c.get(2).getText());
    }

    @Test
    void transitionAtTheEndOfTheScript() {
        assertEquals(LineType.TRANSITION, parse("Some action.\n\nCUT TO:").get(2).getLineType());
        assertEquals(LineType.TRANSITION, parse("Some action.\n\nCUT TO:\n\n").get(2).getLineType());
        assertEquals(LineType.TRANSITION, parse("Some action.\n\n> FADE OUT.").get(2).getLineType());
    }

    @Test
    void transitionNeedsAnEmptyLineAfter() {
        assertNotEquals(LineType.TRANSITION, parse("Some action.\n\nCUT TO:\nMore action.").get(2).getLineType());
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
