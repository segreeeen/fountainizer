package at.hsol.fountainizer.ui.editorui.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

/**
 * The editor's own history for undo and redo (plugin spec, 12.2), in place of the one of RichTextFX. It behaves as
 * that one did, but for one thing:
 * <ul>
 *     <li>a change that follows right on the one before (typing on, pasting where the typing ended, the backspace key
 *     again) is merged into its step, unless half a second has passed since the last change or merging was
 *     prevented ({@link #preventMerge()}, for the toolbar and renaming);</li>
 *     <li>unlike RichTextFX, removing after writing, or writing after removing, starts a new step: what was removed
 *     right after typing comes back with undo, instead of going away together with what was typed;</li>
 *     <li>after an undo or a redo, the next change is a new step, and what could be redone is gone.</li>
 * </ul>
 * A step may have a hook ({@link UndoHook}), run after its text is undone or done again.
 * <p>
 * The editor tells it of every step of changes ({@link #changed}); it records those of the user and of plugins, and
 * forgets everything when the whole text is replaced ({@link ChangeOrigin#LOAD}). Used on the JavaFX thread only.
 */
final class UndoHistory {

    /** After this pause since the last change, the next one is a new step. */
    static final long MERGE_PAUSE_NANOS = 500_000_000L;

    /** One step: its changes, in order, and what else to do when it is undone or redone. */
    private static final class Step {
        private final List<TextChange> changes;
        private UndoHook hook;

        Step(List<TextChange> changes, UndoHook hook) {
            this.changes = List.copyOf(changes);
            this.hook = hook;
        }
    }

    private final List<Step> steps = new ArrayList<>();
    /** The steps before it can be undone, those from it on redone. */
    private int position;
    /** Whether the next change may be merged into the last step. */
    private boolean canMerge;
    /** Whether the last change recorded only removed text: writing after it is a new step, and the other way. */
    private boolean lastRemoved;
    /** When the last change came, by {@link #clock}. */
    private long lastChangeAt;
    private final LongSupplier clock;
    /** Makes changes in the text, with the origin they are made with. */
    private final BiConsumer<List<TextChange>, ChangeOrigin> apply;

    /**
     * @param apply makes changes in the text, one after the other, as one step with the given origin (undo or redo),
     *              and tells this history of them as of every other step
     * @param clock the time in nanoseconds, such as {@link System#nanoTime()}
     */
    UndoHistory(BiConsumer<List<TextChange>, ChangeOrigin> apply, LongSupplier clock) {
        this.apply = Objects.requireNonNull(apply);
        this.clock = Objects.requireNonNull(clock);
    }

    /** A step of changes was made in the text. */
    void changed(ChangeSet step) {
        long now = clock.getAsLong();
        boolean soon = now - lastChangeAt < MERGE_PAUSE_NANOS;
        lastChangeAt = now;
        switch (step.origin()) {
            case TYPED, PLUGIN -> record(step.changes(), soon);
            case LOAD -> forget();
            case UNDO, REDO, REMOTE -> {
                // undo and redo are made here; changes from elsewhere are not steps of the user's (plugin spec, 8.3)
            }
        }
    }

    private void record(List<TextChange> changes, boolean soon) {
        dropRedo();
        boolean removed = removesOnly(changes);
        boolean sameKind = removed == lastRemoved;
        lastRemoved = removed;
        if (canMerge && soon && sameKind && position > 0) {
            Step last = steps.get(position - 1);
            List<TextChange> merged = merged(last.changes, changes);
            if (merged != null) {
                if (merged.stream().allMatch(TextChange::isIdentity)) {
                    steps.remove(--position); // typed and removed again: nothing left to undo
                    canMerge = false;
                } else {
                    steps.set(position - 1, new Step(merged, last.hook));
                }
                return;
            }
        }
        steps.add(new Step(changes, null));
        position++;
        canMerge = true;
    }

    /** Whether the changes only remove text, as the backspace and delete keys do. */
    private static boolean removesOnly(List<TextChange> changes) {
        return changes.stream().allMatch(change -> change.inserted().isEmpty());
    }

    /**
     * Two steps as one, if they have as many changes and each change of the later one follows on its counterpart;
     * otherwise null.
     */
    private static List<TextChange> merged(List<TextChange> earlier, List<TextChange> later) {
        if (earlier.size() != later.size()) {
            return null;
        }
        List<TextChange> merged = new ArrayList<>(earlier.size());
        for (int i = 0; i < earlier.size(); i++) {
            var change = earlier.get(i).mergedWith(later.get(i));
            if (change.isEmpty()) {
                return null;
            }
            merged.add(change.get());
        }
        return merged;
    }

    private void dropRedo() {
        steps.subList(position, steps.size()).clear();
    }

    /** The next change is a new step, even if it follows right on the last one. */
    void preventMerge() {
        canMerge = false;
    }

    /** Runs {@code hook} when the last step is undone or done again. */
    void hookLastStep(UndoHook hook) {
        if (position > 0) {
            steps.get(position - 1).hook = Objects.requireNonNull(hook);
        }
    }

    /** Undo cannot go back before the text as it is now, and nothing can be redone. */
    void forget() {
        steps.clear();
        position = 0;
    }

    boolean canUndo() {
        return position > 0;
    }

    boolean canRedo() {
        return position < steps.size();
    }

    /** Takes back the last step and runs its hook; nothing if there is none. */
    void undo() {
        if (!canUndo()) {
            return;
        }
        canMerge = false;
        Step step = steps.get(--position);
        List<TextChange> inverse = new ArrayList<>(step.changes.size());
        for (int i = step.changes.size() - 1; i >= 0; i--) { // the last first, each taken back
            inverse.add(step.changes.get(i).inverse());
        }
        apply.accept(inverse, ChangeOrigin.UNDO);
        if (step.hook != null) {
            step.hook.undone().run();
        }
    }

    /** Makes the step undone last again and runs its hook; nothing if there is none. */
    void redo() {
        if (!canRedo()) {
            return;
        }
        canMerge = false;
        Step step = steps.get(position++);
        apply.accept(step.changes, ChangeOrigin.REDO);
        if (step.hook != null) {
            step.hook.redone().run();
        }
    }
}
