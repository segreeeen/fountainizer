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
    /** Whether it can be used for a target; null for an action that always can. */
    private final Function<ActionTarget, ? extends ObservableValue<Boolean>> enabled;
    /** What pressing and releasing its shortcut do; null for an action that only runs. */
    private final Held held;

    /** What an action that is held does when its shortcut is pressed and when it is released. */
    private record Held(Consumer<ActionTarget> press, Consumer<ActionTarget> release) {
    }

    private WindowAction(Command command, String name, String tip, Consumer<ActionTarget> run,
                         Function<EditorWindow, ? extends ObservableValue<Boolean>> state,
                         Function<ActionTarget, ? extends ObservableValue<Boolean>> enabled, Held held) {
        this.command = Objects.requireNonNull(command);
        this.name = Objects.requireNonNull(name);
        this.tip = Objects.requireNonNull(tip);
        this.run = Objects.requireNonNull(run);
        this.state = state;
        this.enabled = enabled;
        this.held = held;
    }

    /**
     * An action that runs.
     *
     * @param name its text in a menu and on a button, with "…" if it opens a dialog
     * @param run  what it does
     */
    public static WindowAction running(Command command, String name, Consumer<ActionTarget> run) {
        return new WindowAction(command, name, name, run, null, null, null);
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
        }, state, null, null);
    }

    /**
     * An action that runs and shows a state it does not set itself, such as bold: the button shows whether the text
     * at the cursor is bold, and the action makes it bold or not.
     *
     * @param state what it shows in a window
     */
    public static WindowAction showingState(Command command, String name, Consumer<ActionTarget> run,
                                            Function<EditorWindow, ? extends ObservableValue<Boolean>> state) {
        return new WindowAction(command, name, name, run, Objects.requireNonNull(state), null, null);
    }

    /**
     * An action that notices when its shortcut is pressed and when it is released (plugin spec, 7.1), such as to
     * speak while a key is held. Holding the key does not press it again. A click in a menu presses and releases at
     * once; its button in the toolbar is pressed and released with the mouse.
     */
    public static WindowAction held(Command command, String name, Consumer<ActionTarget> press,
                                    Consumer<ActionTarget> release) {
        Held held = new Held(Objects.requireNonNull(press), Objects.requireNonNull(release));
        return new WindowAction(command, name, name, target -> {
            press.accept(target);
            release.accept(target);
        }, null, null, held);
    }

    /** The same action with another tooltip on its button; without one, the tooltip is its name. */
    public WindowAction withTip(String tip) {
        return new WindowAction(command, name, tip, run, state, enabled, held);
    }

    /**
     * The same action, usable only while {@code enabled} is true for its target; at other times its menu entries and
     * buttons are greyed out and its shortcut does nothing.
     */
    public WindowAction enabledWhen(Function<ActionTarget, ? extends ObservableValue<Boolean>> enabled) {
        return new WindowAction(command, name, tip, run, state, Objects.requireNonNull(enabled), held);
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

    /** Does the action, if it can be used for {@code target}. */
    public void run(ActionTarget target) {
        if (isEnabled(target)) {
            run.accept(target);
        }
    }

    /** Whether pressing and releasing its shortcut are two things ({@link #held}). */
    public boolean isHeld() {
        return held != null;
    }

    /**
     * Presses an action that is held, if it can be used for {@code target}.
     *
     * @return whether it was pressed: only then it must be released
     */
    public boolean press(ActionTarget target) {
        if (held == null || !isEnabled(target)) {
            return false;
        }
        held.press().accept(target);
        return true;
    }

    /** Releases an action that is held, after {@link #press}; also if it cannot be used any more. */
    public void release(ActionTarget target) {
        if (held != null) {
            held.release().accept(target);
        }
    }

    /** Whether it can be used for {@code target}; empty for an action that always can. */
    public Optional<ObservableValue<Boolean>> enabled(ActionTarget target) {
        return enabled == null ? Optional.empty() : Optional.of(enabled.apply(target));
    }

    private boolean isEnabled(ActionTarget target) {
        return enabled(target).map(value -> !Boolean.FALSE.equals(value.getValue())).orElse(true);
    }

    /** The state the action shows in {@code window}; empty for an action without a state. */
    public Optional<ObservableValue<Boolean>> state(EditorWindow window) {
        return state == null ? Optional.empty() : Optional.of(state.apply(window));
    }
}
