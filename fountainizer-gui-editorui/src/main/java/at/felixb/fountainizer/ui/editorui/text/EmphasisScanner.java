package at.felixb.fountainizer.ui.editorui.text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Finds Fountain emphasis in one line of text (https://fountain.io/syntax#emphasis):
 * {@code *italic*}, {@code **bold**}, {@code ***bold italic***} and {@code _underline_}.
 * <p>
 * The editor shows the markup characters, so every found range includes them: in {@code "a *b* c"} the italic range
 * is {@code "*b*"}. Emphasis never spans line breaks. A backslash escapes a markup character: {@code \*} is a star;
 * two backslashes are an escaped backslash, and the markup character after them counts.
 */
public final class EmphasisScanner {

    public enum Kind { BOLD, ITALIC, UNDERLINE }

    /** One emphasized range of the line, {@code start} inclusive, {@code end} exclusive, markup included. */
    public record Emphasis(Kind kind, int start, int end) {
    }

    private static final Pattern BOLD_ITALIC = delimitedBy("***");
    private static final Pattern BOLD = delimitedBy("**");
    private static final Pattern ITALIC = delimitedBy("*");
    private static final Pattern UNDERLINE = delimitedBy("_");

    /** Replaces stars that already belong to a found emphasis, so a shorter delimiter does not find them again. */
    private static final char USED_STAR = '\u0000';

    private EmphasisScanner() {
    }

    public static List<Emphasis> scan(String line) {
        List<Emphasis> found = new ArrayList<>();
        StringBuilder unusedStars = new StringBuilder(line);

        // longest delimiter first: "***x***" is bold italic, not bold around "*x*"
        BOLD_ITALIC.matcher(unusedStars).results().forEach(match -> {
            found.add(new Emphasis(Kind.BOLD, match.start(), match.end()));
            found.add(new Emphasis(Kind.ITALIC, match.start(), match.end()));
        });
        markDelimitersAsUsed(unusedStars, found);
        BOLD.matcher(unusedStars).results()
                .map(match -> new Emphasis(Kind.BOLD, match.start(), match.end())).forEach(found::add);
        markDelimitersAsUsed(unusedStars, found);
        ITALIC.matcher(unusedStars).results()
                .map(match -> new Emphasis(Kind.ITALIC, match.start(), match.end())).forEach(found::add);

        UNDERLINE.matcher(line).results()
                .map(match -> new Emphasis(Kind.UNDERLINE, match.start(), match.end())).forEach(found::add);
        return found;
    }

    /**
     * Text between two delimiters, at least one character long, not starting or ending with a space:
     * {@code "*a b*"} is italic, {@code "* a*"} and {@code "**"} are not. Escaped delimiters do not count.
     */
    private static Pattern delimitedBy(String delimiter) {
        String d = Pattern.quote(delimiter);
        String delimiterChar = "\\" + delimiter.charAt(0); // "*" and "_" are no letters, so escaping is safe
        // escaped: after one backslash; after two, the backslash is escaped and the delimiter counts
        String notEscaped = "(?<!(?<!\\\\)\\\\)";
        return Pattern.compile("(?<!" + delimiterChar + ")" + notEscaped + d + "(?![\\s" + delimiterChar + "])"
                + ".*?"
                + "(?<![\\s" + delimiterChar + "])" + notEscaped + d + "(?!" + delimiterChar + ")");
    }

    /** Hides the stars at both ends of every found range from the scans with shorter delimiters. */
    private static void markDelimitersAsUsed(StringBuilder text, List<Emphasis> found) {
        found.forEach(emphasis -> {
            hideStars(text, emphasis.start(), +1);
            hideStars(text, emphasis.end() - 1, -1);
        });
    }

    private static void hideStars(StringBuilder text, int from, int direction) {
        // positions in the text
        for (int i = from; i >= 0 && i < text.length() && text.charAt(i) == '*'; i += direction) {
            text.setCharAt(i, USED_STAR);
        }
    }
}
