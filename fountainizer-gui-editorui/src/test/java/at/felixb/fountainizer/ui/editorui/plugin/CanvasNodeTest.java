package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.drawing.Drawing;
import at.felixb.fountainizer.plugin.drawing.Shape;
import javafx.application.Platform;
import javafx.scene.Node;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A canvas of a plugin: its shapes, its size, and where the mouse is in the units of the drawing. */
class CanvasNodeTest {

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        CompletableFuture<T> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                done.complete(action.call());
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        return done.get(10, TimeUnit.SECONDS);
    }

    @Test
    void theTopShapeWithAnIdUnderThePointIsFound() throws Exception {
        fx(() -> {
            List<Node> nodes = List.of(
                    CanvasNode.node(Shape.rect(0, 0, 100, 20).withId("track")),
                    CanvasNode.node(Shape.rect(10, 5, 20, 10).withId("sound-1")),
                    CanvasNode.node(Shape.rect(15, 5, 2, 10))); // no id: the mouse goes through it
            assertEquals(Optional.of("sound-1"), CanvasNode.shapeAt(nodes, 16, 8));
            assertEquals(Optional.of("track"), CanvasNode.shapeAt(nodes, 50, 8));
            assertEquals(Optional.empty(), CanvasNode.shapeAt(nodes, 50, 30));
            return null;
        });
    }

    @Test
    void colorsOfThePaletteFollowIt() throws Exception {
        fx(() -> {
            Node node = CanvasNode.node(Shape.circle(5, 5, 2).withFill(Color.ACCENT).withStroke(Color.hex("#3a7bd5"), 0.5));
            assertTrue(node.getStyle().contains("-fx-fill: -fe-accent;"), node.getStyle());
            assertTrue(node.getStyle().contains("-fx-stroke: #3a7bd5;"), node.getStyle());
            assertTrue(CanvasNode.node(Shape.text(0, 10, "Tür", 8)).getStyle().contains("-fx-font-size: 8.0px;"));
            return null;
        });
    }

    @Test
    void theDrawingIsScaledToTheWidthAndTheHeightFollows() throws Exception {
        fx(() -> {
            CanvasNode canvas = new CanvasNode(Runnable::run, Optional.empty(), Optional.empty());
            Drawing drawing = Drawing.of(200, 50, List.of(Shape.rect(0, 0, 10, 10)));
            canvas.show(drawing);
            return null;
        });
        // the drawing is shown with the next frame; without a window, soon after
        fx(() -> null);
        fx(() -> {
            assertEquals(2.0, CanvasNode.scaleFor(400, Drawing.empty(200, 50)));
            return null;
        });
    }

    @Test
    void aNewDrawingReplacesTheShapes() throws Exception {
        CanvasNode canvas = fx(() -> new CanvasNode(Runnable::run, Optional.empty(), Optional.empty()));
        fx(() -> {
            canvas.show(Drawing.of(200, 50, List.of(Shape.rect(0, 0, 10, 10))));
            canvas.show(Drawing.of(200, 50, List.of(Shape.rect(0, 0, 10, 10), Shape.circle(5, 5, 2))));
            return null;
        });
        fx(() -> null); // the frame
        fx(() -> {
            assertEquals(2, canvas.shapeNodes().size(), "only the newest drawing of the frame was drawn");
            assertEquals(100.0, canvas.prefHeight(400));
            return null;
        });
    }
}
