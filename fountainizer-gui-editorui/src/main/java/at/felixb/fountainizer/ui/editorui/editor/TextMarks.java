package at.felixb.fountainizer.ui.editorui.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A set of marks in the text of an editor that are shown and replaced together, such as those of one marker, made
 * with {@link ScriptEditor#addMarks()}. Each mark moves with the text: text inserted exactly at its start or its end
 * stays outside it. Used on the JavaFX thread; the positions can be read from any thread.
 */
public final class TextMarks {

    /** A mark as it is now in the text. */
    public record Placed(TextAnchor from, TextAnchor to, TextMarkStyle style, Optional<String> tooltip) {

        /** Whether it covers some text: not if all of its text was removed. */
        boolean isShown() {
            return to.position() > from.position();
        }
    }

    private final ScriptEditor editor;
    private volatile List<Placed> placed = List.of();
    private boolean closed;

    TextMarks(ScriptEditor editor) {
        this.editor = editor;
    }

    /**
     * Shows {@code marks} in place of those shown before, with their positions in the text of {@code version}, moved
     * through the changes since. Nothing once it is closed.
     *
     * @throws IllegalArgumentException if the steps since {@code version} are no longer kept or a mark goes beyond
     *                                  the end of the text; then the marks shown before stay
     */
    public void show(long version, List<TextMark> marks) {
        if (closed) {
            return;
        }
        List<Placed> made = new ArrayList<>(marks.size());
        try {
            for (TextMark mark : marks) {
                made.add(new Placed(editor.createAnchor(version, mark.from(), Gravity.RIGHT),
                        editor.createAnchor(version, mark.to(), Gravity.LEFT), mark.style(), mark.tooltip()));
            }
        } catch (RuntimeException e) {
            release(made);
            throw e;
        }
        release(placed);
        placed = List.copyOf(made);
        editor.marksChanged();
    }

    /** The marks as they are now. */
    public List<Placed> placed() {
        return placed;
    }

    /** Takes the marks away; no more are shown. */
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        release(placed);
        placed = List.of();
        editor.marksClosed(this);
    }

    public boolean isClosed() {
        return closed;
    }

    private static void release(List<Placed> marks) {
        marks.forEach(mark -> {
            mark.from().release();
            mark.to().release();
        });
    }
}
