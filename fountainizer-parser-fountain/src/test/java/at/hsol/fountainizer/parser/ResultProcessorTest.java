package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.parser.extension.CustomLineType;
import at.hsol.fountainizer.core.api.parser.extension.LineRule;
import at.hsol.fountainizer.core.api.parser.extension.Match;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtension;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtensionException;
import at.hsol.fountainizer.core.api.parser.extension.ResultProcessor;
import at.hsol.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Extensions that work on the finished result (plugin spec, 9.5 and 13.5), with a radio play. */
class ResultProcessorTest {

    private static final CustomLineType SOUND = CustomLineType.builder("radio.sound", "Sound").uppercase().build();

    private static ParserExtension radio(ResultProcessor processor) {
        return ParserExtension.builder("radio").lineType(SOUND).resultProcessor(processor).build();
    }

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(new Options() {}, List.of(extensions)).parse(text);
    }

    /** The lines of the body, in order. */
    private static List<Line> lines(ParserResult result) {
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < result.content().getLineCount(); i++) {
            lines.add(result.content().get(i));
        }
        return lines;
    }

    @Test
    void aLineOfActionBecomesOneOfATypeOfTheExtension() {
        // every line of action that starts with "SOUND:" is a sound, but found afterwards
        ParserResult r = parse("Anna waits.\n\nSOUND: a door creaks", radio((result, editor) -> lines(result).stream()
                .filter(line -> line.getLineType() == LineType.ACTION && line.getText().startsWith("SOUND:"))
                .forEach(line -> editor.retype(line, Match.of(SOUND, 6)))));
        Line sound = r.content().get(2);
        assertEquals(LineType.CUSTOM, sound.getLineType());
        assertEquals(Optional.of(SOUND), sound.getCustomType());
        assertEquals("A DOOR CREAKS", sound.getText());
        assertEquals(1, r.metaData().getAction());
        assertEquals(Map.of("radio.sound", 1), r.metaData().getCustomCounts());
    }

    @Test
    void aLineOfATypeOfAnExtensionBecomesActionAgainAsItWasWritten() {
        ParserExtension radio = ParserExtension.builder("radio").lineType(SOUND)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                        ? Optional.of(Match.of(SOUND, 6)) : Optional.empty())
                .resultProcessor((result, editor) -> editor.retypeAsAction(result.content().get(0)))
                .build();
        ParserResult r = parse("SOUND: a door creaks", radio);
        Line line = r.content().get(0);
        assertEquals(LineType.ACTION, line.getLineType());
        assertEquals(Optional.empty(), line.getCustomType());
        assertEquals("SOUND: a door creaks", line.getText()); // with the marker, not in capitals
        assertEquals(1, r.metaData().getAction());
        assertTrue(r.metaData().getCustomCounts().isEmpty());
    }

    @Test
    void theTextOfALineChangesAndItsEmphasisWithIt() {
        Line line = parse("Anna waits.", radio((result, editor) -> editor.setText(result.content().get(0),
                "Anna *waits*."))).content().get(0);
        assertEquals("Anna *waits*.", line.getText());
        assertTrue(line.getRichString().getStylizedTextParts().stream()
                .anyMatch(part -> part.getText().equals("waits") && part.isItalic()));
    }

    @Test
    void extrasAreKeptInTheResult() {
        ParserResult r = parse("Anna waits.", radio((result, editor) -> editor.putExtra("radio.minutes", 3)));
        assertEquals(Map.of("radio.minutes", 3), r.metaData().getExtras());
        assertTrue(parse("Anna waits.").metaData().getExtras().isEmpty());
    }

    @Test
    void aProcessorSeesTheFinishedResultWithTheDetailsOfCharacters() {
        String script = "ANNA\nHello.\n\n/* Fountainizer: Characters\n\nANNA\nTraits: brave\n*/\n";
        ParserResult r = parse(script, radio((result, editor) -> editor.putExtra("radio.traits",
                result.metaData().getCharacters().stream().map(CharacterInfo::getTraits).toList())));
        assertEquals(List.of("brave"), r.metaData().getExtras().get("radio.traits"));
    }

    @Test
    void processorsRunInTheOrderOfTheIdsOfTheirExtensions() {
        List<String> ran = new ArrayList<>();
        ParserExtension second = ParserExtension.builder("b").resultProcessor((result, editor) -> ran.add("b"))
                .build();
        ParserExtension first = ParserExtension.builder("a").resultProcessor((result, editor) -> ran.add("a"))
                .resultProcessor((result, editor) -> ran.add("a2")).build();
        parse("Anna waits.", second, first);
        assertEquals(List.of("a", "a2", "b"), ran);
    }

    @Test
    void whatWouldBreakTheResultIsRefusedNamingTheExtension() {
        String script = "INT. HOUSE - DAY\n\nANNA\nHello.\n\nAnna waits.";
        CustomLineType foreign = CustomLineType.builder("other.sound", "Sound").build();
        List<ResultProcessor> refused = List.of(
                (result, editor) -> editor.retype(result.content().get(2), Match.of(SOUND)), // a character
                (result, editor) -> editor.retype(result.content().get(5), Match.of(foreign)), // not its type
                (result, editor) -> editor.retypeAsAction(result.content().get(5)), // already action
                (result, editor) -> editor.setText(result.content().get(2), "BERT"), // a character
                (result, editor) -> editor.setText(result.content().get(0), "EXT. GARDEN"), // a scene heading
                (result, editor) -> editor.putExtra("minutes", 3), // without the id of the extension
                (result, editor) -> editor.retype(parse("Other.").content().get(0), Match.of(SOUND)), // other result
                (result, editor) -> {
                    throw new IllegalStateException("oops");
                });
        for (ResultProcessor processor : refused) {
            ParserExtensionException e = assertThrows(ParserExtensionException.class,
                    () -> parse(script, radio(processor)));
            assertEquals("radio", e.extensionId());
        }
    }
}
