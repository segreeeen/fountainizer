package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.ResultProcessor;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Extensions that work on the finished result see the metadata of the Fountainizer dialect, with a radio play. */
class ResultProcessorTest {

    private static final CustomLineType SOUND = CustomLineTypeBuilder.lineType("radio.sound", "Sound").uppercase()
            .build();

    private static ParserExtension radio(ResultProcessor processor) {
        return ParserExtensionBuilder.extension("radio").lineType(SOUND).resultProcessor(processor).build();
    }

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of(extensions)).parse(text);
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
                .forEach(line -> editor.retype(line, SOUND, 6))));
        Line sound = r.content().get(2);
        assertEquals(LineType.CUSTOM, sound.getLineType());
        assertEquals(Optional.of(SOUND), sound.getCustomType());
        assertEquals("A DOOR CREAKS", sound.getText());
        assertEquals(1, r.metaData().getAction());
        assertEquals(Map.of("radio.sound", 1), r.metaData().getCustomCounts());
    }

    @Test
    void aLineOfATypeOfAnExtensionBecomesActionAgainAsItWasWritten() {
        ParserExtension radio = ParserExtensionBuilder.extension("radio").lineType(SOUND)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                        ? Optional.of(line.match(SOUND, 6)) : Optional.empty())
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
    void aProcessorSeesTheFinishedResultWithTheDetailsOfCharacters() {
        String script = "ANNA\nHello.\n\n/* Fountainizer: Characters\n\nANNA\nTraits: brave\n*/\n";
        ParserResult r = parse(script, radio((result, editor) -> editor.putExtra("radio.traits",
                result.metaData().getCharacters().stream().map(CharacterInfo::getTraits).toList())));
        assertEquals(List.of("brave"), r.metaData().getExtras().get("radio.traits"));
    }

}
