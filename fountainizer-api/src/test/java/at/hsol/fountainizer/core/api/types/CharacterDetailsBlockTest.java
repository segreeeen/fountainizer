package at.hsol.fountainizer.core.api.types;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The block with the details of the characters at the end of a script (spec, 6.11). */
class CharacterDetailsBlockTest {

    private static final String BLOCK = """
            /* Fountainizer: Characters

            EDWARD
            Gender: male
            Traits: storyteller, charming
            Background:
               Grew up in Ashton.

               Tells stories.

            SANDRA
            Gender: female
            Age: 30
            */
            """;

    @Test
    void readsTheBlockAtTheEnd() {
        CharacterDetailsBlock.Split split = CharacterDetailsBlock.split("INT. HOUSE - DAY\n\n" + BLOCK + "\n");

        assertEquals("INT. HOUSE - DAY", split.script());
        assertEquals(List.of("EDWARD", "SANDRA"), List.copyOf(split.details().keySet()));
        CharacterDetails edward = split.details().get("EDWARD");
        assertEquals("male", edward.gender());
        assertEquals("storyteller, charming", edward.traits());
        assertEquals("Grew up in Ashton.\n\nTells stories.", edward.background());
        assertEquals(List.of("Age: 30"), split.details().get("SANDRA").other(), "unknown lines are kept");
    }

    @Test
    void writesWhatItReads() {
        Map<String, CharacterDetails> details = CharacterDetailsBlock.split(BLOCK).details();

        assertEquals(BLOCK, CharacterDetailsBlock.write(details.values()));
    }

    @Test
    void onlyAtTheVeryEnd() {
        String text = BLOCK + "\nINT. HOUSE - DAY\n";

        CharacterDetailsBlock.Split split = CharacterDetailsBlock.split(text);

        assertEquals(text, split.script());
        assertTrue(split.details().isEmpty());
    }

    @Test
    void joinsScriptAndBlock() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withGender("male");

        assertEquals("FADE IN:\n\n/* Fountainizer: Characters\n\nEDWARD\nGender: male\n*/\n",
                CharacterDetailsBlock.join("FADE IN:", List.of(edward)));
        assertEquals("FADE IN:", CharacterDetailsBlock.join("FADE IN:", List.of(CharacterDetails.empty("ED"))),
                "no block without details");
    }

    @Test
    void anEndOfCommentInAValueDoesNotEndTheBlock() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withTraits("a */ b");

        String block = CharacterDetailsBlock.write(List.of(edward));

        assertEquals("a * / b", CharacterDetailsBlock.split(block).details().get("EDWARD").traits());
    }

    @Test
    void mergesDetails() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withTraits("charming");
        CharacterDetails ed = CharacterDetails.empty("ED").withGender("male").withTraits("old")
                .withBackground("Lives in Ashton.");

        CharacterDetails merged = edward.mergedWith(ed);

        assertEquals("EDWARD", merged.name());
        assertEquals("male", merged.gender());
        assertEquals("charming, old", merged.traits());
        assertEquals("Lives in Ashton.", merged.background());
    }
}
