package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerDialect;
import at.felixb.fountainizer.ui.editorui.text.CharacterSuggestions;
import at.felixb.fountainizer.ui.editorui.text.TypedName;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Suggested character names: not the previous speaker, the one before first, then by takes and alphabetically. */
class CharacterSuggestionsTest {

    /** Takes: JIM 3, ANNA 2, BOB 1, ROBERT 2 (once as ROB), McCLANE 1. */
    private static final String SCRIPT = """
            ROBERT = ROB
            Hi.

            BOB
            Hello.

            @McCLANE
            Yippee.

            ROB (V.O.)
            Me again.

            JIM
            One.

            ANNA
            Two.

            JIM
            Three.

            ANNA
            Four.

            JIM
            Five.

            """;

    /** The empty line at the end of SCRIPT. */
    private static final int AFTER_JIM = (int) SCRIPT.lines().count();

    private static List<String> suggest(String script, int cursorLine, String prefix) {
        return suggest(script, cursorLine, new TypedName(0, prefix, List.of()));
    }

    private static List<String> suggest(String script, int cursorLine, TypedName typed) {
        ParserResult parsed = FountainParserFactory.create(FountainizerDialect.INSTANCE, java.util.List.of()).parse(script);
        return CharacterSuggestions.suggest(parsed, cursorLine, typed);
    }

    @Test
    void speakerBeforeThePreviousFirstThenByTakesThenAlphabetically() {
        assertEquals(List.of("ANNA", "ROBERT", "BOB", "McCLANE"), suggest(SCRIPT, AFTER_JIM, ""));
    }

    @Test
    void filteredByTheTypedPrefixInAnyCase() {
        assertEquals(List.of("McCLANE"), suggest(SCRIPT, AFTER_JIM, "mc"));
        assertEquals(List.of("ROBERT"), suggest(SCRIPT, AFTER_JIM, "RO"));
    }

    @Test
    void abbreviationsAreNotSuggested() {
        assertEquals(List.of("ROBERT"), suggest(SCRIPT, AFTER_JIM, "R"));
    }

    @Test
    void notTheTypedNameItself() {
        assertEquals(List.of(), suggest(SCRIPT, AFTER_JIM, "ANNA"));
    }

    @Test
    void theSpeakerBeforeCountsAtTheCursorLine() {
        // after ROB (V.O.), i.e. ROBERT: McCLANE spoke before him
        int afterRob = 12;
        assertEquals(List.of("McCLANE", "JIM", "ANNA", "BOB"), suggest(SCRIPT, afterRob, ""));
    }

    @Test
    void groupLineLeavesOutAllItsSpeakers() {
        String script = SCRIPT + "ANNA + BOB\nSix.\n\n";
        int afterGroup = (int) script.lines().count();
        assertEquals(List.of("JIM", "ROBERT", "McCLANE"), suggest(script, afterGroup, ""));
    }

    @Test
    void notTheOtherSpeakersOfTheGroupBeingWritten() {
        TypedName afterAnnaAndRob = new TypedName(13, "", List.of("ANNA", "ROB (V.O.)"));
        assertEquals(List.of("BOB", "McCLANE"), suggest(SCRIPT, AFTER_JIM, afterAnnaAndRob));
    }

    @Test
    void sameSpeakerTwiceSkipsToTheOneBefore() {
        String script = SCRIPT + "JIM\nSix.\n\n";
        int afterJimAgain = (int) script.lines().count();
        assertEquals("ANNA", suggest(script, afterJimAgain, "").get(0));
    }

    @Test
    void noCharactersNoSuggestions() {
        assertEquals(List.of(), suggest("Just some action.\n\n", 2, ""));
    }
}
