package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The title page at the start of a script's text, as the dialog of the script properties reads and writes it.
 * Read by the parser's rules: it starts with a known key ({@code Title:}, {@code Credit:} …) in the
 * first line and ends at the first empty line; a line {@code Key: value} starts an entry, any other line continues
 * the value of the entry before.
 * <p>
 * Entries keep their lines exactly as written unless their value is changed: keys the dialog does not know
 * ({@code Revision:}), indents and emphasis ({@code **Das Urteil**}) stay.
 *
 * @param entries the entries in their order; empty if the text has no title page
 * @param start   where the title page starts in the text: after a byte order mark, which stays first
 * @param end     where the title page ends in the text: after its last line, before the line break
 */
public record TitlePage(List<Entry> entries, int start, int end) {

    /** Some editors put it at the start of a file; the parser ignores it. */
    static final String BYTE_ORDER_MARK = "\uFEFF";

    /** Same as the parser's TitleParser. */
    static final Pattern KEY_VALUE = Pattern.compile("^([A-Za-z][A-Za-z ]{0,30}?)\\s*:\\s*(.*)$");
    /** The keys the parser knows without extensions; a title page must start with one or with a key of one. */
    private static final Set<String> KNOWN = Set.of("title", "credit", "author", "authors", "source", "draft date",
            "date", "contact", "notes", "copyright", "revision", "fountainizer");
    /** Indent of the lines of a value over several lines. */
    private static final String INDENT = "    ";

    /**
     * An entry of the title page.
     *
     * @param key   the key as written ("Draft date")
     * @param value the value; lines of a value over several lines separated by "\n"
     * @param lines the lines of the entry in the text, as written
     */
    record Entry(String key, String value, List<String> lines) {

        /** An entry written anew for {@code value}. */
        public static Entry of(String key, String value) {
            List<String> lines = new ArrayList<>();
            String[] valueLines = value.split("\n", -1);
            if (valueLines.length == 1) {
                lines.add(key + ": " + value);
            } else {
                lines.add(key + ":");
                Stream.of(valueLines).map(line -> INDENT + line.strip()).forEach(lines::add);
            }
            return new Entry(key, value, List.copyOf(lines));
        }

        boolean hasKey(String... keys) {
            String own = normalize(key);
            return Arrays.stream(keys).anyMatch(other -> normalize(other).equals(own));
        }
    }

    public TitlePage {
        entries = List.copyOf(entries);
    }

    /**
     * The title page of {@code text}, read as the parser of the editor reads it: it may also start with a key of the
     * title page of an active parser extension.
     */
    public static TitlePage of(String text) {
        return of(text, ParserExtensions.shared().titlePageKeys());
    }

    /**
     * The title page of {@code text}, which may start with a built-in key or with one of {@code moreKeys}, the keys
     * of parser extensions (case and spaces do not count).
     */
    public static TitlePage of(String text, Collection<String> moreKeys) {
        int start = text.startsWith(BYTE_ORDER_MARK) ? BYTE_ORDER_MARK.length() : 0;
        String[] lines = text.substring(start).split("\n", -1);
        if (!startsTitlePage(lines[0], moreKeys)) {
            return new TitlePage(List.of(), start, start);
        }
        List<Entry> entries = new ArrayList<>();
        String key = null;
        List<String> values = new ArrayList<>();
        List<String> entryLines = new ArrayList<>();
        int end = start;
        for (String line : lines) { // a loop: it carries the entry read so far from line to line
            if (line.isBlank()) {
                break;
            }
            Matcher m = KEY_VALUE.matcher(line.strip());
            if (m.matches()) {
                if (key != null) {
                    entries.add(entry(key, values, entryLines));
                }
                key = m.group(1).strip();
                values = new ArrayList<>();
                entryLines = new ArrayList<>();
                values.add(m.group(2).strip());
            } else {
                values.add(line.strip()); // continues the value before
            }
            entryLines.add(line);
            end += line.length() + 1;
        }
        entries.add(entry(key, values, entryLines));
        return new TitlePage(entries, start, end - 1);
    }

    /**
     * Whether line {@code line} of {@code lines} lies in the title page, read as the parser of the editor reads it:
     * the first line starts an entry with a built-in key or a key of an active parser extension, and no line above
     * {@code line} is empty. The line itself may be empty.
     */
    public static boolean contains(List<String> lines, int line) {
        return contains(lines, line, ParserExtensions.shared().titlePageKeys());
    }

    /**
     * Whether line {@code line} of {@code lines} lies in the title page, which may start with a built-in key or with
     * one of {@code moreKeys}, the keys of parser extensions; see {@link #contains(List, int)}.
     */
    static boolean contains(List<String> lines, int line, Collection<String> moreKeys) {
        if (line >= lines.size() || !startsTitlePage(lines.getFirst(), moreKeys)) {
            return false;
        }
        for (int i = 0; i < line; i++) { // positions in the lines
            if (lines.get(i).isBlank()) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code firstLine}, the first line of a text, starts a title page: an entry with a key it may start with. */
    private static boolean startsTitlePage(String firstLine, Collection<String> moreKeys) {
        Optional<String> key = keyOf(firstLine.replace(BYTE_ORDER_MARK, ""));
        return key.isPresent() && (KNOWN.contains(key.get())
                || moreKeys.stream().map(TitlePage::normalize).anyMatch(key.get()::equals));
    }

    private static Entry entry(String key, List<String> values, List<String> lines) {
        // "Contact:" with the value in the lines below: the first, empty part is no line of the value
        List<String> value = values.size() > 1 && values.getFirst().isEmpty() ? values.subList(1, values.size())
                : values;
        return new Entry(key, String.join("\n", value), List.copyOf(lines));
    }

    boolean exists() {
        return !entries.isEmpty();
    }

    /** The value of the first entry with one of {@code keys} (compared without case); none if there is none. */
    public Optional<String> value(String... keys) {
        return entries.stream().filter(entry -> entry.hasKey(keys)).findFirst().map(Entry::value);
    }

    /**
     * With {@code value} for the entry with one of {@code keys}: the first such entry gets the value (and keeps its
     * key as written), a blank value removes them. A new entry is written as {@code keys[0]}, at the end, but
     * before the options of the script ({@link ScriptOptions#KEY}), which stay last.
     */
    public TitlePage with(String value, String... keys) {
        String newValue = value == null ? "" : value.strip();
        List<Entry> changed = new ArrayList<>();
        boolean done = false;
        for (Entry entry : entries) { // a loop: only the first entry with the key gets the new value
            if (!entry.hasKey(keys)) {
                changed.add(entry);
            } else if (!done && !newValue.isEmpty()) {
                changed.add(entry.value().equals(newValue) ? entry : Entry.of(entry.key(), newValue));
                done = true;
            }
        }
        if (!done && !newValue.isEmpty()) {
            int at = changed.size();
            if (at > 0 && changed.get(at - 1).hasKey(ScriptOptions.KEY) && !keys[0].equals(ScriptOptions.KEY)) {
                at--;
            }
            changed.add(at, Entry.of(keys[0], newValue));
        }
        return new TitlePage(changed, start, end);
    }

    /** The lines of the title page; empty if it has no entries. */
    String render() {
        return String.join("\n", entries.stream().flatMap(entry -> entry.lines().stream()).toList());
    }

    /**
     * The change of {@code text} that puts {@code changed} in place of this title page (read from {@code text}):
     * one replacement, so it can be undone in one step. A title page that gets no entries is removed together with
     * the empty line after it; a new one is put first, followed by an empty line.
     */
    public Optional<TextEdit> editTo(TitlePage changed, String text) {
        String rendered = changed.render();
        if (!exists()) {
            return rendered.isEmpty() ? Optional.empty()
                    : Optional.of(new TextEdit(start, start, rendered + "\n\n"));
        }
        if (!rendered.isEmpty()) {
            return render().equals(rendered) ? Optional.empty() : Optional.of(new TextEdit(start, end, rendered));
        }
        int to = end;
        // positions in the text
        for (int lineBreaks = 0; lineBreaks < 2 && to < text.length() && text.charAt(to) == '\n'; lineBreaks++) {
            to++; // the end of the last line, and the empty line after it
        }
        return Optional.of(new TextEdit(start, to, ""));
    }

    /** Replaces the text from {@code start} to {@code end} with {@code replacement}. */
    public record TextEdit(int start, int end, String replacement) {

        public String applyTo(String text) {
            return text.substring(0, start) + replacement + text.substring(end);
        }
    }

    private static Optional<String> keyOf(String line) {
        Matcher m = KEY_VALUE.matcher(line.strip());
        return m.matches() ? Optional.of(normalize(m.group(1))) : Optional.empty();
    }

    /** Whether {@code key} is one the parser knows without extensions (case and spaces do not count). */
    public static boolean isBuiltIn(String key) {
        return KNOWN.contains(normalize(key));
    }

    static String normalize(String key) {
        return key.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
