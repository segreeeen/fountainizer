package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What an action works on: the window it was started in, and the script it is for. From the menu bar, the toolbar
 * or with a shortcut that is the script in front; from the context menu of a tab it is the script of that tab, which
 * need not be in front.
 */
public final class ActionTarget {

    private final EditorWindow window;
    private final Supplier<Optional<ScriptDocument>> script;
    private final boolean inFront;

    private ActionTarget(EditorWindow window, Supplier<Optional<ScriptDocument>> script, boolean inFront) {
        this.window = Objects.requireNonNull(window);
        this.script = script;
        this.inFront = inFront;
    }

    /**
     * The script in front of {@code window} at the time it is asked for, so that one target serves the menu bar for
     * as long as it is there; none while the window has no script.
     */
    public static ActionTarget inFront(EditorWindow window) {
        return new ActionTarget(window, window::selected, true);
    }

    /** {@code script} in {@code window}, such as the script of a tab whose context menu was opened. */
    public static ActionTarget of(EditorWindow window, ScriptDocument script) {
        Optional<ScriptDocument> fixed = Optional.of(script);
        return new ActionTarget(window, () -> fixed, false);
    }

    public EditorWindow window() {
        return window;
    }

    public Optional<ScriptDocument> script() {
        return script.get();
    }

    /** Whether the target is whatever script is in front of the window, rather than one script. */
    public boolean isInFront() {
        return inFront;
    }
}
