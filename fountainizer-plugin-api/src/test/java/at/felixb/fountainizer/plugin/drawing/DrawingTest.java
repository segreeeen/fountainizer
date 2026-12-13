package at.felixb.fountainizer.plugin.drawing;

import at.felixb.fountainizer.plugin.component.Color;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DrawingTest {

    @Test
    void aDrawingHasASizeAndItsShapes() {
        assertThrows(IllegalArgumentException.class, () -> Drawing.empty(0, 10));
        assertThrows(IllegalArgumentException.class, () -> Drawing.empty(10, Double.NaN));
        Drawing drawing = Drawing.of(200, 50, List.of(Shape.rect(0, 0, 10, 10)));
        assertEquals(Drawing.of(200, 50, List.of(Shape.rect(0, 0, 10, 10))), drawing);
    }

    @Test
    void shapesHaveDefaultsAndCopiesWithChanges() {
        Shape line = Shape.line(0, 0, 10, 10);
        assertEquals(Optional.of(Color.TEXT), line.strokeColor());
        assertEquals(Optional.empty(), line.fillColor());
        Shape block = Shape.rect(1, 2, 3, 4).withFill(Color.ACCENT).withStroke(Color.COMMENT, 0.5).withId("sound-1");
        assertEquals(List.of(1.0, 2.0, 3.0, 4.0), block.numbers());
        assertEquals(Optional.of(Color.ACCENT), block.fillColor());
        assertEquals(0.5, block.strokeWidth());
        assertEquals(Optional.of("sound-1"), block.id());
        assertEquals(Optional.of("Tür"), Shape.text(0, 10, "Tür", 8).content());
    }

    @Test
    void wrongNumbersAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> Shape.rect(0, 0, -1, 2));
        assertThrows(IllegalArgumentException.class, () -> Shape.circle(0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> Shape.text(0, 0, "x", 0));
        assertThrows(IllegalArgumentException.class, () -> Shape.line(0, Double.POSITIVE_INFINITY, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> Shape.line(0, 0, 1, 1).withStroke(Color.TEXT, -1));
    }
}
