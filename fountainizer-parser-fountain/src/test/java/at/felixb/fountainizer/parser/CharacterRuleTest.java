package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Fountain: a character is a line entirely in uppercase, with an empty line before it and without an empty line
 * after it (https://fountain.io/syntax#charater). Forced (@) and known names are characters regardless.
 */
class CharacterRuleTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new Options() {}).parse(text).content();
    }

    @Test
    void uppercaseLineFollowedByTextIsCharacter() {
        Content c = parse("Some action.\n\nBOB\nHi.");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals(LineType.DIALOGUE, c.get(3).getLineType());
    }

    @Test
    void uppercaseLineFollowedByEmptyLineIsAction() {
        Content c = parse("Some action.\n\nTHE BEAST.\n\nIt roars.");
        assertEquals(LineType.ACTION, c.get(2).getLineType());
    }

    @Test
    void uppercaseLastLineIsAction() {
        Content c = parse("Some action.\n\nTHE END");
        assertEquals(LineType.ACTION, c.get(2).getLineType());
    }

    @Test
    void lineEndingWithAColonIsAction() {
        Content c = parse("Some action.\n\nFADE IN:\nA RIVER.");
        assertEquals(LineType.ACTION, c.get(2).getLineType());
        assertEquals(LineType.ACTION, c.get(3).getLineType());
    }

    @Test
    void lineEndingWithAColonInEmphasisIsAction() {
        Content c = parse("Some action.\n\n**FADE IN:**\naha");
        assertEquals(LineType.ACTION, c.get(2).getLineType());
    }

    @Test
    void forcedCharacterNeedsNoTextAfter() {
        Content c = parse("Some action.\n\n@McCLANE\n\nSome action.");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
    }
}
