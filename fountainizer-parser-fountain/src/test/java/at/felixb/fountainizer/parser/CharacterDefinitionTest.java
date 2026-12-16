package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Character lines like "ROBERT = ROB = R" define abbreviations; only the name may end up in the text. */
class CharacterDefinitionTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new TestOptions()).parse(text).content();
    }

    @Test
    void definitionIsRemovedFromText() {
        Content c = parse("Some action.\n\nROBERT = ROB = R\nHello.\n\nROB\nHi.");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals("ROBERT", c.get(2).getText());
        assertEquals("ROBERT", c.get(5).getText()); // abbreviation still resolves
    }

    @Test
    void definitionsInMultiCharacterLine() {
        assertEquals("ALICE + BOB", ParserMetaData.withoutDefinitions("ALICE = A + BOB"));
        assertEquals("ALICE + BOB", ParserMetaData.withoutDefinitions("ALICE = A + BOB = B"));
    }

    @Test
    void textWithoutDefinitionIsUnchanged() {
        assertEquals("ALICE+BOB", ParserMetaData.withoutDefinitions("ALICE+BOB"));
        assertEquals("ROBERT (V.O.)", ParserMetaData.withoutDefinitions("ROBERT (V.O.)"));
    }
}
