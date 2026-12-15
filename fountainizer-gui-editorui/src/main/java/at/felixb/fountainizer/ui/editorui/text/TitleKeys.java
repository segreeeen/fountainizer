package at.felixb.fountainizer.ui.editorui.text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The keys of the title page to suggest at the cursor ({@code Title}, {@code Author} …).
 * <ul>
 *   <li>A key is suggested at the start of a line of the title page: below its first line, before the first empty
 *   line, as long as the line has no colon and no indent yet (an indented line continues the value above it). In the
 *   first line of the text only when asked for, because a script may start with action as well.</li>
 *   <li>Only keys the title page does not have yet, in the order a title page usually has them; the keys of parser
 *   extensions after the built-in ones. {@code Authors} counts as {@code Author}, {@code Date} as
 *   {@code Draft date}. The key the editor writes for the options of a script is not suggested.</li>
 *   <li>Only keys that start with what is typed, in any case.</li>
 * </ul>
 */
public final class TitleKeys {

    /** The built-in keys to suggest, in the order of a title page. */
    static final List<String> BUILT_IN = List.of("Title", "Credit", "Author", "Source", "Draft date", "Contact",
            "Notes", "Copyright", "Revision");
    /** Keys the parser reads like one of {@link #BUILT_IN}, by the key they stand for. */
    private static final Map<String, String> SAME_AS = Map.of("authors", "author", "date", "draft date");
    /** What a key being typed may hold so far: letters and spaces, starting with a letter. */
    private static final Pattern TYPED_KEY = Pattern.compile("([A-Za-z][A-Za-z ]*)?");

    /**
     * The part of a key that is being typed at the cursor.
     *
     * @param prefix what is typed of it, from the start of the line; may be empty
     */
    public record Typed(String prefix) {
    }

    private TitleKeys() {
    }

    /**
     * What is typed of a key at the cursor, if a key can be written there.
     *
     * @param lines           the lines of the text
     * @param line            the line of the cursor, from 0
     * @param lineBeforeCaret the text of that line up to the cursor
     * @param lineAfterCaret  the rest of the line; keys are only suggested at the end of a line
     * @param asked           whether the suggestions were asked for (with the shortcut); only then in the first line
     */
    public static Optional<Typed> at(List<String> lines, int line, String lineBeforeCaret, String lineAfterCaret,
                                     boolean asked) {
        if (!lineAfterCaret.isBlank() || !TYPED_KEY.matcher(lineBeforeCaret).matches()) {
            return Optional.empty();
        }
        if (line == 0) {
            return asked ? Optional.of(new Typed(lineBeforeCaret)) : Optional.empty();
        }
        return inTitlePage(lines, line) ? Optional.of(new Typed(lineBeforeCaret)) : Optional.empty();
    }

    /**
     * The keys to suggest for {@code typed} in {@code line}, best first.
     *
     * @param extensionKeys the keys of the title page of the active parser extensions, as they write them
     */
    public static List<String> suggest(List<String> lines, int line, Typed typed, List<String> extensionKeys) {
        Set<String> used = usedKeys(lines, line);
        String prefix = typed.prefix().toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();
        Set<String> offered = new HashSet<>();
        List<String> candidates = new ArrayList<>(BUILT_IN);
        candidates.addAll(extensionKeys);
        for (String key : candidates) {
            String normalized = normalize(key);
            // a key of an extension that is a built-in one, or the same as another, is offered only once
            if (!used.contains(normalized) && normalized.startsWith(prefix) && offered.add(normalized)) {
                suggestions.add(key);
            }
        }
        return suggestions;
    }

    /** What replaces the typed part of the line when {@code key} is taken: the key, a colon and a space. */
    public static String complete(String key) {
        return key + ": ";
    }

    /**
     * Whether {@code line} is in the title page: the first line of the text starts an entry and no line from it down
     * to {@code line} is empty. The line itself may still be empty.
     */
    private static boolean inTitlePage(List<String> lines, int line) {
        if (line >= lines.size() || !entry(lines.getFirst()).matches()) {
            return false;
        }
        for (int i = 0; i < line; i++) { // positions in the lines
            if (lines.get(i).isBlank()) {
                return false;
            }
        }
        return true;
    }

    /**
     * The keys of the entries of the title page, other than in {@code line}, as the parser compares them. The title
     * page goes on below {@code line} while that is empty: the key is being written there.
     */
    private static Set<String> usedKeys(List<String> lines, int line) {
        Set<String> used = new HashSet<>();
        for (int i = 0; i < lines.size(); i++) { // positions in the lines
            if (i == line) {
                continue;
            }
            if (lines.get(i).isBlank()) {
                break;
            }
            Matcher matcher = entry(lines.get(i));
            if (matcher.matches()) {
                used.add(normalize(matcher.group(1)));
            }
        }
        return used;
    }

    /** {@code line} matched as a line that starts an entry of the title page ("Draft date: …"). */
    private static Matcher entry(String line) {
        return TitlePage.KEY_VALUE.matcher(line.replace(TitlePage.BYTE_ORDER_MARK, ""));
    }

    /** The key as the parser compares it; a key that stands for another one becomes that one. */
    private static String normalize(String key) {
        String normalized = TitlePage.normalize(key);
        return SAME_AS.getOrDefault(normalized, normalized);
    }
}
