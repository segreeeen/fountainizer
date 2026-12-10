package at.hsol.fountainizer.plugin.ui;

import at.hsol.fountainizer.plugin.component.Component;

import java.util.Objects;
import java.util.Optional;

/**
 * What a pane of the plugin shows (spec 7.3): its name, its symbol, and a component of building blocks (spec 7.8)
 * that the editor builds in every window and keeps up to date. Build one with {@link #builder} and add it with
 * {@code Ui.addPane}.
 *
 * <pre>{@code
 * context.ui().addPane(View.builder("sounds")
 *         .setName(messages.getString("pane.sounds"))
 *         .setIcon(SOUND_ICON)
 *         .showComponent(ItemList.of(sounds))
 *         .build());
 * }</pre>
 */
public final class View {

    private final String id;
    private final String name;
    private final Icon icon;
    private final Component component;

    private View(Builder builder) {
        id = builder.id;
        name = builder.name;
        icon = builder.icon;
        component = builder.component;
    }

    /** @param id unique among the views of the plugin; lower-case letters, digits, dots and hyphens */
    public static Builder builder(String id) {
        return new Builder(id);
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Optional<Icon> icon() {
        return Optional.ofNullable(icon);
    }

    public Component component() {
        return component;
    }

    public static final class Builder {

        private final String id;
        private String name;
        private Icon icon;
        private Component component;

        private Builder(String id) {
            if (!Objects.requireNonNull(id).matches("[a-z0-9.\\-]+")) {
                throw new IllegalArgumentException(
                        "The view id '" + id + "' may only have lower-case letters, digits, dots and hyphens");
            }
            this.id = id;
        }

        /** The name in its header and in the menu "View". Required. */
        public Builder setName(String name) {
            this.name = Objects.requireNonNull(name);
            return this;
        }

        /** Its symbol. */
        public Builder setIcon(Icon icon) {
            this.icon = Objects.requireNonNull(icon);
            return this;
        }

        /** Shows {@code component}. Required. */
        public Builder showComponent(Component component) {
            this.component = Objects.requireNonNull(component);
            return this;
        }

        /** @throws IllegalStateException without a name or without something to show */
        public View build() {
            if (name == null) {
                throw new IllegalStateException("The view " + id + " has no name");
            }
            if (component == null) {
                throw new IllegalStateException("The view " + id + " shows nothing: give it a component");
            }
            return new View(this);
        }
    }
}
