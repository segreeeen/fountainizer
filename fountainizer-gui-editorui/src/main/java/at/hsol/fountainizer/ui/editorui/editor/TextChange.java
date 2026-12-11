package at.hsol.fountainizer.ui.editorui.editor;

import java.util.Objects;
import java.util.Optional;

/**
 * One replacement in the text (plugin spec, 8.3): at {@code from}, the text {@code removed} went and {@code inserted}
 * came. The position is in the text as it was just before this replacement. The removed text is kept, so that the
 * change can be undone.
 */
public record TextChange(int from, String removed, String inserted) {

    public TextChange {
        if (from < 0) {
            throw new IllegalArgumentException("A change at " + from);
        }
        Objects.requireNonNull(removed);
        Objects.requireNonNull(inserted);
    }

    public int removedLength() {
        return removed.length();
    }

    /** By how much the text after the change moves. */
    int shift() {
        return inserted.length() - removed.length();
    }

    /** Where the inserted text ends. */
    int insertionEnd() {
        return from + inserted.length();
    }

    /** The change that takes this one back. */
    TextChange inverse() {
        return new TextChange(from, inserted, removed);
    }

    /** Whether it changes nothing: the same text removed as inserted. */
    boolean isIdentity() {
        return removed.equals(inserted);
    }

    /**
     * This change and {@code later}, right after it, as one change, if {@code later} begins where this one's inserted
     * text ends (typing on), or removes back to there (the backspace key while typing). The same rule as RichTextFX
     * has, so that typing is merged into steps as before.
     */
    Optional<TextChange> mergedWith(TextChange later) {
        if (later.from == insertionEnd()) {
            return Optional.of(new TextChange(from, removed + later.removed, inserted + later.inserted));
        }
        if (later.from + later.removedLength() == insertionEnd()) {
            if (from <= later.from) {
                return Optional.of(new TextChange(from, removed,
                        inserted.substring(0, later.from - from) + later.inserted));
            }
            return Optional.of(new TextChange(later.from, later.removed.substring(0, from - later.from) + removed,
                    later.inserted));
        }
        return Optional.empty();
    }
}
