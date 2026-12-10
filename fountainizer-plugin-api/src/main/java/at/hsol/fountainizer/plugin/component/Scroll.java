package at.hsol.fountainizer.plugin.component;

import java.util.Objects;

/**
 * A component that can be scrolled up and down when it is higher than the space it has (spec 7.8). It is as wide
 * as the space; whatever is wider is cut off.
 */
public final class Scroll implements Component {

    private final Component content;

    private Scroll(Component content) {
        this.content = content;
    }

    public static Scroll of(Component content) {
        return new Scroll(Objects.requireNonNull(content));
    }

    public Component content() {
        return content;
    }
}
