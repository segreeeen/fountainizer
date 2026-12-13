package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.text.TypedName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Where a character name is being typed: after an empty line, in uppercase or after "@", also in a group. */
class TypedNameTest {

    private static Optional<TypedName> at(String lineBeforeCaret) {
        return TypedName.at(lineBeforeCaret, "", true);
    }

    @Test
    void uppercaseAfterAnEmptyLine() {
        assertEquals(Optional.of(new TypedName(0, "AN", List.of())), at("AN"));
    }

    @Test
    void emptyLine() {
        assertEquals(Optional.of(new TypedName(0, "", List.of())), at(""));
    }

    @Test
    void forcedCharacterInAnyCase() {
        assertEquals(Optional.of(new TypedName(1, "McCL", List.of())), at("@McCL"));
    }

    @Test
    void nextSpeakerOfAGroup() {
        assertEquals(Optional.of(new TypedName(8, "B", List.of("ALICE"))), at("ALICE + B"));
        assertEquals(Optional.of(new TypedName(22, "", List.of("ALICE", "BOB (V.O.)"))), at("@ALICE + BOB (V.O.) + "));
    }

    @Test
    void noNameInLowercase() {
        assertEquals(Optional.empty(), at("Jim"));
    }

    @Test
    void noNameWithoutAnEmptyLineBefore() {
        assertEquals(Optional.empty(), TypedName.at("AN", "", false));
    }

    @Test
    void onlyAtTheEndOfTheLine() {
        assertEquals(Optional.empty(), TypedName.at("AN", "NA", true));
    }

    @Test
    void extensionAndDefinitionEndTheName() {
        assertEquals(Optional.empty(), at("ANNA (V.O"));
        assertEquals(Optional.empty(), at("ROBERT = RO"));
    }
}
