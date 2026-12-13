package at.felixb.fountainizer.plugin.component;

import java.util.List;
import java.util.Objects;

/**
 * Components next to each other, from the left. The space between them is {@link Gap#SMALL} unless set
 * otherwise; a component made with {@link Component#grow()} takes the space that is left.
 */
public final class Row implements Component {

    private final List<Component> children;
    private final Gap gap;
    private final Gap padding;
    private final Align align;

    private Row(List<Component> children, Gap gap, Gap padding, Align align) {
        this.children = children;
        this.gap = gap;
        this.padding = padding;
        this.align = align;
    }

    /** {@code children} next to each other, with a small gap between them. */
    public static Row of(Component... children) {
        return new Row(Components.listOf(children), Gap.SMALL, Gap.NONE, Align.CENTER);
    }

    /** {@code children} next to each other, with a small gap between them. */
    public static Row of(List<? extends Component> children) {
        return new Row(Components.listOf(children), Gap.SMALL, Gap.NONE, Align.CENTER);
    }

    /** The same, with {@code gap} between the components. */
    public Row withGap(Gap gap) {
        return new Row(children, Objects.requireNonNull(gap), padding, align);
    }

    /** The same, with {@code padding} around all of them. Without this there is none. */
    public Row withPadding(Gap padding) {
        return new Row(children, gap, Objects.requireNonNull(padding), align);
    }

    /** The same, with the components top, middle or bottom. Without this they are in the middle. */
    public Row withAlign(Align align) {
        return new Row(children, gap, padding, Objects.requireNonNull(align));
    }

    /** The components, from left to right. */
    public List<Component> children() {
        return children;
    }

    /** The space between the components. */
    public Gap gap() {
        return gap;
    }

    /** The space around all of them. */
    public Gap padding() {
        return padding;
    }

    /** Where the components are across the height. */
    public Align align() {
        return align;
    }
}
