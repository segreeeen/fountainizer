package at.felixb.fountainizer.ui.editorui.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The editor's own history for undo and redo, in place of the one of RichTextFX. It behaves as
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
 * Changes from elsewhere ({@link ChangeOrigin#REMOTE}) and those the editor makes when it saves
 * ({@link ChangeOrigin#SAVE}) are no steps: undo takes back only the user's own. The steps
 * are moved through them instead, as in CodeMirror: the next step to undo and the next to redo at once, so they fit
 * the text as it is now; for the steps below them, the changes are kept with the step above and moved on to them
 * when they come to the top.
 * <p>
 * Changes tried out ({@link ChangeOrigin#TRIAL}) are left out altogether: the editor takes them back before anything
 * else changes the text, so the steps fit the text again.
 * <p>
 * The editor tells it of every step of changes ({@link #changed}); it forgets everything when the whole text is
 * replaced ({@link ChangeOrigin#LOAD}). Used on the JavaFX thread only.
 */
final class UndoHistory {

    /** After this pause since the last change, the next one is a new step. */
    static final long MERGE_PAUSE_NANOS = 500_000_000L;

    /**
     * One step. Undone, its changes redo it, on the text as it is before it; done, they undo it, on the text as it is
     * after it. {@code below} holds the changes from elsewhere that the next step in the same direction has yet to be
     * moved through, on the text on the other side of this step.
     */
    private static final class Step {
        private List<TextChange> changes;
        private List<Splice> below = List.of();
        private UndoHook hook;

        Step(List<TextChange> changes) {
            this.changes = List.copyOf(changes);
        }
    }

    /** Done steps, the last one on top. */
    private final List<Step> undoSteps = new ArrayList<>();
    /** Undone steps, the next to redo on top. */
    private final List<Step> redoSteps = new ArrayList<>();
    /** Whether the next change may be merged into the last step. */
    private boolean canMerge;
    /** Whether the last change recorded only removed text: writing after it is a new step, and the other way. */
    private boolean lastRemoved;
    /** When the last change of the user came, by {@link #clock}. */
    private long lastChangeAt;
    /** The changes of the undo or redo being made, as the editor told them. */
    private List<TextChange> made;
    private final LongSupplier clock;
    private final Supplier<String> text;
    private final BiConsumer<List<Splice>, ChangeOrigin> apply;

    /**
     * @param apply makes changes in the text, one after the other, as one step with the given origin (undo or redo),
     *              and tells this history of them as of every other step
     * @param text  the text now
     * @param clock the time in nanoseconds, such as {@link System#nanoTime()}
     */
    UndoHistory(BiConsumer<List<Splice>, ChangeOrigin> apply, Supplier<String> text, LongSupplier clock) {
        this.apply = Objects.requireNonNull(apply);
        this.text = Objects.requireNonNull(text);
        this.clock = Objects.requireNonNull(clock);
    }

    /** A step of changes was made in the text. */
    void changed(ChangeSet step) {
        switch (step.origin()) {
            case TYPED, PLUGIN -> record(step.changes(), sinceLastChange());
            case UNDO, REDO -> {
                sinceLastChange();
                made = step.changes();
            }
            case LOAD -> {
                sinceLastChange();
                forget();
            }
            case REMOTE, SAVE -> moveThrough(step.changes()); // not the user's: no pause ends with it
            case TRIAL -> {
                // taken back before anything else changes the text, or handed over as changes from elsewhere
            }
        }
    }

    /**
     * Changes tried out ({@link ChangeOrigin#TRIAL}) stay in the text after all, because something else changed it
     * meanwhile: the steps are moved through them as through changes from elsewhere.
     */
    void keptAsFromElsewhere(List<TextChange> changes) {
        moveThrough(changes);
    }

    /** Whether the last change came less than the pause ago; from now on, this change is the last. */
    private boolean sinceLastChange() {
        long now = clock.getAsLong();
        boolean soon = now - lastChangeAt < MERGE_PAUSE_NANOS;
        lastChangeAt = now;
        return soon;
    }

    private void record(List<TextChange> changes, boolean soon) {
        redoSteps.clear();
        boolean removed = changes.stream().allMatch(change -> change.inserted().isEmpty());
        boolean sameKind = removed == lastRemoved;
        lastRemoved = removed;
        if (canMerge && soon && sameKind && !undoSteps.isEmpty()) {
            Step last = undoSteps.getLast();
            List<TextChange> merged = merged(inverse(last.changes), changes);
            if (merged != null) {
                if (merged.stream().allMatch(TextChange::isIdentity)) {
                    undoSteps.removeLast(); // typed and removed again: nothing left to undo
                    canMerge = false;
                } else {
                    last.changes = inverse(merged);
                }
                return;
            }
        }
        undoSteps.add(new Step(inverse(changes)));
        canMerge = true;
    }

    /** The changes that take back {@code changes}: the last first, each taken back. */
    private static List<TextChange> inverse(List<TextChange> changes) {
        List<TextChange> inverse = new ArrayList<>(changes.size());
        for (int i = changes.size() - 1; i >= 0; i--) {
            inverse.add(changes.get(i).inverse());
        }
        return inverse;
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

    /** Changes from elsewhere were made: the next step to undo and the next to redo are moved through them. */
    private void moveThrough(List<TextChange> changes) {
        List<Splice> remote = changes.stream().map(Splice::of).toList();
        moveTop(undoSteps, remote);
        moveTop(redoSteps, remote);
    }

    /**
     * Moves the top step of {@code steps} through {@code remote}, made on the text it fits; the step below gets them
     * later, as they were before the top step. A step left without changes goes, and the one below it is moved.
     */
    private void moveTop(List<Step> steps, List<Splice> remote) {
        List<Splice> pending = remote;
        while (!steps.isEmpty() && !pending.isEmpty()) {
            Step top = steps.getLast();
            ChangeTransform.Both both = ChangeTransform.transform(
                    top.changes.stream().map(Splice::of).toList(), pending, false);
            List<Splice> moved = ChangeTransform.withoutEmpty(both.first());
            top.below = concat(top.below, both.second());
            if (!moved.isEmpty()) {
                top.changes = ChangeTransform.withRemovedText(moved, text.get());
                return;
            }
            steps.removeLast(); // what it changed is gone: nothing left of it to undo
            pending = top.below;
        }
    }

    private static List<Splice> concat(List<Splice> first, List<Splice> second) {
        if (first.isEmpty()) {
            return second;
        }
        List<Splice> both = new ArrayList<>(first);
        both.addAll(second);
        return both;
    }

    /** The next change is a new step, even if it follows right on the last one. */
    void preventMerge() {
        canMerge = false;
    }

    /** Runs {@code hook} when the last step is undone or done again. */
    void hookLastStep(UndoHook hook) {
        if (!undoSteps.isEmpty()) {
            undoSteps.getLast().hook = Objects.requireNonNull(hook);
        }
    }

    /** Undo cannot go back before the text as it is now, and nothing can be redone. */
    void forget() {
        undoSteps.clear();
        redoSteps.clear();
    }

    boolean canUndo() {
        return !undoSteps.isEmpty();
    }

    boolean canRedo() {
        return !redoSteps.isEmpty();
    }

    /** Takes back the last step and runs its hook; nothing if there is none. */
    void undo() {
        if (canUndo()) {
            Step step = undoSteps.removeLast();
            turn(step, ChangeOrigin.UNDO, undoSteps, redoSteps);
            if (step.hook != null) {
                step.hook.undone().run();
            }
        }
    }

    /** Makes the step undone last again and runs its hook; nothing if there is none. */
    void redo() {
        if (canRedo()) {
            Step step = redoSteps.removeLast();
            turn(step, ChangeOrigin.REDO, redoSteps, undoSteps);
            if (step.hook != null) {
                step.hook.redone().run();
            }
        }
    }

    /**
     * Makes the changes of {@code step}, taken from {@code from}, and puts it on {@code to}, with the changes that
     * take them back. The step now on top of {@code from} is moved through what came from elsewhere since.
     */
    private void turn(Step step, ChangeOrigin origin, List<Step> from, List<Step> to) {
        canMerge = false;
        made = null;
        apply.accept(step.changes.stream().map(Splice::of).toList(), origin);
        List<TextChange> done = made != null ? made : List.of();
        made = null;
        moveTop(from, step.below);
        if (!done.isEmpty()) {
            step.changes = inverse(done);
            step.below = List.of();
            to.add(step);
        }
    }
}
