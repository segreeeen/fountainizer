package at.hsol.fountainizer.ui.editorui.window;

import at.hsol.fountainizer.ui.editorui.settings.Command;
import javafx.beans.property.Property;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Something the user can do in a window: from a menu, from the toolbar or with its shortcut. It is a
 * {@link Command}, which gives its id and its shortcut, together with what it does in the window it is started in.
 * An action either runs, or it switches something of the window on and off; the second kind gets a check mark in a
 * menu.
 */
public final class WindowAction {

    private final Command command;
    private final String name;
    /** What the action does; null for an action that switches. */
    private final Consumer<EditorWindow> run;
    /** What the action switches in a window; null for an action that runs. */
    private final Function<EditorWindow, Property<Boolean>> state;

    private WindowAction(Command command, String name, Consumer<EditorWindow> run,
                         Function<EditorWindow, Property<Boolean>> state) {
        this.command = Objects.requireNonNull(command);
        this.name = Objects.requireNonNull(name);
        this.run = run;
        this.state = state;
    }

    /**
     * An action that runs.
     *
     * @param name its text in a menu, with "…" if it opens a dialog
     * @param run  what it does in the window it is started in
     */
    public static WindowAction running(Command command, String name, Consumer<EditorWindow> run) {
        return new WindowAction(command, name, Objects.requireNonNull(run), null);
    }

    /**
     * An action that switches something on and off.
     *
     * @param name  its text in a menu
     * @param state what it switches in a window; the menu entry shows it and changes it
     */
    public static WindowAction switching(Command command, String name,
                                         Function<EditorWindow, Property<Boolean>> state) {
        return new WindowAction(command, name, null, Objects.requireNonNull(state));
    }

    public Command command() {
        return command;
    }

    /** The text of its menu entry. */
    public String name() {
        return name;
    }

    /** Does the action in {@code window}: runs it, or switches it over. */
    public void run(EditorWindow window) {
        if (state != null) {
            Property<Boolean> switched = state.apply(window);
            switched.setValue(!switched.getValue());
        } else {
            run.accept(window);
        }
    }

    /** What the action switches in {@code window}; empty for an action that only runs. */
    public Optional<Property<Boolean>> state(EditorWindow window) {
        return state == null ? Optional.empty() : Optional.of(state.apply(window));
    }
}
