package at.hsol.fountainizer.plugin.component;

import java.util.Objects;

/** A component under a heading that can be clicked to fold it away and to show it again (spec 7.8). */
public final class Section implements Component {

    private final String heading;
    private final Component content;
    private final boolean expanded;

    private Section(String heading, Component content, boolean expanded) {
        this.heading = heading;
        this.content = content;
        this.expanded = expanded;
    }

    /** A section that is open at first. */
    public static Section of(String heading, Component content) {
        return new Section(Objects.requireNonNull(heading), Objects.requireNonNull(content), true);
    }

    /** The same, open at first if {@code expanded}, otherwise folded away. Without this it is open. */
    public Section withExpanded(boolean expanded) {
        return new Section(heading, content, expanded);
    }

    public String heading() {
        return heading;
    }

    public Component content() {
        return content;
    }

    /** Whether it is open at first. */
    public boolean expanded() {
        return expanded;
    }
}
