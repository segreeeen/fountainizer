package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.parser.extension.Extensions;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The markup of parser extensions in a line, found by the rule of the parser. */
class MarkupScannerTest {

    private static final InlineMarkup DIRECTION = Extensions.markup("radio.direction", "{{", "}}",
            InlineMarkup.Style.ITALIC);
    private static final InlineMarkup BRACE = Extensions.markup("radio.brace", "{", "}", InlineMarkup.Style.BOLD);

    private static List<String> found(String line, List<InlineMarkup> markups) {
        return MarkupScanner.scan(line, markups).stream()
                .map(m -> m.markup().id() + " " + line.substring(m.start(), m.end())).toList();
    }

    @Test
    void theRangeHasTheMarks() {
        assertEquals(List.of("radio.direction {{slowly}}", "radio.direction {{again}}"),
                found("Anna {{slowly}} speaks, {{again}}.", List.of(DIRECTION)));
    }

    @Test
    void anOpeningMarkWithoutAClosingOneIsText() {
        assertEquals(List.of(), found("Anna {{slowly speaks.", List.of(DIRECTION)));
    }

    @Test
    void whereTwoCouldStartTheFirstInTheOrderWins() {
        assertEquals(List.of("radio.direction {{x}}"), found("{{x}}", List.of(DIRECTION, BRACE)));
        assertEquals(List.of("radio.brace {{x}"), found("{{x}}", List.of(BRACE, DIRECTION)));
    }

    @Test
    void markupDoesNotNest() {
        assertEquals(List.of("radio.direction {{a {b} c}}"), found("{{a {b} c}}", List.of(DIRECTION, BRACE)));
    }

    @Test
    void withoutMarkupNothingIsFound() {
        assertEquals(List.of(), found("Anna {{slowly}} speaks.", List.of()));
    }
}
