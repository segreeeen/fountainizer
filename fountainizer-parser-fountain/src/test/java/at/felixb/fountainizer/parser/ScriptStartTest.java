package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The start of a script (without title page) counts as an empty line before the first line. */
class ScriptStartTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new TestOptions()).parse(text).content();
    }

    @Test
    void firstLineCanBeHeading() {
        assertEquals(LineType.HEADING, parse("INT. HOUSE - DAY\n\nSome action.").get(0).getLineType());
    }

    @Test
    void firstLineCanBeCharacter() {
        Content c = parse("ALICE\nHello.");
        assertEquals(LineType.CHARACTER, c.get(0).getLineType());
        assertEquals(LineType.DIALOGUE, c.get(1).getLineType());
    }

    @Test
    void fadeInAtStartIsNotACharacter() {
        Content c = parse("FADE IN:\n\nINT. HOUSE - DAY");
        assertEquals(LineType.ACTION, c.get(0).getLineType());
        assertEquals(LineType.HEADING, c.get(2).getLineType());
    }

    @Test
    void commentBeforeFirstLineDoesNotMatter() {
        assertEquals(LineType.HEADING, parse("/* note */\nINT. HOUSE - DAY\n\nSome action.").get(1).getLineType());
    }
}
