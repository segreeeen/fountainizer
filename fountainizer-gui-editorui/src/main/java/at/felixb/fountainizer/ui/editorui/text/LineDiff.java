package at.felixb.fountainizer.ui.editorui.text;

import java.util.ArrayList;
import java.util.List;

/**
 * The changes that turn one text into another, line by line: each line that differs gets one change, only of the
 * part between what the two lines share at their start and at their end. A text with a renamed character changes so
 * in its character lines only, and the cursor and the marks in the rest stay where they are.
 */
public final class LineDiff {

    private LineDiff() {
    }

    /** The changes that turn {@code from} into {@code to}, in the order of the text and not overlapping. */
    public static List<CharacterRenaming.Edit> edits(String from, String to) {
        List<CharacterRenaming.Edit> edits = new ArrayList<>();
        int a = 0; // positions in from
        int b = 0; // positions in to
        while (true) {
            int aEnd = lineEnd(from, a);
            int bEnd = lineEnd(to, b);
            boolean aLast = aEnd == from.length();
            boolean bLast = bEnd == to.length();
            if (aLast != bLast) { // one has more lines: the rest of both is one change
                edits.add(changed(from, a, from.length(), to.substring(b)));
                return edits;
            }
            if (aEnd - a != bEnd - b || !from.regionMatches(a, to, b, aEnd - a)) {
                edits.add(changed(from, a, aEnd, to.substring(b, bEnd)));
            }
            if (aLast) {
                return edits;
            }
            a = aEnd + 1;
            b = bEnd + 1;
        }
    }

    private static int lineEnd(String text, int start) {
        int end = text.indexOf('\n', start);
        return end < 0 ? text.length() : end;
    }

    /** The change that turns {@code from} between {@code start} and {@code end} into {@code to}, made small. */
    private static CharacterRenaming.Edit changed(String from, int start, int end, String to) {
        int prefix = 0;
        int most = Math.min(end - start, to.length());
        while (prefix < most && from.charAt(start + prefix) == to.charAt(prefix)) {
            prefix++;
        }
        int suffix = 0;
        while (suffix < most - prefix
                && from.charAt(end - 1 - suffix) == to.charAt(to.length() - 1 - suffix)) {
            suffix++;
        }
        return new CharacterRenaming.Edit(start + prefix, end - suffix,
                to.substring(prefix, to.length() - suffix));
    }
}
