package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Details of the Fountainizer session that the tests of whole scripts do not show. */
class FountainizerSessionTest {

    @Test
    void anAbbreviationNamesTheCharacterThatDefinedItFirst() {
        Characters characters = new Characters();
        characters.speak("ROBERT = R");
        characters.speak("RITA = R");
        assertEquals("robert", characters.resolve("R"));
        assertEquals("ROBERT (V.O.) + RITA", characters.shown("R (V.O.) + RITA"));
    }

    @Test
    void theCharactersAreSortedAsTheScriptSays() {
        String script = """
                ZOE
                Hi.

                ADAM
                Hi.

                ZOE
                Bye.

                /* Fountainizer
                Options: characters by takes
                */
                """;
        List<String> names = FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(script)
                .metaData().getCharacters().stream().map(CharacterInfo::getName).toList();
        assertEquals(List.of("zoe", "adam"), names);
    }
}
