package at.felixb.fountainizer.ui.editorui.editor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Style classes laid over parts of a highlighting. */
class SpanOverlayTest {

    private static final List<StyledSpan> SPANS = List.of(new StyledSpan(4, List.of("character")),
            new StyledSpan(6, List.of("dialogue")));

    @Test
    void withoutRangesTheSpansStay() {
        assertSame(SPANS, SpanOverlay.over(SPANS, List.of()));
    }

    @Test
    void overlappingRangesGiveTheirTextTheClassesOfAll() {
        List<StyledSpan> over = SpanOverlay.over(SPANS, List.of(new SpanOverlay.Range(2, 6, List.of("a")),
                new SpanOverlay.Range(5, 8, List.of("b"))));
        assertEquals(List.of(new StyledSpan(2, List.of("character")), new StyledSpan(2, List.of("character", "a")),
                new StyledSpan(1, List.of("dialogue", "a")), new StyledSpan(1, List.of("dialogue", "a", "b")),
                new StyledSpan(2, List.of("dialogue", "b")), new StyledSpan(2, List.of("dialogue"))), over);
    }

    @Test
    void theClassesComeInTheOrderOfTheRanges() {
        List<StyledSpan> over = SpanOverlay.over(SPANS, List.of(new SpanOverlay.Range(6, 7, List.of("late")),
                new SpanOverlay.Range(0, 10, List.of("whole"))));
        assertEquals(List.of("dialogue", "late", "whole"), over.get(2).styles());
    }

    @Test
    void emptyRangesAndWhatGoesBeyondTheTextAreLeftOut() {
        List<StyledSpan> over = SpanOverlay.over(SPANS, List.of(new SpanOverlay.Range(3, 3, List.of("empty")),
                new SpanOverlay.Range(8, 20, List.of("long"))));
        assertEquals(List.of(new StyledSpan(4, List.of("character")), new StyledSpan(4, List.of("dialogue")),
                new StyledSpan(2, List.of("dialogue", "long"))), over);
        assertEquals(10, over.stream().mapToInt(StyledSpan::length).sum());
    }
}
