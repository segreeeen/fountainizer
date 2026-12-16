package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.dialect.CharacterEdit;
import at.felixb.fountainizer.core.api.parser.dialect.Dialect;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.dialect.TitlePlace;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.printer.json.JsonPrinterFactory;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Fountainizer session finds in a script what the parser finds there itself: the same characters, counts,
 * numbers, places on the title page and character names, the same character lines by known names and the same German
 * transitions. It is checked on the scripts of the parser's golden files.
 */
class FountainizerSessionTest {

    private static final Path SCRIPTS = Path.of("../fountainizer-parser-fountain/src/test/resources/golden");
    private static final List<String> NAMES = List.of("bigfish", "DasUrteil", "sample", "Script-im-Wald",
            "edge-cases");
    private static final Pattern FOUNTAIN_TRANSITION = Pattern.compile(".*TO:");
    /** German transitions, which the golden scripts only have forced with {@code >}. */
    private static final String GERMAN = """
            INT. KÜCHE - TAG

            ANNA
            Komm.

            SCHNITT AUF:

            EXT. GARTEN - NACHT

            Sie geht.

            ÜBERBLENDE ZU:

            Ende.
            """;

    @TestFactory
    Stream<DynamicTest> theSessionFindsWhatTheParserFinds() {
        return Stream.concat(NAMES.stream().map(name -> DynamicTest.dynamicTest(name, () -> check(name,
                        Files.readString(SCRIPTS.resolve(name + ".txt"), StandardCharsets.UTF_8)))),
                Stream.of(DynamicTest.dynamicTest("German transitions", () -> check("German transitions", GERMAN))));
    }

    private static void check(String name, String text) {
        Options options = ScriptOptions.of(text).toOptions();
        ParserResult plain = FountainParserFactory.create(options).parse(text);
        Recorder recorder = new Recorder(new FountainizerSession(text));
        Dialect dialect = start -> recorder;
        ParserResult inDialect = FountainParserFactory.create(options, dialect, List.of()).parse(text);

        // what the session says while the parser reads, and the numbers it sets, change nothing
        assertEquals(print(options, plain), print(options, inDialect));
        // its metadata are the parser's
        assertEquals(print(options, plain), print(options, new Result(inDialect.content(), recorder.metaData)));
        MetaData own = recorder.metaData;
        assertEquals(texts(plain.metaData().getNotes()), texts(own.getNotes()));
        assertEquals(plain.metaData().getCustomCounts(), own.getCustomCounts());
        for (var character : plain.metaData().getCharacters()) {
            assertEquals(plain.metaData().resolveCharacterAbbreviation(character.getDisplayName()),
                    own.resolveCharacterAbbreviation(character.getDisplayName()), character.getName());
        }

        Set<String> forced = forced(text);
        for (Map.Entry<Line, String> shown : recorder.shown.entrySet()) {
            assertEquals(shown.getKey().getText(), shown.getValue(), "the name of a character line");
        }
        for (Line line : recorder.character.keySet()) {
            boolean says = recorder.character.get(line);
            if (line.getLineType() == LineType.CHARACTER) {
                assertTrue(says || fountainCharacter(line) || forced.contains(line.getText()),
                        "a character by its known name: " + line.getText());
            } else {
                assertTrue(!says, "not a character: " + line.getText());
            }
        }
        for (Line line : recorder.transition.keySet()) {
            boolean says = recorder.transition.get(line);
            if (line.getLineType() == LineType.TRANSITION) {
                assertTrue(says || FOUNTAIN_TRANSITION.matcher(line.getText()).matches()
                        || forced.contains(line.getText()), "a German transition: " + line.getText());
            } else {
                assertTrue(!says, "not a transition: " + line.getText());
            }
        }
    }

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
        Recorder recorder = new Recorder(new FountainizerSession(script));
        FountainParserFactory.create(ScriptOptions.DEFAULTS.toOptions(), start -> recorder, List.of()).parse(script);
        assertEquals(List.of("zoe", "adam"),
                recorder.metaData.getCharacters().stream().map(c -> c.getName()).toList());
    }

    /** The texts of lines that a written {@code @} or {@code >} makes a character or a transition, as they are shown. */
    private static Set<String> forced(String text) {
        return text.lines().map(String::strip)
                .filter(line -> line.startsWith("@") || line.startsWith(">") && !line.endsWith("<"))
                .map(line -> line.substring(1).strip())
                .collect(Collectors.toSet());
    }

    /** Fountain's own rule: all in capitals, an empty line before, and text after. */
    private static boolean fountainCharacter(Line line) {
        String text = line.getText();
        int parPos = text.indexOf('(');
        String name = parPos > -1 ? text.substring(0, parPos) : text;
        Line before = skippingNotes(line.getPrev(), true);
        Line after = skippingNotes(line.getNext(), false);
        return name.chars().noneMatch(Character::isLowerCase) && (before == null || before.emptyText())
                && after != null && !after.emptyText();
    }

    private static Line skippingNotes(Line line, boolean back) {
        while (line != null && line.getLineType() == LineType.COMMENT) {
            line = back ? line.getPrev() : line.getNext();
        }
        return line;
    }

    private static boolean emptyAround(Line line) {
        Line before = skippingNotes(line.getPrev(), true);
        Line after = skippingNotes(line.getNext(), false);
        return (before == null || before.emptyText()) && (after == null || after.emptyText());
    }

    private static List<String> texts(List<? extends Note> notes) {
        return notes.stream().map(Note::getText).toList();
    }

    private static String print(Options options, ParserResult result) {
        return JsonPrinterFactory.createStringPrinter(options).printToString(result);
    }

    private record Result(Content content, MetaData metaData) implements ParserResult {
    }

    /**
     * Passes everything to a session and notes what it does: what it would call a character or a transition, asked
     * when the parser passes the line, what it would show a character line as, and its metadata. The numbers it sets
     * are set.
     */
    private static final class Recorder implements Session {

        private final Session session;
        final Map<Line, Boolean> character = new IdentityHashMap<>();
        final Map<Line, Boolean> transition = new IdentityHashMap<>();
        final Map<Line, String> shown = new IdentityHashMap<>();
        MetaData metaData;

        Recorder(Session session) {
            this.session = session;
        }

        @Override
        public Optional<TitlePlace> titlePlace(String key) {
            return session.titlePlace(key);
        }

        @Override
        public boolean isTransition(Line line) {
            return session.isTransition(line);
        }

        @Override
        public boolean isCharacter(Line line) {
            return session.isCharacter(line);
        }

        @Override
        public void lineRead(Line line, CharacterEdit edit) {
            Set<LineType> mayBeCharacter = Set.of(LineType.CHARACTER, LineType.ACTION, LineType.DIALOGUE,
                    LineType.PARENTHETICAL);
            if (mayBeCharacter.contains(line.getLineType())) {
                character.put(line, session.isCharacter(line));
            }
            if ((line.getLineType() == LineType.TRANSITION || line.getLineType() == LineType.ACTION)
                    && emptyAround(line)) {
                transition.put(line, session.isTransition(line));
            }
            session.lineRead(line, text -> {
                shown.put(line, text);
                edit.setText(text);
            });
        }

        @Override
        public void bodyRead(Content content) {
            session.bodyRead(content);
        }

        @Override
        public MetaData finish(Content content, List<? extends Note> notes, Numbering numbering) {
            metaData = session.finish(content, notes, numbering);
            return metaData;
        }
    }
}
