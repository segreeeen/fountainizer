package at.hsol.fountainizer.ui.editorui.editor;

import javafx.application.Platform;
import org.fxmisc.undo.UndoManager;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * What else to do when a change of the text is undone or done again, by the change as the undo manager keeps it:
 * the details of the characters go with renaming and merging (spec, 4.36).
 */
public final class UndoHooks {

    /** What to do besides the text when a change is undone, and when it is done again. */
    public record Hook(Runnable undone, Runnable redone) {
    }

    private final UndoManager<?> undoManager;
    /** Same object, not equal ones: the changes are told apart by identity. */
    private final Map<Object, Hook> hooks = new IdentityHashMap<>();
    /** The changes next to undo and to redo when the undo manager began an action; null: none. */
    private Object undoBefore;
    private Object redoBefore;

    UndoHooks(UndoManager<?> undoManager) {
        this.undoManager = undoManager;
        undoManager.performingActionProperty().addListener((observable, was, performing) -> performed(performing));
    }

    /** Runs {@code hook} when the change the undo manager made last is undone or done again. */
    void forLastChange(Hook hook) {
        Object done = undoManager.getNextUndo();
        if (done != null) {
            hooks.put(done, hook);
        }
    }

    /** Undo cannot go back before the text as it is now; the hooks of the changes before go too. */
    void forgetHistory() {
        undoManager.forgetHistory();
        hooks.clear();
    }

    /**
     * Before an undo or redo, notes what is next to undo and to redo; after it, runs the hook of the change that was
     * undone or done again. Later, so the undo manager has moved on.
     */
    private void performed(boolean performing) {
        if (performing) {
            undoBefore = undoManager.getNextUndo();
            redoBefore = undoManager.getNextRedo();
            return;
        }
        Object undone = undoBefore;
        Object redone = redoBefore;
        Platform.runLater(() -> {
            if (redone != null && undoManager.getNextUndo() == redone && hooks.containsKey(redone)) {
                hooks.get(redone).redone().run();
            } else if (undone != null && undoManager.getNextRedo() == undone && hooks.containsKey(undone)) {
                hooks.get(undone).undone().run();
            }
        });
    }
}
