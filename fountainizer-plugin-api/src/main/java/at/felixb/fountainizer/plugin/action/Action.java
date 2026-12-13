package at.felixb.fountainizer.plugin.action;

import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.plugin.ui.Icon;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Something the user can start: from a menu, the toolbar, a context menu or a keyboard shortcut. Build one
 * with {@link #builder} and register it with {@code PluginContext.actions().register(...)}.
 * <p>
 * An action either runs ({@link Builder#onRun}), switches something on and off ({@link Builder#toggleWith}), or
 * notices when its shortcut is pressed and released ({@link Builder#onPress}, {@link Builder#onRelease}).
 */
public final class Action {

    private final String id;
    private final String name;
    private final Shortcut defaultShortcut;
    private final List<Place> places;
    private final Predicate<ActionContext> enabledWhen;
    private final Consumer<ActionContext> onRun;
    private final Variable<Boolean> toggle;
    private final Consumer<ActionContext> onPress;
    private final Consumer<ActionContext> onRelease;
    private final Icon icon;

    private Action(Builder builder) {
        id = builder.id;
        name = builder.name;
        defaultShortcut = builder.defaultShortcut;
        places = builder.places.stream().anyMatch(Place::isInMenuBar) ? List.copyOf(builder.places)
                : withPluginsMenu(builder.places);
        enabledWhen = builder.enabledWhen;
        onRun = builder.onRun;
        toggle = builder.toggle;
        onPress = builder.onPress;
        onRelease = builder.onRelease;
        icon = builder.icon;
    }

    private static List<Place> withPluginsMenu(List<Place> places) {
        List<Place> all = new ArrayList<>(places);
        all.add(Place.PLUGINS_MENU);
        return List.copyOf(all);
    }

    /**
     * Starts an action with {@code id}: unique among the actions of the plugin; lower-case letters, digits, dots and hyphens.
     */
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

    /** The shortcut it has until the user changes it; empty if it has none. */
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

    /**
     * Whether the action notices pressing and releasing ({@link #onPress()}, {@link #onRelease()}) instead of
     * running or switching.
     */
    public boolean isHeld() {
        return onPress != null || onRelease != null;
    }

    /** What happens when its shortcut is pressed; empty if nothing does. */
    public Optional<Consumer<ActionContext>> onPress() {
        return Optional.ofNullable(onPress);
    }

    /** What happens when its shortcut is released; empty if nothing does. */
    public Optional<Consumer<ActionContext>> onRelease() {
        return Optional.ofNullable(onRelease);
    }

    /** Its symbol in the toolbar; without one, its button shows its name. */
    public Optional<Icon> icon() {
        return Optional.ofNullable(icon);
    }

    /** Builds an {@link Action}; a name, at least one place in the menu bar and what it does are required. */
    public static final class Builder {

        private final String id;
        private String name;
        private Shortcut defaultShortcut;
        private List<Place> places = List.of();
        private Predicate<ActionContext> enabledWhen = context -> true;
        private Consumer<ActionContext> onRun;
        private Variable<Boolean> toggle;
        private Consumer<ActionContext> onPress;
        private Consumer<ActionContext> onRelease;
        private Icon icon;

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
         * The symbol of the action's button in the toolbar, drawn in the colors of the palette. Without one, the
         * button shows the action's name.
         */
        public Builder setIcon(Icon icon) {
            this.icon = Objects.requireNonNull(icon);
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

        /** What happens when the user starts the action. Runs on the plugin's thread. */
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

        /**
         * What happens when the user presses the action's shortcut, for holding a key down, such as to speak while
         * it is held. Holding the key down does not repeat it. A click in a menu presses and releases at once; a
         * button in the toolbar is pressed and released with the mouse. Runs on the plugin's thread.
         */
        public Builder onPress(Consumer<ActionContext> handler) {
            this.onPress = Objects.requireNonNull(handler);
            return this;
        }

        /**
         * What happens when the user releases the action's shortcut, after {@link #onPress}. Also when the window
         * loses the focus while the key is held, so that every press has its release. Runs on the plugin's thread.
         */
        public Builder onRelease(Consumer<ActionContext> handler) {
            this.onRelease = Objects.requireNonNull(handler);
            return this;
        }

        /**
         * @throws IllegalStateException without a name, or unless the action does exactly one of: run
         *                               ({@link #onRun}), switch ({@link #toggleWith}), or notice pressing and
         *                               releasing ({@link #onPress}, {@link #onRelease})
         */
        public Action build() {
            if (name == null) {
                throw new IllegalStateException("The action " + id + " has no name");
            }
            boolean held = onPress != null || onRelease != null;
            int kinds = (onRun != null ? 1 : 0) + (toggle != null ? 1 : 0) + (held ? 1 : 0);
            if (kinds != 1) {
                throw new IllegalStateException("The action " + id
                        + " needs exactly one of onRun, toggleWith, or onPress and onRelease");
            }
            return new Action(this);
        }
    }
}
