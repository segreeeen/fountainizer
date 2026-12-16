package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The block of characters at the end of a script gives the characters their details. */
class CharacterDetailsTest {

    private static Map<String, CharacterInfo> characters(String text) {
        ParserResult result = FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text);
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
        assertEquals("charming", edward.getTraits());
        assertEquals("Grew up in Ashton.", edward.getBackground());
        CharacterInfo sandra = characters.get("SANDRA");
        assertEquals("woman", sandra.getGenderText(), "found whatever the case, own words kept");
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
        assertEquals("", edward.getGenderText());
    }
}
