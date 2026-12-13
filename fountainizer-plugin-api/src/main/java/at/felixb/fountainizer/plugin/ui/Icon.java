package at.felixb.fountainizer.plugin.ui;

import at.felixb.fountainizer.plugin.component.Component;

import java.util.List;
import java.util.Objects;

/**
 * A symbol, such as for an action in the toolbar. It is drawn the way the editor draws its own symbols,
 * so that it fits every palette: a few SVG paths on a square of 16 × 16 px, each in one of three roles.
 *
 * <pre>{@code
 * import static at.felixb.fountainizer.plugin.ui.Icon.*;
 *
 * Icon NOTES = Icon.of(frame("M3.5 1.5h9v13h-9z"), line("M5.5 5H10.5M5.5 8H10.5M5.5 11H8.5"));
 * }</pre>
 *
 * Coordinates that end in .5 put a line of 1 px on whole pixels, so that it stays sharp. An icon is also a building
 * block of its own ({@link Component}), in the size of the text around it.
 */
public record Icon(List<Path> paths) implements Component {

    /** What a path is in the symbol, and so how the editor colors it. */
    public enum Role {
        /** An outline in the color of the text, not filled. */
        FRAME,
        /** Something to point out: filled in the accent color of the palette, outlined in the color of the text. */
        ACCENT,
        /** Strokes in the color of the text, a little thicker, with round ends. */
        LINE
    }

    /**
     * One path of a symbol.
     *
     * @param svg  the path in the notation of SVG, such as {@code M1.5 2.5h13v11h-13z}
     * @param role how it is colored
     */
    public record Path(String svg, Role role) {

        /** @throws IllegalArgumentException if {@code svg} has signs that are not part of an SVG path */
        public Path {
            Objects.requireNonNull(role);
            if (!Objects.requireNonNull(svg).matches("[MmLlHhVvCcSsQqTtAaZz0-9.,eE+\\-\\s]+")) {
                throw new IllegalArgumentException("Not an SVG path: '" + svg + "'");
            }
        }
    }

    /** @throws IllegalArgumentException without paths */
    public Icon {
        paths = List.copyOf(paths);
        if (paths.isEmpty()) {
            throw new IllegalArgumentException("A symbol needs at least one path");
        }
    }

    /**
     * A symbol drawn from {@code paths}.
     *
     * @throws IllegalArgumentException without paths
     */
    public static Icon of(Path... paths) {
        return new Icon(List.of(paths));
    }

    /** An outline in the color of the text. */
    public static Path frame(String svg) {
        return new Path(svg, Role.FRAME);
    }

    /** Something pointed out, filled in the accent color. */
    public static Path accent(String svg) {
        return new Path(svg, Role.ACCENT);
    }

    /** Strokes in the color of the text. */
    public static Path line(String svg) {
        return new Path(svg, Role.LINE);
    }
}
