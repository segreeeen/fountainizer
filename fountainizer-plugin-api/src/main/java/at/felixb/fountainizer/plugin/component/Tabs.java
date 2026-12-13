package at.felixb.fountainizer.plugin.component;

import java.util.List;
import java.util.Objects;

/** Components on tabs, one shown at a time. */
public final class Tabs implements Component {

    /** One tab: its name, and what it shows. */
    public static final class Tab {

        private final String name;
        private final Component content;

        private Tab(String name, Component content) {
            this.name = Objects.requireNonNull(name);
            this.content = Objects.requireNonNull(content);
        }

        /** A tab with the name {@code name} that shows {@code content}. */
        public static Tab of(String name, Component content) {
            return new Tab(name, content);
        }

        /** The name on the tab. */
        public String name() {
            return name;
        }

        /** What the tab shows. */
        public Component content() {
            return content;
        }
    }

    private final List<Tab> tabs;

    private Tabs(List<Tab> tabs) {
        if (tabs.isEmpty()) {
            throw new IllegalArgumentException("Tabs need at least one tab");
        }
        this.tabs = tabs;
    }

    /** @throws IllegalArgumentException without tabs */
    public static Tabs of(Tab... tabs) {
        return new Tabs(Components.listOf(tabs));
    }

    /** @throws IllegalArgumentException without tabs */
    public static Tabs of(List<Tab> tabs) {
        return new Tabs(Components.listOf(tabs));
    }

    /** The tabs, from left to right. */
    public List<Tab> tabs() {
        return tabs;
    }
}
