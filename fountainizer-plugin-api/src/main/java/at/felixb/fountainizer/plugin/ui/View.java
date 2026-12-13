package at.felixb.fountainizer.plugin.ui;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.component.Component;
import at.felixb.fountainizer.plugin.component.Form;
import at.felixb.fountainizer.plugin.component.Item;
import at.felixb.fountainizer.plugin.component.ItemList;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a view in the script details or a pane of the plugin shows: its name, its symbol, and a component
 * of building blocks that the editor builds in every window and keeps up to date. Build one with
 * {@link #builder} and add it with {@code Ui.addDetailsView} or {@code Ui.addPane}.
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

    /** Unique among the views of the plugin. */
    public String id() {
        return id;
    }

    /** The name on its tab, in its header and in the menu "View". */
    public String name() {
        return name;
    }

    /** Its symbol on its tab; empty for the symbol all plugins share. */
    public Optional<Icon> icon() {
        return Optional.ofNullable(icon);
    }

    /** What it shows. */
    public Component component() {
        return component;
    }

    /** Builds a {@link View}; a name and something to show are required. */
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

        /** The name on its tab, in its header and in the menu "View". Required. */
        public Builder setName(String name) {
            this.name = Objects.requireNonNull(name);
            return this;
        }

        /** Its symbol, on its tab in the script details; without one, a symbol for all plugins. */
        public Builder setIcon(Icon icon) {
            this.icon = Objects.requireNonNull(icon);
            return this;
        }

        /** Shows {@code component}. Required. */
        public Builder showComponent(Component component) {
            this.component = Objects.requireNonNull(component);
            return this;
        }

        /** Shows {@code items} as a list like the scenes, with a filter field; short for an {@link ItemList}. */
        public Builder showItems(Value<List<Item>> items) {
            return showComponent(ItemList.of(items));
        }

        /** Shows {@code form}, as in a settings tab; any input is used at once. */
        public Builder showForm(Form form) {
            return showComponent(form);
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
