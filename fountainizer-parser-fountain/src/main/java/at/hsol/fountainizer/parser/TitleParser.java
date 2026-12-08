package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.types.LineType;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the optional Fountain title page (https://fountain.io/syntax#title-page).
 * <p>
 * The title page is a block of {@code Key: value} pairs at the very start of the script, ending at the first
 * empty line. Keys are case-insensitive. A value can also be written on the following lines (in Fountain they are
 * indented, but {@link Internalizer} already trims all lines, so every line inside the block that does not start
 * with a key continues the value of the previous key). Every value line becomes its own title page line; the lines
 * of one key share their {@link ParserLine#getLineTypeNumber() line type number}, which counts the keys printed at the
 * same place (1, 2, …), so printers can keep the entries apart.
 * <p>
 * Title page lines stay in the content (line numbers are used to navigate between lines), but the body starts
 * after them via {@link ParserContent#setTitleOffset(int)}.
 */
public class TitleParser extends Pass<ParserObject> {

    /** {@code Key: value}, the key consisting of letters and spaces. */
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private static final Pattern KEY_VALUE = Pattern.compile("^([A-Za-z][A-Za-z ]{0,30}?)\\s*:\\s*(.*)$");

    /**
     * Known keys and where they are printed. Keys mapped to an empty Optional are valid Fountain keys
     * that are not printed. Unknown keys are not printed either.
     */
    private static final Map<String, Optional<LineType>> KEYS = Map.ofEntries(
            Map.entry("title", Optional.of(LineType.TITLEPAGE_TITLE)),
            Map.entry("credit", Optional.of(LineType.TITLEPAGE_CENTERED)),
            Map.entry("author", Optional.of(LineType.TITLEPAGE_CENTERED)),
            Map.entry("authors", Optional.of(LineType.TITLEPAGE_CENTERED)),
            Map.entry("source", Optional.of(LineType.TITLEPAGE_CENTERED)),
            // the draft at the bottom right, contact, notes and copyright at the bottom left (as screenplays have it)
            Map.entry("draft date", Optional.of(LineType.TITLEPAGE_RIGHT)),
            Map.entry("date", Optional.of(LineType.TITLEPAGE_RIGHT)),
            Map.entry("contact", Optional.of(LineType.TITLEPAGE_LEFT)),
            Map.entry("notes", Optional.of(LineType.TITLEPAGE_LEFT)),
            Map.entry("copyright", Optional.of(LineType.TITLEPAGE_LEFT)),
            Map.entry("revision", Optional.empty()),
            // the options of the script for editors (Fountainizer's editor writes them): not printed
            Map.entry("fountainizer", Optional.empty())
    );

    @Override
    public ParserObject apply(ParserObject parserObject) {
        ParserContent content = parserObject.content();
        ParserLine start = (ParserLine) content.get(0);
        ParserLine first = start;
        while (first != null && first.getLineType() == LineType.COMMENT) {
            first = first.getNext(); // comment-only lines before the title page do not count
        }

        // A title page must start with a known key in the very first line.
        if (first == null || first.emptyText() || keyOf(first.getText()).filter(KEYS::containsKey).isEmpty()) {
            return parserObject;
        }

        int titleLines = 0;
        LineType currentType = null; // where values of the current key go; null = not printed
        Map<LineType, Integer> entries = new EnumMap<>(LineType.class); // keys so far, per place
        ParserLine line = start;

        // Comment-only lines neither end the title page nor become part of it.
        while (line != null && (line.getLineType() == LineType.COMMENT || !line.emptyText())) {
            titleLines++;
            if (line.getLineType() == LineType.COMMENT) {
                line = line.getNext();
                continue;
            }
            String text = line.getText().trim();
            String value;

            Matcher m = KEY_VALUE.matcher(text);
            if (m.matches()) {
                currentType = typeOfKey(m.group(1));
                value = m.group(2).trim();
                if (currentType != null) {
                    entries.merge(currentType, 1, Integer::sum);
                }
            } else {
                value = text; // continuation of the previous key's value
            }

            line.setType(currentType == null ? LineType.TITLEPAGE : currentType);
            line.setText(value);
            if (currentType != null) {
                line.setLineTypeNumber(entries.get(currentType));
            }
            if (currentType != null && !value.isEmpty()) {
                content.addTitlePageLine(currentType, line);
            }

            line = line.getNext();
        }

        // The body starts after the title page and the empty line that ends it.
        boolean emptyLineFollows = line != null;
        if (emptyLineFollows) {
            line.setType(LineType.EMPTY); // BodyParser only types the body, this line is before it
        }
        content.setTitleOffset(titleLines + (emptyLineFollows ? 1 : 0));
        return parserObject;
    }

    private static Optional<String> keyOf(String text) {
        Matcher m = KEY_VALUE.matcher(text.trim());
        return m.matches() ? Optional.of(normalize(m.group(1))) : Optional.empty();
    }

    private static LineType typeOfKey(String key) {
        return KEYS.getOrDefault(normalize(key), Optional.empty()).orElse(null);
    }

    private static String normalize(String key) {
        return WHITESPACE.matcher(key.trim()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }
}
