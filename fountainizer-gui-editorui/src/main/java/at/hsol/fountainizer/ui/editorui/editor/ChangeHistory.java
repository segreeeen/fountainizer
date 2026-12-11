package at.hsol.fountainizer.ui.editorui.editor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The steps of a text since a version some holder still needs (plugin spec, 8.3). A plugin gets the changes on its
 * own thread, a little after the editor, and gives positions in the version it knows; with the steps since then,
 * such a position is moved to where it is now ({@link #map}).
 * <p>
 * Each holder, such as a plugin, holds the version it knows ({@link #hold}); the steps after the oldest version held
 * are kept, the older ones go, except for the latest {@link #ALWAYS_KEPT}. Used on the JavaFX thread only.
 */
public final class ChangeHistory {

    /**
     * The latest steps kept even if nobody holds them: a plugin may give a position in the version of a snapshot it
     * has just read, without listening to every change.
     */
    static final int ALWAYS_KEPT = 256;

    /** The steps after {@link #oldest}, in order. */
    private final Deque<ChangeSet> steps = new ArrayDeque<>();
    /** The version of the text before the first kept step: positions of this version or later can be moved. */
    private long oldest;
    private long version;
    private final Map<Object, Long> held = new IdentityHashMap<>();

    /** How many of the latest steps are kept even if nobody holds them. */
    private final int alwaysKept;

    /** @param version the version of the text now */
    public ChangeHistory(long version) {
        this(version, ALWAYS_KEPT);
    }

    /** With another number of steps that are always kept, such as none for tests. */
    ChangeHistory(long version, int alwaysKept) {
        this.version = version;
        this.oldest = version;
        this.alwaysKept = alwaysKept;
    }

    /** The version of the text now. */
    public long version() {
        return version;
    }

    /** The oldest version whose positions can still be moved. */
    public long oldest() {
        return oldest;
    }

    /** A new step; its version is one after the last one. */
    public void add(ChangeSet step) {
        if (step.version() != version + 1) {
            throw new IllegalArgumentException("Step " + step.version() + " after version " + version);
        }
        version = step.version();
        steps.addLast(step);
        trim();
    }

    /**
     * {@code holder} knows the text up to {@code knownVersion}: the steps after it are kept until it knows more, or
     * lets go. A version older than one it held before is not taken back.
     */
    public void hold(Object holder, long knownVersion) {
        held.merge(holder, Math.min(knownVersion, version), Math::max);
        trim();
    }

    /** {@code holder} needs no steps any more. */
    public void release(Object holder) {
        held.remove(holder);
        trim();
    }

    /** The steps after {@code since}, in order; empty if they are no longer kept. */
    public Optional<List<ChangeSet>> since(long since) {
        if (since < oldest || since > version) {
            return Optional.empty();
        }
        return Optional.of(steps.stream().filter(step -> step.version() > since).toList());
    }

    /**
     * Where {@code position} of the text in version {@code since} is now: moved by everything inserted or removed
     * before it. Text inserted exactly at the position goes behind or before it, as {@code gravity} says; if the
     * text around it is removed, it is where the removal was. Empty if the steps since then are no longer kept.
     */
    public OptionalInt map(int position, long since, Gravity gravity) {
        return since(since).map(later -> {
            int moved = position;
            for (ChangeSet step : later) {
                for (TextChange change : step.changes()) {
                    moved = map(moved, change, gravity);
                }
            }
            return OptionalInt.of(moved);
        }).orElse(OptionalInt.empty());
    }

    /** Where {@code position} is after one change. */
    static int map(int position, TextChange change, Gravity gravity) {
        return map(position, Splice.of(change), gravity);
    }

    /** Where {@code position} is after one change. */
    static int map(int position, Splice change, Gravity gravity) {
        int end = change.end();
        if (position < change.from()) {
            return position;
        }
        if (position > end) {
            return position + change.shift();
        }
        if (position == change.from() && gravity == Gravity.LEFT) {
            return position; // text inserted at it, or replacing what followed it, comes after it
        }
        if (position < end && gravity == Gravity.LEFT) {
            return change.from(); // inside what was removed: where the removal was
        }
        return change.from() + change.inserted().length(); // behind what came, or behind the removed text
    }

    /** Lets go of the steps no holder needs; the latest {@link #alwaysKept} stay in any case. */
    private void trim() {
        long keepAfter = held.values().stream().mapToLong(Long::longValue).min().orElse(version);
        keepAfter = Math.min(keepAfter, version - alwaysKept);
        while (!steps.isEmpty() && steps.peekFirst().version() <= keepAfter) {
            steps.removeFirst();
        }
        oldest = steps.isEmpty() ? version : steps.peekFirst().version() - 1;
    }
}
