package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.printer.json.JsonPrinterFactory;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The JSON printer names the type of a parser extension of a line, and only for such lines. */
class JsonCustomLineTypeTest {

    @Test
    void onlyACustomLineHasTheIdOfItsType() {
        CustomLineType sound = CustomLineTypeBuilder.lineType("radio.sound", "Sound").build();
        ParserExtension radio = ParserExtensionBuilder.extension("radio").lineType(sound)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                        ? Optional.of(line.match(sound, 6)) : Optional.empty())
                .build();
        String json = JsonPrinterFactory.createStringPrinter(new TestOptions()).printToString(
                FountainParserFactory.create(new TestOptions(), List.of(radio)).parse("Jim sits.\n\nSOUND: A door."));
        List<String> lines = json.lines().filter(line -> line.contains("\"kind\":\"line\"")).toList();
        assertEquals(List.of(false, false, true), lines.stream().map(line -> line.contains("\"custom\":")).toList());
        assertEquals(true, lines.get(2).contains("\"custom\":\"radio.sound\""));
    }
}
