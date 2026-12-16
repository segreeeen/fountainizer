package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.ResultProcessor;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionException;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Extensions that work on the finished result, with a radio play. */
class ResultProcessorTest {

    private static final CustomLineType SOUND = CustomLineTypeBuilder.lineType("radio.sound", "Sound").uppercase()
            .build();

    private static ParserExtension radio(ResultProcessor processor) {
        return ParserExtensionBuilder.extension("radio").lineType(SOUND).resultProcessor(processor).build();
    }

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(List.of(extensions)).parse(text);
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
    void processorsRunInTheOrderOfTheIdsOfTheirExtensions() {
        List<String> ran = new ArrayList<>();
        ParserExtension second = ParserExtensionBuilder.extension("b").resultProcessor((result, editor) -> ran.add("b"))
                .build();
        ParserExtension first = ParserExtensionBuilder.extension("a").resultProcessor((result, editor) -> ran.add("a"))
                .resultProcessor((result, editor) -> ran.add("a2")).build();
        parse("Anna waits.", second, first);
        assertEquals(List.of("a", "a2", "b"), ran);
    }

    @Test
    void whatWouldBreakTheResultIsRefusedNamingTheExtension() {
        String script = "INT. HOUSE - DAY\n\nANNA\nHello.\n\nAnna waits.";
        CustomLineType foreign = CustomLineTypeBuilder.lineType("other.sound", "Sound").build();
        List<ResultProcessor> refused = List.of(
                (result, editor) -> editor.retype(result.content().get(2), SOUND, 0), // a character
                (result, editor) -> editor.retype(result.content().get(5), foreign, 0), // not its type
                (result, editor) -> editor.retypeAsAction(result.content().get(5)), // already action
                (result, editor) -> editor.setText(result.content().get(2), "BERT"), // a character
                (result, editor) -> editor.setText(result.content().get(0), "EXT. GARDEN"), // a scene heading
                (result, editor) -> editor.putExtra("minutes", 3), // without the id of the extension
                (result, editor) -> editor.retype(parse("Other.").content().get(0), SOUND, 0), // other result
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
