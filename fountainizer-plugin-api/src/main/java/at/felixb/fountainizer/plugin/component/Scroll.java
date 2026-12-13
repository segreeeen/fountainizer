package at.felixb.fountainizer.plugin.component;

import java.util.Objects;

/**
 * A component that can be scrolled up and down when it is higher than the space it has. It is as wide
 * as the space; whatever is wider is cut off.
 */
public final class Scroll implements Component {

    private final Component content;

    private Scroll(Component content) {
        this.content = content;
    }

    /** {@code content}, with scroll bars when it does not fit. */
    public static Scroll of(Component content) {
        return new Scroll(Objects.requireNonNull(content));
    }

    /** What scrolls. */
    public Component content() {
        return content;
    }
}
