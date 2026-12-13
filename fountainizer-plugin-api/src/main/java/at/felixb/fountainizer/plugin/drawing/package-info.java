/**
 * What a {@link at.felixb.fountainizer.plugin.component.Canvas} shows, and what the mouse and the keyboard do on it.
 * <p>
 * A {@link at.felixb.fountainizer.plugin.drawing.Drawing} is a list of
 * {@link at.felixb.fountainizer.plugin.drawing.Shape}s on a surface of its own units, scaled to the width of the canvas.
 * A shape with an id is named in the mouse events on it.
 *
 * <pre>{@code
 * Drawing progress = Drawing.of(100, 10, List.of(
 *         Shape.rect(0, 0, 60, 10).withFill(Color.ACCENT).withId("done"),
 *         Shape.rect(0, 0, 100, 10).withStroke(Color.TEXT, 1)));
 * Canvas canvas = Canvas.of(progress)
 *         .withOnMouse(event -> event.shapeId().ifPresent(id -> System.out.println("clicked " + id)));
 * }</pre>
 */
package at.felixb.fountainizer.plugin.drawing;
