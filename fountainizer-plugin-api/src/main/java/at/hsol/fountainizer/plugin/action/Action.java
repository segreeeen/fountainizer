package at.hsol.fountainizer.plugin.action;

import at.hsol.fountainizer.plugin.Variable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Something the user can start: from a menu, the toolbar, a context menu or a keyboard shortcut (spec 7.1). Build one
 * with {@link #builder} and register it with {@code PluginContext.actions().register(...)}.
 * <p>
 * An action either runs ({@link Builder#onRun}) or switches something on and off ({@link Builder#toggleWith}).
 */
public final class Action {

    private final String id;
    private final String name;
    private final Shortcut defaultShortcut;
    private final List<Place> places;
    private final Predicate<ActionContext> enabledWhen;
    private final Consumer<ActionContext> onRun;
    private final Variable<Boolean> toggle;

    private Action(Builder builder) {
        id = builder.id;
        name = builder.name;
        defaultShortcut = builder.defaultShortcut;
        places = builder.places.stream().anyMatch(Place::inMenuBar) ? List.copyOf(builder.places)
                : withPluginsMenu(builder.places);
        enabledWhen = builder.enabledWhen;
        onRun = builder.onRun;
        toggle = builder.toggle;
    }

    private static List<Place> withPluginsMenu(List<Place> places) {
        List<Place> all = new ArrayList<>(places);
        all.add(Place.PLUGINS_MENU);
        return List.copyOf(all);
    }

    public static Builder builder(String id) {
        return new Builder(id);
    }

    /** Unique among the actions of the plugin; lower-case letters, digits, dots and hyphens. */
    public String id() {
        return id;
    }

    /** The text in menus and in the shortcut settings. */
    public String name() {
        return name;
    }

    public Optional<Shortcut> defaultShortcut() {
        return Optional.ofNullable(defaultShortcut);
    }

    /** Where the action appears; always at least one menu of the menu bar. */
    public List<Place> places() {
        return places;
    }

    /** When the action can be used; tested on the plugin's thread. */
    public Predicate<ActionContext> enabledWhen() {
        return enabledWhen;
    }

    /** What it does; empty for an action that switches ({@link #toggle()}). */
    public Optional<Consumer<ActionContext>> onRun() {
        return Optional.ofNullable(onRun);
    }

    /** What it switches; empty for an action that runs ({@link #onRun()}). */
    public Optional<Variable<Boolean>> toggle() {
        return Optional.ofNullable(toggle);
    }

    public static final class Builder {

        private final String id;
        private String name;
        private Shortcut defaultShortcut;
        private List<Place> places = List.of();
        private Predicate<ActionContext> enabledWhen = context -> true;
        private Consumer<ActionContext> onRun;
        private Variable<Boolean> toggle;

        private Builder(String id) {
            this.id = Objects.requireNonNull(id);
            if (!id.matches("[a-z0-9.\\-]+")) {
                throw new IllegalArgumentException(
                        "The action id '" + id + "' may only have lower-case letters, digits, dots and hyphens");
            }
        }

        /** The text in menus and in the shortcut settings. Required. */
        public Builder setName(String name) {
            this.name = Objects.requireNonNull(name);
            return this;
        }

        /**
         * The shortcut the action has until the user changes it in the settings, for example
         * {@code Shortcut.of(Key.W, Modifier.SHORTCUT, Modifier.ALT)}. If another action already uses the shortcut,
         * the action gets none and the editor tells the user.
         */
        public Builder setDefaultShortcut(Shortcut shortcut) {
            this.defaultShortcut = Objects.requireNonNull(shortcut);
            return this;
        }

        /**
         * Where the action appears: in menus, in the toolbar, in context menus. If none of the places is a menu of
         * the menu bar, the action also goes into the "Plugins" menu.
         */
        public Builder showIn(Place... places) {
            this.places = List.of(places);
            return this;
        }

        /**
         * When the action can be used; at other times its menu entries and buttons are greyed out. The condition is
         * tested on the plugin's thread whenever the script changes, so it must be quick.
         */
        public Builder enabledWhen(Predicate<ActionContext> condition) {
            this.enabledWhen = Objects.requireNonNull(condition);
            return this;
        }

        /** What happens when the user starts the action. Runs on the plugin's thread (spec 6.2). */
        public Builder onRun(Consumer<ActionContext> handler) {
            this.onRun = Objects.requireNonNull(handler);
            return this;
        }

        /**
         * Makes the action an on/off switch: its menu entry has a check mark and its toolbar button stays pressed
         * while {@code state} is true. Starting the action flips {@code state}.
         */
        public Builder toggleWith(Variable<Boolean> state) {
            this.toggle = Objects.requireNonNull(state);
            return this;
        }

        /** @throws IllegalStateException without a name, or without exactly one of onRun and toggleWith */
        public Action build() {
            if (name == null) {
                throw new IllegalStateException("The action " + id + " has no name");
            }
            if ((onRun == null) == (toggle == null)) {
                throw new IllegalStateException("The action " + id + " needs either onRun or toggleWith");
            }
            return new Action(this);
        }
    }
}
