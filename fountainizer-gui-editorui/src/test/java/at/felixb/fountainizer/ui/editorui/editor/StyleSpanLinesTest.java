package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.editor.StyleSpanLines;
import at.felixb.fountainizer.ui.editorui.editor.StyledSpan;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StyleSpanLinesTest {

    private static StyledSpan span(int length, String... styles) {
        return new StyledSpan(length, List.of(styles));
    }

    @Test
    void spansAreSplitIntoLinesWithoutTheLineBreaks() {
        // "ab\ncde": "ab", the line break, "cde"
        List<StyledSpan> spans = List.of(span(2, "a"), span(1), span(1, "b"), span(2, "c"));
        assertEquals(Optional.of(List.of(List.of(span(2, "a")), List.of(span(1, "b"), span(2, "c")))),
                StyleSpanLines.byLine(spans, List.of(2, 3)));
    }

    @Test
    void spansOfAnotherTextDoNotFit() {
        assertEquals(Optional.empty(), StyleSpanLines.byLine(List.of(span(4, "a")), List.of(2, 1)),
                "a span across the line break");
        assertEquals(Optional.empty(), StyleSpanLines.byLine(List.of(span(2, "a")), List.of(3)), "too short");
        assertEquals(Optional.empty(), StyleSpanLines.byLine(List.of(span(4, "a")), List.of(3)), "too long");
    }

    @Test
    void equalNeighborsJoinAndEmptySpansGo() {
        assertEquals(List.of(span(3, "a"), span(1, "b")),
                StyleSpanLines.merged(List.of(span(1, "a"), span(0, "x"), span(2, "a"), span(1, "b"))));
    }
}
