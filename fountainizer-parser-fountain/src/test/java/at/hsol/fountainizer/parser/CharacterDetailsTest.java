package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The block of characters at the end of a script gives the characters their details (spec, 6.11). */
class CharacterDetailsTest {

    private static Map<String, CharacterInfo> characters(String text) {
        ParserResult result = FountainParserFactory.create(new Options() {}).parse(text);
        return result.metaData().getCharacters().stream()
                .collect(Collectors.toMap(CharacterInfo::getDisplayName, Function.identity()));
    }

    private static final String SCRIPT = """
            INT. HOUSE - DAY

            EDWARD (V.O.)
            Hello.

            SANDRA
            Hi.

            /* Fountainizer: Characters

            EDWARD
            Gender: male
            Traits: charming
            Background:
               Grew up in Ashton.

            sandra
            Gender: woman
            */
            """;

    @Test
    void charactersGetTheirDetails() {
        Map<String, CharacterInfo> characters = characters(SCRIPT);

        CharacterInfo edward = characters.get("EDWARD");
        assertEquals("male", edward.getGenderText());
        assertEquals(CharacterDescription.G_MALE, edward.getGender());
        assertEquals("charming", edward.getTraits());
        assertEquals("Grew up in Ashton.", edward.getBackground());
        CharacterInfo sandra = characters.get("SANDRA");
        assertEquals("woman", sandra.getGenderText(), "found whatever the case, own words kept");
        assertEquals(CharacterDescription.G_UNKNOWN, sandra.getGender());
    }

    @Test
    void theBlockIsNotPartOfTheScript() {
        Map<String, CharacterInfo> characters = characters(SCRIPT);

        assertEquals(2, characters.size(), "the names in the block are no characters: " + characters.keySet());
        assertEquals(1, characters.get("EDWARD").getTakes());
    }

    @Test
    void withoutBlockNothingIsNoted() {
        CharacterInfo edward = characters("EDWARD\nHello.\n").get("EDWARD");

        assertEquals("", edward.getTraits());
        assertEquals(CharacterDescription.G_UNKNOWN, edward.getGender());
    }
}
