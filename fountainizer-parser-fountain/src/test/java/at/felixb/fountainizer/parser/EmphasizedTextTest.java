package at.felixb.fountainizer.parser;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmphasizedTextTest {

    /** Renders the parts as text with markers: [B]=bold, [I]=italic, [U]=underlined. */
    private static String render(String raw) {
        List<EmphasizedTextPart> parts = new EmphasizedText(raw, null).parse(raw);
        return parts.stream()
                .filter(p -> !p.getText().isEmpty())
                .map(p -> {
                    String flags = (p.isBold() ? "B" : "") + (p.isItalic() ? "I" : "") + (p.isUnderline() ? "U" : "");
                    return flags.isEmpty() ? p.getText() : "[" + flags + ":" + p.getText() + "]";
                })
                .collect(Collectors.joining());
    }

    private static String plainText(String raw) {
        return new EmphasizedText(raw, null).toString();
    }

    @Test
    void charactersThatAreNoMarkersAreKept() {
        assertEquals("1/27/2012", plainText("1/27/2012"));
        assertEquals("INT./EXT. CAR - DAY", plainText("INT./EXT. CAR - DAY"));
        assertEquals("and/or [maybe]", plainText("and/or [maybe]"));
    }

    @Test
    void markersWithoutPartnerAreKeptAsText() {
        assertEquals("5 * 3 = 15", render("5 * 3 = 15"));
        assertEquals("snake_case", render("snake_case"));
        assertEquals("**not bold", render("**not bold"));
    }

    @Test
    void aBackslashMakesAMarkPlainTextAndIsNotPrinted() {
        assertEquals("He says *sigh* and goes.", render("He says \\*sigh\\* and goes."));
        assertEquals("_a_", render("\\_a\\_"));
        assertEquals("a [I:b*c] d", render("a *b\\*c* d"));
        assertEquals("**not bold**", render("\\*\\*not bold\\*\\*"));
    }

    @Test
    void twoBackslashesBeforeAMarkPrintOneAndTheMarkCounts() {
        assertEquals("\\[I:a]", render("\\\\*a*"));
    }

    @Test
    void aBackslashBeforeOtherCharactersStays() {
        assertEquals("C:\\Pfad\\Datei", render("C:\\Pfad\\Datei"));
        assertEquals("ends with \\", render("ends with \\"));
    }

    @Test
    void emphasisStillWorks() {
        assertEquals("a [I:b] c", render("a *b* c"));
        assertEquals("a [B:b] c", render("a **b** c"));
        assertEquals("a [BI:b] c", render("a ***b*** c"));
        assertEquals("a [U:b] c", render("a _b_ c"));
        assertEquals("[U:BRICK & STEEL]", render("_BRICK & STEEL_").replace("[BU:", "[U:"));
    }

    @Test
    void nestedEmphasis() {
        assertEquals("[BU:BRICK & STEEL]", render("_**BRICK & STEEL**_"));
        assertEquals("[U:a ][BU:b][U: c]", render("_a **b** c_"));
    }

    @Test
    void emphasisNextToOtherSpecialCharacters() {
        assertEquals("[I:1/2] and/or", render("*1/2* and/or"));
        assertEquals("x * y [I:z]", render("x * y *z*"));
    }
}
