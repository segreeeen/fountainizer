package at.hsol.fountainizer.plugin.component;

import java.util.List;
import java.util.Objects;

/**
 * Components below each other, from the top (spec 7.8). The space between them is {@link Gap#SMALL} unless set
 * otherwise; a component made with {@link Component#grow()} takes the space that is left.
 */
public final class Column implements Component {

    private final List<Component> children;
    private final Gap gap;
    private final Gap padding;
    private final Align align;

    private Column(List<Component> children, Gap gap, Gap padding, Align align) {
        this.children = children;
        this.gap = gap;
        this.padding = padding;
        this.align = align;
    }

    public static Column of(Component... children) {
        return new Column(Components.listOf(children), Gap.SMALL, Gap.NONE, Align.START);
    }

    public static Column of(List<? extends Component> children) {
        return new Column(Components.listOf(children), Gap.SMALL, Gap.NONE, Align.START);
    }

    /** The same, with {@code gap} between the components. */
    public Column withGap(Gap gap) {
        return new Column(children, Objects.requireNonNull(gap), padding, align);
    }

    /** The same, with {@code padding} around all of them. Without this there is none. */
    public Column withPadding(Gap padding) {
        return new Column(children, gap, Objects.requireNonNull(padding), align);
    }

    /** The same, with the components left, middle or right. Without this they are at the left. */
    public Column withAlign(Align align) {
        return new Column(children, gap, padding, Objects.requireNonNull(align));
    }

    public List<Component> children() {
        return children;
    }

    public Gap gap() {
        return gap;
    }

    public Gap padding() {
        return padding;
    }

    public Align align() {
        return align;
    }
}
