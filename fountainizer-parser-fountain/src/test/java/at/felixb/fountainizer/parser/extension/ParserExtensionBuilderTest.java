package at.felixb.fountainizer.parser.extension;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.parser.TestOptions;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What an extension may hold, as the builders and the parser check it. */
class ParserExtensionBuilderTest {

    @Test
    void anExtensionIsBuiltWithItsId() {
        assertEquals("at.example.radio-play", ParserExtensionBuilder.extension("at.example.radio-play").build().id());
    }

    @Test
    void anIdHasOnlyLowerCaseLettersDigitsDotsAndHyphens() {
        for (String wrong : new String[] {"", "Radio", "radio play", "radio_play", "hörspiel"}) {
            assertThrows(IllegalArgumentException.class, () -> ParserExtensionBuilder.extension(wrong).build(), wrong);
        }
        assertThrows(NullPointerException.class, () -> ParserExtensionBuilder.extension(null));
    }

    @Test
    void theIdOfALineTypeStartsWithTheIdOfItsExtension() {
        CustomLineType sound = CustomLineTypeBuilder.lineType("radio.sound", "Sound").build();
        assertEquals(List.of(sound), ParserExtensionBuilder.extension("radio").lineType(sound).build().lineTypes());
        for (String wrong : new String[] {"sound", "radios.sound", "radio.", "other.sound"}) {
            CustomLineType type = CustomLineTypeBuilder.lineType(wrong, "Sound").build();
            assertThrows(IllegalArgumentException.class,
                    () -> ParserExtensionBuilder.extension("radio").lineType(type).build(), wrong);
        }
        assertThrows(IllegalArgumentException.class,
                () -> ParserExtensionBuilder.extension("radio").lineType(sound).lineType(sound).build());
    }

    @Test
    void aLineTypeHasAValidIdAndAName() {
        assertThrows(IllegalArgumentException.class, () -> CustomLineTypeBuilder.lineType("radio.Sound", "Sound")
                .build());
        assertThrows(IllegalArgumentException.class, () -> CustomLineTypeBuilder.lineType("radio.sound", " ").build());
        CustomLineType plain = CustomLineTypeBuilder.lineType("radio.sound", "Sound").build();
        assertTrue(plain.spacing().isEmpty()); // as action
        assertFalse(plain.uppercase() || plain.bold() || plain.italic() || plain.underlined() || plain.printMarker());
        assertThrows(IllegalArgumentException.class, () -> Extensions.match(plain, -1));
    }

    @Test
    void anExtensionCannotBeChangedOnceBuilt() {
        List<CustomLineType> types = new ArrayList<>();
        ParserExtension extension = new Extensions.Built("radio", types, List.of(), List.of(), List.of(), List.of());
        types.add(CustomLineTypeBuilder.lineType("radio.sound", "Sound").build());
        assertTrue(extension.lineTypes().isEmpty());
    }

    @Test
    void aKeyOfTheTitlePageHasLettersAToZAndSpaces() {
        assertEquals("narrator in charge", Extensions.normalizedKey(
                Extensions.titlePageField("Narrator  in Charge", TitlePageField.Place.LEFT).key()));
        for (String wrong : new String[] {"", "Geräusche", "Studio 2", " Studio", "Studio ", "Stu:dio",
                "A key that is much longer than this"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> Extensions.titlePageField(wrong, TitlePageField.Place.HIDDEN), wrong);
        }
        assertThrows(IllegalArgumentException.class, () -> ParserExtensionBuilder.extension("radio")
                .titlePageField("Narrator", TitlePageField.Place.LEFT)
                .titlePageField("NARRATOR", TitlePageField.Place.RIGHT).build());
    }

    @Test
    void theMarksOfMarkupContainNoBuiltInMarkup() {
        Extensions.markup("radio.direction", "{{", "}}", InlineMarkup.Style.BOLD); // fine
        for (String wrong : new String[] {"", "*{", "_", "[[", "]]", "/*", "a\nb"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> Extensions.markup("radio.direction", wrong, "}}", InlineMarkup.Style.BOLD), wrong);
            assertThrows(IllegalArgumentException.class,
                    () -> Extensions.markup("radio.direction", "{{", wrong, InlineMarkup.Style.BOLD), wrong);
        }
        assertThrows(IllegalArgumentException.class, () -> ParserExtensionBuilder.extension("radio")
                .inlineMarkup("other.direction", "{{", "}}", InlineMarkup.Style.BOLD).build());
    }

    @Test
    void theParserChecksAnExtensionItDidNotBuild() {
        ParserExtension wrong = new Extensions.Built("Radio", List.of(), List.of(), List.of(), List.of(), List.of());
        assertThrows(IllegalArgumentException.class,
                () -> FountainParserFactory.create(new TestOptions(), List.of(wrong)));
    }
}
