package at.hsol.fountainizer.core.api.parser.extension;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
