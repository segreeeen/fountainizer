package at.felixb.fountainizer.plugin.component;

import java.util.List;
import java.util.Objects;

/**
 * Components in a grid with a fixed number of columns, filled row by row, such as labels and their fields
 * in two columns. A column is as wide as its widest component; a component made with {@link Component#grow()} lets
 * its column take the width that is left.
 */
public final class Grid implements Component {

    private final int columns;
    private final List<Component> children;
    private final Gap gap;

    private Grid(int columns, List<Component> children, Gap gap) {
        if (columns < 1) {
            throw new IllegalArgumentException("A grid needs at least one column, not " + columns);
        }
        this.columns = columns;
        this.children = children;
        this.gap = gap;
    }

    /** @throws IllegalArgumentException if {@code columns} is less than 1 */
    public static Grid of(int columns, Component... children) {
        return new Grid(columns, Components.listOf(children), Gap.SMALL);
    }

    /** @throws IllegalArgumentException if {@code columns} is less than 1 */
    public static Grid of(int columns, List<? extends Component> children) {
        return new Grid(columns, Components.listOf(children), Gap.SMALL);
    }

    /** The same, with {@code gap} between the rows and the columns. Without this it is {@link Gap#SMALL}. */
    public Grid withGap(Gap gap) {
        return new Grid(columns, children, Objects.requireNonNull(gap));
    }

    /** How many components are next to each other. */
    public int columns() {
        return columns;
    }

    /** The components, row by row from the top left. */
    public List<Component> children() {
        return children;
    }

    /** The space between the rows and the columns. */
    public Gap gap() {
        return gap;
    }
}
