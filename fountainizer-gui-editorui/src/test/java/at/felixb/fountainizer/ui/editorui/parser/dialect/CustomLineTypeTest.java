package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The Fountainizer dialect counts the lines of the types an extension adds on their own, with a radio play that marks
 * sound effects with {@code SOUND:}.
 */
class CustomLineTypeTest {

    private static final CustomLineType SOUND = CustomLineTypeBuilder.lineType("radio.sound", "Sound").uppercase()
            .build();

    /** A line that starts with {@code SOUND:} is a sound; the marker is 6 characters long. */
    private static final LineRule SOUNDS = line -> line.text().startsWith("SOUND:")
            ? Optional.of(line.match(SOUND, 6)) : Optional.empty();

    private static ParserExtension radio(LineRule.Place place) {
        return ParserExtensionBuilder.extension("radio").lineType(SOUND).lineRule(place, SOUNDS).build();
    }

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of(extensions)).parse(text);
    }

    @Test
    void aLineOfTheTypeIsCustomWithoutItsMarker() {
        ParserResult r = parse("Anna opens the door.\n\nSOUND: a door creaks\n\nShe goes in.",
                radio(LineRule.Place.BEFORE_BUILTIN));
        Line sound = r.content().get(2);
        assertEquals(LineType.CUSTOM, sound.getLineType());
        assertEquals(Optional.of(SOUND), sound.getCustomType());
        assertEquals("A DOOR CREAKS", sound.getText()); // without the marker, in capitals
        assertEquals(Optional.empty(), r.content().get(0).getCustomType());
        assertEquals(Map.of("radio.sound", 1), r.metaData().getCustomCounts());
        assertEquals(2, r.metaData().getAction()); // a sound is not counted as action
    }

}
