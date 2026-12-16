package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes;
import at.felixb.fountainizer.ui.editorui.text.CharacterTypos;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Character names that are probably typos of another. */
class CharacterTyposTest {

    private static final Function<String, CharacterNotes> NOTHING_NOTED = CharacterNotes::empty;

    private int nextLine;

    /** A character with {@code takes} takes, its first take after those of the characters made before. */
    private ScriptOutline.Character character(String name, int takes) {
        List<Integer> lines = new ArrayList<>();
        for (int i = 0; i < takes; i++) {
            lines.add(nextLine++);
        }
        return new ScriptOutline.Character(name.toUpperCase(), name, takes, takes == 0 ? 0 : 1, takes, lines);
    }

    private Map<String, CharacterTypos.Typo> find(ScriptOutline.Character... characters) {
        return CharacterTypos.find(List.of(characters), NOTHING_NOTED);
    }

    @Test
    void theRarerSpellingIsATypoOfTheMoreFrequent() {
        ScriptOutline.Character edward = character("EDWARD", 40);
        ScriptOutline.Character edwrad = character("EDWRAD", 2);

        Map<String, CharacterTypos.Typo> typos = find(edward, edwrad);

        assertEquals(edward, typos.get("EDWRAD").of(), "two letters swapped: one change");
        assertFalse(typos.containsKey("EDWARD"));
    }

    @Test
    void equalTakesGiveNoHint() {
        assertTrue(find(character("EDWARD", 3), character("EDWRAD", 3)).isEmpty());
    }

    @Test
    void upToSevenLettersOneChangeLongerTwo() {
        assertTrue(find(character("SANDRA", 10), character("SANDAR", 1)).containsKey("SANDAR"));
        assertTrue(find(character("SANDRA", 10), character("SNADAR", 1)).isEmpty(), "two changes in six letters");
        assertTrue(find(character("JENNIFER", 10), character("JENIFFER", 1)).containsKey("JENIFFER"),
                "two changes in eight letters");
        assertTrue(find(character("JENNIFER", 10), character("JNIFFER", 1)).isEmpty(),
                "seven letters in the shorter name: one change only");
    }

    @Test
    void namesThatDifferInADigitAreOtherCharacters() {
        assertTrue(find(character("POLIZIST 1", 10), character("POLIZIST 2", 1)).isEmpty());
        assertTrue(find(character("MANN", 10), character("MANN 2", 1)).isEmpty());
        assertTrue(find(character("AGENT 47", 10), character("AGNET 47", 1)).containsKey("AGNET 47"),
                "the same digits: a typo in the letters");
    }

    @Test
    void shortNamesOnlyForASlipOfFewTakes() {
        assertTrue(find(character("TOM", 30), character("TIM", 2)).containsKey("TIM"));
        assertTrue(find(character("TOM", 30), character("TIM", 3)).isEmpty(), "more than two takes");
        assertTrue(find(character("TOM", 5), character("TIM", 2)).isEmpty(), "not three times as many");
    }

    @Test
    void caseAndAtSignDoNotCount() {
        assertTrue(find(character("@McClane", 10), character("MCCLANE", 1)).isEmpty(), "the same name");
        assertTrue(find(character("@McClane", 10), character("MCLANE", 1)).containsKey("MCLANE"));
    }

    @Test
    void umlautsSpelledOutAreTheSameName() {
        ScriptOutline.Character koenig = character("KÖNIG", 10);

        assertEquals(0, find(koenig, character("KOENIG", 1)).get("KOENIG").distance());
        assertEquals(0, find(character("KOENIG", 10), character("König", 1)).get("KÖNIG").distance());
        assertTrue(find(character("STRASSE", 10), character("STRAßE", 1)).isEmpty(), "ß is SS in upper case");
        assertTrue(find(koenig, character("KONIG", 1)).containsKey("KONIG"), "dots left out: one change");
        assertTrue(find(character("MÜLLER", 10), character("MUELER", 1)).containsKey("MUELER"),
                "spelled out, then one change");
    }

    @Test
    void theClosestThenTheMostFrequentIsNamed() {
        ScriptOutline.Character maria = character("MARIA", 20);
        ScriptOutline.Character mario = character("MARIO", 30);
        ScriptOutline.Character marie = character("MARIE", 1);

        assertEquals(mario, find(maria, mario, marie).get("MARIE").of());
    }

    @Test
    void anIgnoredPairGivesNoHintButAnotherMay() {
        ScriptOutline.Character maria = character("MARIA", 20);
        ScriptOutline.Character mario = character("MARIO", 30);
        ScriptOutline.Character marie = character("MARIE", 1);
        Function<String, CharacterNotes> details = name -> name.equals("MARIE")
                ? CharacterNotes.empty(name).withNotTypoOf(List.of("Mario")) : CharacterNotes.empty(name);

        assertEquals(maria, CharacterTypos.find(List.of(maria, mario, marie), details).get("MARIE").of());
    }

    @Test
    void ignoredFromEitherSide() {
        ScriptOutline.Character maria = character("MARIA", 20);
        ScriptOutline.Character marie = character("MARIE", 1);
        Function<String, CharacterNotes> details = name -> name.equals("MARIA")
                ? CharacterNotes.empty(name).withNotTypoOf(List.of("MARIE")) : CharacterNotes.empty(name);

        assertTrue(CharacterTypos.find(List.of(maria, marie), details).isEmpty());
    }

    @Test
    void typedNamesAreSeparatedByCommas() {
        assertEquals(List.of("MARIA", "MARIO"), CharacterTypos.typedNames(" MARIA, ,MARIO "));
        assertEquals("MARIA, MARIO", CharacterTypos.shownNames(List.of("MARIA", "MARIO")));
    }
}
