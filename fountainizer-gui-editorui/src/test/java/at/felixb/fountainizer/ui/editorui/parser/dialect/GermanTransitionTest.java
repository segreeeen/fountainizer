package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** German transitions in capitals end in "ZU:" or "AUF:", like English ones in "TO:"; no ">" needed. */
class GermanTransitionTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text).content();
    }

    @Test
    void endingInZuOrAuf() {
        assertEquals(LineType.TRANSITION, parse("Etwas.\n\nSCHNITT AUF:\n\nMehr.").get(2).getLineType());
        assertEquals(LineType.TRANSITION, parse("Etwas.\n\nÜBERBLENDE ZU:\n\nMehr.").get(2).getLineType());
        assertEquals("ÜBERBLENDE ZU:", parse("Etwas.\n\nÜBERBLENDE ZU:\n\nMehr.").get(2).getText());
    }

    @Test
    void notInCapitalsOrWithoutEmptyLines() {
        assertNotEquals(LineType.TRANSITION, parse("Etwas.\n\nSie geht zu:\n\nMehr.").get(2).getLineType());
        assertNotEquals(LineType.TRANSITION, parse("Etwas.\n\nSCHNITT AUF:\nMehr.").get(2).getLineType());
    }
}
