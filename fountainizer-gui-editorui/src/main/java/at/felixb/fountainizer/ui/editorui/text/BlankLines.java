package at.felixb.fountainizer.ui.editorui.text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Joins empty lines that follow one another into one, for a print without the gaps a script collected while it was
 * written. A line of spaces and tabs counts as empty. What Fountain reads differently without its empty lines stays:
 * the title page, the text in boneyard ({@code /* *}{@code /}), and a line of exactly two spaces, which keeps a
 * dialogue going over an empty line. Notes ({@code [[ ]]}) end at an empty line, so none is in them.
 */
public final class BlankLines {

    private static final Pattern BONEYARD = Pattern.compile("/\\*[\\s\\S]*?\\*/");
    /** The empty line in a dialogue that Fountain keeps: exactly two spaces. */
    private static final String DIALOGUE_GAP = "  ";

    private BlankLines() {
    }

    /** {@code text} with at most one empty line in a row. */
    public static String joined(String text) {
        int titlePageEnd = TitlePage.of(text).end();
        List<int[]> kept = new ArrayList<>();
        Matcher boneyard = BONEYARD.matcher(text);
        while (boneyard.find()) {
            kept.add(new int[] {boneyard.start(), boneyard.end()});
        }
        StringBuilder result = new StringBuilder(text.length());
        boolean emptyBefore = false;
        int lineStart = 0;
        while (lineStart <= text.length()) { // a loop over the lines, each with its line break
            int lineEnd = text.indexOf('\n', lineStart);
            int next = lineEnd < 0 ? text.length() + 1 : lineEnd + 1;
            String line = text.substring(lineStart, lineEnd < 0 ? text.length() : lineEnd);
            boolean empty = line.isBlank() && !line.equals(DIALOGUE_GAP) && lineStart > titlePageEnd
                    && !inside(kept, lineStart);
            if (!(empty && emptyBefore)) {
                result.append(empty ? "" : line);
                if (lineEnd >= 0) {
                    result.append('\n');
                }
            } else if (lineEnd < 0 && result.length() > 0 && result.charAt(result.length() - 1) == '\n') {
                result.setLength(result.length() - 1); // the last line was left out: so is the break before it
            }
            emptyBefore = empty;
            lineStart = next;
        }
        return result.toString();
    }

    private static boolean inside(List<int[]> ranges, int position) {
        return ranges.stream().anyMatch(range -> position > range[0] && position < range[1]);
    }
}
