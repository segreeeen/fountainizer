package at.felixb.fountainizer.core.api.parser.extension;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParserExtensionTest {

    @Test
    void anExtensionIsBuiltWithItsId() {
        assertEquals("at.example.radio-play", ParserExtension.builder("at.example.radio-play").build().id());
    }

    @Test
    void anIdHasOnlyLowerCaseLettersDigitsDotsAndHyphens() {
        for (String wrong : new String[] {"", "Radio", "radio play", "radio_play", "hörspiel"}) {
            assertThrows(IllegalArgumentException.class, () -> ParserExtension.builder(wrong).build(), wrong);
        }
        assertThrows(NullPointerException.class, () -> ParserExtension.builder(null));
    }

    @Test
    void theIdOfALineTypeStartsWithTheIdOfItsExtension() {
        CustomLineType sound = CustomLineType.builder("radio.sound", "Sound").build();
        assertEquals(List.of(sound), ParserExtension.builder("radio").lineType(sound).build().lineTypes());
        for (String wrong : new String[] {"sound", "radios.sound", "radio.", "other.sound"}) {
            CustomLineType type = CustomLineType.builder(wrong, "Sound").build();
            assertThrows(IllegalArgumentException.class,
                    () -> ParserExtension.builder("radio").lineType(type).build(), wrong);
        }
        assertThrows(IllegalArgumentException.class,
                () -> ParserExtension.builder("radio").lineType(sound).lineType(sound).build());
    }

    @Test
    void aLineTypeHasAValidIdAndAName() {
        assertThrows(IllegalArgumentException.class, () -> CustomLineType.builder("radio.Sound", "Sound").build());
        assertThrows(IllegalArgumentException.class, () -> CustomLineType.builder("radio.sound", " ").build());
        CustomLineType plain = CustomLineType.builder("radio.sound", "Sound").build();
        assertTrue(plain.spacing().isEmpty()); // as action
        assertFalse(plain.uppercase() || plain.bold() || plain.italic() || plain.underlined() || plain.printMarker());
        assertThrows(IllegalArgumentException.class, () -> Match.of(plain, -1));
    }

    @Test
    void anExtensionCannotBeChangedOnceBuilt() {
        List<CustomLineType> types = new ArrayList<>();
        ParserExtension extension = new ParserExtension("radio", types, List.of(), List.of(), List.of(), List.of());
        types.add(CustomLineType.builder("radio.sound", "Sound").build());
        assertTrue(extension.lineTypes().isEmpty());
    }

    @Test
    void aKeyOfTheTitlePageHasLettersAToZAndSpaces() {
        assertEquals("narrator in charge", TitlePageField.of("Narrator  in Charge", TitlePageField.Place.LEFT)
                .normalizedKey());
        for (String wrong : new String[] {"", "Geräusche", "Studio 2", " Studio", "Studio ", "Stu:dio",
                "A key that is much longer than this"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> TitlePageField.of(wrong, TitlePageField.Place.HIDDEN), wrong);
        }
        assertThrows(IllegalArgumentException.class, () -> ParserExtension.builder("radio")
                .titlePageField("Narrator", TitlePageField.Place.LEFT)
                .titlePageField("NARRATOR", TitlePageField.Place.RIGHT).build());
    }

    @Test
    void theMarksOfMarkupContainNoBuiltInMarkup() {
        InlineMarkup.of("radio.direction", "{{", "}}", InlineMarkup.Style.BOLD); // fine
        for (String wrong : new String[] {"", "*{", "_", "[[", "]]", "/*", "a\nb"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> InlineMarkup.of("radio.direction", wrong, "}}", InlineMarkup.Style.BOLD), wrong);
            assertThrows(IllegalArgumentException.class,
                    () -> InlineMarkup.of("radio.direction", "{{", wrong, InlineMarkup.Style.BOLD), wrong);
        }
        assertThrows(IllegalArgumentException.class, () -> ParserExtension.builder("radio")
                .inlineMarkup("other.direction", "{{", "}}", InlineMarkup.Style.BOLD).build());
    }
}
