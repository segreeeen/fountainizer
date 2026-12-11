package at.hsol.fountainizer.ui.editorui.editor;

import java.util.ArrayList;
import java.util.List;

/**
 * Moves changes through others made at the same time (plugin spec, 8.3 and 12.2): two lists of changes, each made one
 * after the other on the same text, become lists that can be made after each other, and both orders give the same
 * text. With it, changes from elsewhere are moved through what the user typed meanwhile, and the steps of the
 * history through changes from elsewhere.
 * <p>
 * As in the shared texts of energa: a removal removes only the characters it knew. Text the other side inserted inside
 * it stays, and the removal is split around it. What both removed is removed once. Text inserted by both at the same
 * place: the one that comes {@code first} goes before; text inserted where the other replaces goes before the
 * replacement.
 */
final class ChangeTransform {

    /** Both lists, each moved through the other. */
    record Both(List<Splice> first, List<Splice> second) {
    }

    private ChangeTransform() {
    }

    /**
     * {@code a} moved so that it can be made after {@code b}, and {@code b} so that it can be made after {@code a}.
     * The lists are halved until single changes are left, so that long ones (a replace all) need little stack.
     *
     * @param aFirst whether text {@code a} inserts at the same place as {@code b} goes before it
     */
    static Both transform(List<Splice> a, List<Splice> b, boolean aFirst) {
        if (a.isEmpty() || b.isEmpty()) {
            return new Both(List.copyOf(a), List.copyOf(b));
        }
        if (a.size() > 1) {
            int half = a.size() / 2;
            Both left = transform(a.subList(0, half), b, aFirst);
            Both right = transform(a.subList(half, a.size()), left.second(), aFirst); // after the first half
            return new Both(concat(left.first(), right.first()), right.second());
        }
        if (b.size() > 1) {
            int half = b.size() / 2;
            Both left = transform(a, b.subList(0, half), aFirst);
            Both right = transform(left.first(), b.subList(half, b.size()), aFirst);
            return new Both(right.first(), concat(left.second(), right.second()));
        }
        Splice one = a.getFirst();
        Splice other = b.getFirst();
        return new Both(transform(one, other, aFirst), transform(other, one, !aFirst));
    }

    private static List<Splice> concat(List<Splice> first, List<Splice> second) {
        List<Splice> both = new ArrayList<>(first);
        both.addAll(second);
        return both;
    }

    /** {@code a} moved so that it can be made after {@code b}, both made on the same text; one or two changes. */
    static List<Splice> transform(Splice a, Splice b, boolean aFirst) {
        if (a.removedLength() == 0) {
            Gravity gravity;
            if (b.removedLength() == 0) {
                gravity = aFirst ? Gravity.LEFT : Gravity.RIGHT; // both insert here
            } else {
                gravity = a.from() == b.from() ? Gravity.LEFT : Gravity.RIGHT; // before a replacement here
            }
            return List.of(new Splice(ChangeHistory.map(a.from(), b, gravity), 0, a.inserted()));
        }
        int end = ChangeHistory.map(a.end(), b, Gravity.LEFT); // what b inserts right at the end stays
        int bTextEnd = b.from() + b.inserted().length();
        boolean bInside = a.from() < b.from() && b.from() < a.end()
                || a.from() == b.from() && b.removedLength() > 0 && aFirst;
        if (bInside && !b.inserted().isEmpty()) {
            // b's text is inside what a removes: a removes up to it, puts its own text there, and goes on behind it
            Splice before = new Splice(a.from(), b.from() - a.from(), a.inserted());
            Splice behind = new Splice(a.from() + a.inserted().length() + b.inserted().length(), 0, "");
            if (end > bTextEnd) {
                behind = new Splice(behind.from(), end - bTextEnd, "");
            }
            return behind.isEmpty() ? List.of(before) : List.of(before, behind);
        }
        int start = ChangeHistory.map(a.from(), b, Gravity.RIGHT); // what b inserts right at the start stays
        return List.of(new Splice(start, Math.max(0, end - start), a.inserted()));
    }

    /** The changes without those that change nothing. */
    static List<Splice> withoutEmpty(List<Splice> changes) {
        return changes.stream().filter(change -> !change.isEmpty()).toList();
    }

    /**
     * The changes with the text each removes, as they are made one after the other on {@code text}; positions behind
     * the end are taken as the end.
     */
    static List<TextChange> withRemovedText(List<Splice> changes, String text) {
        List<TextChange> made = new ArrayList<>(changes.size());
        if (changes.size() == 1) {
            made.add(withRemovedText(changes.getFirst(), text));
            return made;
        }
        StringBuilder current = new StringBuilder(text);
        for (Splice change : changes) {
            TextChange withText = withRemovedText(change, current);
            current.replace(withText.from(), withText.from() + withText.removedLength(), withText.inserted());
            made.add(withText);
        }
        return made;
    }

    private static TextChange withRemovedText(Splice change, CharSequence text) {
        int from = Math.min(change.from(), text.length());
        int end = Math.min(change.end(), text.length());
        return new TextChange(from, text.subSequence(from, end).toString(), change.inserted());
    }
}
