package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the markup of parser extensions in a line, by the same rule as the parser: from left to right, where an
 * opening mark has a closing one after it, the text from the opening to the end of the closing mark is in that
 * markup. Markup does not nest; where two could start, the first in the given order wins. An opening mark without a
 * closing one is text.
 */
public final class MarkupScanner {

    private MarkupScanner() {
    }

    /**
     * A range of the line in a markup, marks included.
     *
     * @param markup the markup
     * @param start  where its opening mark starts
     * @param end    where its closing mark ends (exclusive)
     */
    public record Markup(InlineMarkup markup, int start, int end) {
    }

    /** The ranges of {@code line} in one of {@code markups}, in their order in the line. */
    public static List<Markup> scan(String line, List<InlineMarkup> markups) {
        List<Markup> found = new ArrayList<>();
        if (markups.isEmpty()) {
            return found;
        }
        int pos = 0;
        scan:
        while (pos < line.length()) { // positions in the line
            for (InlineMarkup markup : markups) { // a loop: the first markup that starts and closes here wins
                if (line.startsWith(markup.open(), pos)) {
                    int closeAt = line.indexOf(markup.close(), pos + markup.open().length());
                    if (closeAt >= 0) {
                        int end = closeAt + markup.close().length();
                        found.add(new Markup(markup, pos, end));
                        pos = end;
                        continue scan;
                    }
                }
            }
            pos++;
        }
        return found;
    }
}
