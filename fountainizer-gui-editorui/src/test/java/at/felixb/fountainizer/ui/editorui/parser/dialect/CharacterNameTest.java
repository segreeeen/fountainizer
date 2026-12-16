package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Character lines keep the name as written (https://fountain.io/syntax#character): "@McCLANE" keeps its mixed case,
 * extensions like "(V.O.)" or "(on the radio)" stay, abbreviations become the full name as it was first written.
 */
class CharacterNameTest {

    private static ParserResult parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text);
    }

    private static Content content(String text) {
        return parse(text).content();
    }

    @Test
    void emphasisIsNotPartOfTheName() {
        ParserResult result = parse("Action.\n\n**BOB**\nHi.\n\nBOB\nHo.\n\n_ALICE_\nHey.");
        assertEquals(List.of("ALICE", "BOB"),
                result.metaData().getCharacters().stream().map(CharacterInfo::getDisplayName).sorted().toList());
        assertEquals(2, result.metaData().getCharacters().stream()
                .filter(character -> character.getDisplayName().equals("BOB")).findFirst().orElseThrow().getTakes());
        assertEquals("**BOB**", result.content().get(2).getText()); // printed as written, in bold
    }

    @Test
    void nameIsKeptAsWritten() {
        Content c = content("Action.\n\nALICE\nHi.");
        assertEquals("ALICE", c.get(2).getText());
    }

    @Test
    void forcedCharacterKeepsMixedCase() {
        Content c = content("Action.\n\n@McCLANE\nYippie ki-yay!");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals("McCLANE", c.get(2).getText());
    }

    @Test
    void extensionIsKept() {
        Content c = content("Action.\n\nROBERT (V.O.)\nVoice over.\n\nROBERT (CONT'D)\nContinued.");
        assertEquals("ROBERT (V.O.)", c.get(2).getText());
        assertEquals("ROBERT (CONT'D)", c.get(5).getText());
        assertEquals(2, ((CharacterInfo) parse("Action.\n\nROBERT (V.O.)\nA.\n\nROBERT\nB.").metaData()
                .getCharacters().get(0)).getTakes());
    }

    @Test
    void lowercaseExtensionIsACharacter() {
        Content c = content("Action.\n\nHANS (on the radio)\nWhat was it you said?");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals("HANS (on the radio)", c.get(2).getText());
        assertEquals(LineType.DIALOGUE, c.get(3).getLineType());
    }

    @Test
    void lowercaseNameWithoutAtIsNoCharacter() {
        Content c = content("Action.\n\nHans (on the radio)\nWhat was it you said?");
        assertEquals(LineType.ACTION, c.get(2).getLineType());
    }

    @Test
    void knownNameInMixedCaseIsAction() {
        // "Will" is a known character, but the line is not uppercase: action, not a character line
        Content c = content("Action.\n\nWILL\nHi.\n\nWill (6) sits on the floor.\n\nMore action.");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals(LineType.ACTION, c.get(5).getLineType());
    }

    @Test
    void abbreviationBecomesFullNameAndKeepsExtension() {
        Content c = content("Action.\n\nROBERT = ROB = R\nHi.\n\nROB (V.O.)\nHello.\n\nR\nBye.");
        assertEquals("ROBERT", c.get(2).getText());
        assertEquals("ROBERT (V.O.)", c.get(5).getText());
        assertEquals("ROBERT", c.get(8).getText());
    }

    @Test
    void abbreviationOfForcedCharacterKeepsMixedCase() {
        Content c = content("Action.\n\n@McCLANE = MC\nHi.\n\nMC\nBye.");
        assertEquals("McCLANE", c.get(2).getText());
        assertEquals("McCLANE", c.get(5).getText());
    }

    @Test
    void displayNameIsTheNameAsFirstWritten() {
        ParserResult r = parse("Action.\n\n@McCLANE = MC\nHi.\n\nROBERT = ROB (V.O.)\nHey.\n\nMC\nBye.");
        java.util.Map<String, String> names = r.metaData().getCharacters().stream()
                .collect(java.util.stream.Collectors.toMap(CharacterInfo::getName, CharacterInfo::getDisplayName));
        assertEquals(java.util.Map.of("mcclane", "McCLANE", "robert", "ROBERT"), names);
    }

    @Test
    void groupLineResolvesEveryName() {
        Content c = content("Action.\n\nROBERT = ROB\nHi.\n\nROB + ALICE (O.S.)\nTogether.");
        assertEquals("ROBERT + ALICE (O.S.)", c.get(5).getText());
    }

    @Test
    void dualMarkerIsRemovedExtensionStays() {
        Content c = content("Action.\n\nALICE\nLeft.\n\nBOB (V.O.) ^\nRight.");
        assertEquals("BOB (V.O.)", c.get(5).getText());
        assertEquals(List.of(true, true), List.of(c.get(2).isDualDialogue(), c.get(5).isDualDialogue()));
    }
}
