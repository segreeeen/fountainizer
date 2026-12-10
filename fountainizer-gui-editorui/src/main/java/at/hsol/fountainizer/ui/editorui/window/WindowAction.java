package at.hsol.fountainizer.ui.editorui.window;

import at.hsol.fountainizer.ui.editorui.settings.Command;
import javafx.beans.property.Property;
import javafx.beans.value.ObservableValue;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Something the user can do in a window: from a menu, from the toolbar or with its shortcut. It is a
 * {@link Command}, which gives its id and its shortcut, together with what it does with its {@link ActionTarget}: the
 * window it was started in and the script it is for.
 * <p>
 * An action can show a state, as a check mark in a menu or a pressed button in the toolbar: what it switches on and
 * off ({@link #switching}), or something it does not set itself, such as whether the text at the cursor is bold
 * ({@link #showingState}).
 */
public final class WindowAction {

    private final Command command;
    private final String name;
    private final String tip;
    private final Consumer<ActionTarget> run;
    /** The state it shows in a window; null for an action without a state. */
    private final Function<EditorWindow, ? extends ObservableValue<Boolean>> state;

    private WindowAction(Command command, String name, String tip, Consumer<ActionTarget> run,
                         Function<EditorWindow, ? extends ObservableValue<Boolean>> state) {
        this.command = Objects.requireNonNull(command);
        this.name = Objects.requireNonNull(name);
        this.tip = Objects.requireNonNull(tip);
        this.run = Objects.requireNonNull(run);
        this.state = state;
    }

    /**
     * An action that runs.
     *
     * @param name its text in a menu and on a button, with "…" if it opens a dialog
     * @param run  what it does
     */
    public static WindowAction running(Command command, String name, Consumer<ActionTarget> run) {
        return new WindowAction(command, name, name, run, null);
    }

    /**
     * An action that switches something on and off.
     *
     * @param state what it switches in a window
     */
    public static WindowAction switching(Command command, String name,
                                         Function<EditorWindow, ? extends Property<Boolean>> state) {
        Objects.requireNonNull(state);
        return new WindowAction(command, name, name, target -> {
            Property<Boolean> switched = state.apply(target.window());
            switched.setValue(!switched.getValue());
        }, state);
    }

    /**
     * An action that runs and shows a state it does not set itself, such as bold: the button shows whether the text
     * at the cursor is bold, and the action makes it bold or not.
     *
     * @param state what it shows in a window
     */
    public static WindowAction showingState(Command command, String name, Consumer<ActionTarget> run,
                                            Function<EditorWindow, ? extends ObservableValue<Boolean>> state) {
        return new WindowAction(command, name, name, run, Objects.requireNonNull(state));
    }

    /** The same action with another tooltip on its button; without one, the tooltip is its name. */
    public WindowAction withTip(String tip) {
        return new WindowAction(command, name, tip, run, state);
    }

    public Command command() {
        return command;
    }

    /** The text of its menu entry or its button. */
    public String name() {
        return name;
    }

    /** The tooltip of its button, without the shortcut. */
    public String tip() {
        return tip;
    }

    /** Does the action. */
    public void run(ActionTarget target) {
        run.accept(target);
    }

    /** The state the action shows in {@code window}; empty for an action without a state. */
    public Optional<ObservableValue<Boolean>> state(EditorWindow window) {
        return state == null ? Optional.empty() : Optional.of(state.apply(window));
    }
}
