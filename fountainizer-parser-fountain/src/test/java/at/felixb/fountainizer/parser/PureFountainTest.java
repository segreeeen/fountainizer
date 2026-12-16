package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Without a dialect, the parser reads Fountain as it is: it knows no abbreviations and no German transitions, reads
 * nothing from the block at the end of a script, counts no takes and numbers nothing, and its metadata are empty.
 */
class PureFountainTest {

    private static final String SCRIPT = """
            INT. HOUSE - DAY

            ROBERT = ROB
            Hello.

            SCHNITT AUF:

            Rob waits.
            ROB
            Yes.

            /* Fountainizer
            Characters:

            ROBERT
            Gender: male
            */
            """;

    @Test
    void theParserReadsFountainAsItIs() {
        ParserResult result = FountainParserFactory.create().parse(SCRIPT);
        Content c = result.content();
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals("ROBERT = ROB", c.get(2).getText(), "a definition is part of the name");
        assertEquals(0, c.get(2).getLineTypeNumber(), "no take number");
        assertEquals(LineType.ACTION, c.get(5).getLineType(), "no German transition");
        assertEquals(LineType.ACTION, c.get(8).getLineType(), "an abbreviation is no name");
        assertEquals(Optional.empty(), c.get(0).getNumber(), "no scene number");
        assertTrue(result.metaData().getCharacters().isEmpty());
        assertEquals(0, result.metaData().getCharacterLines());
        assertEquals(0, result.metaData().getHeading());
    }
}
