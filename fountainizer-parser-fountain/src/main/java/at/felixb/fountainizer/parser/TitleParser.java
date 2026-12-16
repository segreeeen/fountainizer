package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.dialect.TitlePlace;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.Extensions;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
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

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /** {@code Key: value}, the key consisting of letters and spaces. */
    private static final Pattern KEY_VALUE = Pattern.compile("^([A-Za-z][A-Za-z ]{0,30}?)\\s*:\\s*(.*)$");

    /**
     * Known keys and where they are printed. Keys mapped to an empty Optional are valid Fountain keys
     * that are not printed. Unknown keys are not printed either.
     */
    private static final Map<String, Optional<LineType>> KEYS = Map.ofEntries(
            Map.entry("title", Optional.of(LineType.TITLEPAGE_TITLE)),
            Map.entry("credit", Optional.of(LineType.TITLEPAGE_CENTERED)),
            Map.entry("author", Optional.of(LineType.TITLEPAGE_CENTERED)),
            Map.entry("source", Optional.of(LineType.TITLEPAGE_CENTERED)),
            // the draft at the bottom right, contact, notes and copyright at the bottom left (as screenplays have it)
            Map.entry("draft date", Optional.of(LineType.TITLEPAGE_RIGHT)),
            Map.entry("contact", Optional.of(LineType.TITLEPAGE_LEFT)),
            Map.entry("notes", Optional.of(LineType.TITLEPAGE_LEFT)),
            Map.entry("copyright", Optional.of(LineType.TITLEPAGE_LEFT)),
            Map.entry("revision", Optional.empty()),
            // the options of the script for editors (Fountainizer's editor writes them): not printed
            Map.entry("fountainizer", Optional.empty())
    );

    /** Other names of keys that Fountain allows, and the key each stands for. */
    private static final Map<String, String> SAME_AS = Map.of("authors", "author", "date", "draft date");

    /**
     * The order of the printed built-in keys within their place, whatever the order in the script: the credit
     * before the author and the source, contact, notes and copyright at the bottom left. Keys of the same rank
     * keep the order of the script. Keys of extensions come after these ({@link #CUSTOM_RANKS}).
     */
    private static final Map<String, Integer> RANKS = Map.ofEntries(
            Map.entry("title", 0),
            Map.entry("credit", 0),
            Map.entry("author", 1),
            Map.entry("source", 2),
            Map.entry("contact", 0),
            Map.entry("notes", 1),
            Map.entry("copyright", 2),
            Map.entry("draft date", 0));
    /** Where the keys of extensions start in the order of their place: after every built-in key. */
    private static final int CUSTOM_RANKS = 100;

    /**
     * The keys of the title page of extensions, by their key as the parser compares keys; not
     * those a built-in key has, and of two extensions with the same key only the first by id.
     */
    private final Map<String, TitlePageField> customKeys = new HashMap<>();
    /**
     * The rank of each key of {@link #customKeys} within its place: by the id of its extension, and within an
     * extension in the order it gives its keys.
     */
    private final Map<String, Integer> customRanks = new HashMap<>();

    /** A printed line of the title page, waiting to be put in the order of its place. */
    private record Printed(LineType place, int rank, Line line) {
    }

    /** The session of the dialect, which may give the built-in keys other places. */
    private final Session session;

    /** Parses the title page as Fountain has it, without extensions. */
    public TitleParser() {
        this(List.of());
    }

    /** Parses the title page with the keys of {@code extensions} too. */
    public TitleParser(List<ParserExtension> extensions) {
        this(extensions, NoDialect.INSTANCE.start(""));
    }

    /**
     * Parses the title page with the keys of {@code extensions} too; {@code session} places the other keys where it
     * gives them a place.
     */
    public TitleParser(List<ParserExtension> extensions, Session session) {
        this.session = session;
        extensions.stream().sorted(Comparator.comparing(ParserExtension::id))
                .flatMap(extension -> extension.titlePageFields().stream())
                .filter(field -> !KEYS.containsKey(key(field.key())))
                .forEach(field -> {
                    if (customKeys.putIfAbsent(Extensions.normalizedKey(field.key()), field) == null) {
                        customRanks.put(Extensions.normalizedKey(field.key()), CUSTOM_RANKS + customRanks.size());
                    }
                });
    }

    @Override
    public ParserObject apply(ParserObject parserObject) {
        ParserContent content = parserObject.content();
        ParserLine start = (ParserLine) content.get(0);
        ParserLine first = start;
        while (first != null && first.getLineType() == LineType.COMMENT) {
            first = first.getNext(); // comment-only lines before the title page do not count
        }

        // A title page must start with a known key in the very first line.
        if (first == null || first.emptyText() || keyOf(first.getText()).filter(this::isKnown).isEmpty()) {
            return parserObject;
        }

        int titleLines = 0;
        LineType currentType = null; // where values of the current key go; null = not printed
        TitlePageField currentCustom = null; // the key of an extension the current key is, if it is one
        String currentKey = null; // the current key as the parser compares keys
        int currentRank = 0; // where the current key goes in the order of its place
        Map<LineType, Integer> entries = new EnumMap<>(LineType.class); // keys so far, per place
        List<Printed> printed = new ArrayList<>();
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
                currentKey = key(m.group(1));
                currentCustom = customKeys.get(currentKey);
                Optional<TitlePlace> placed = currentCustom != null ? Optional.empty()
                        : session.titlePlace(currentKey);
                if (currentCustom != null) {
                    currentType = typeOf(currentCustom.place());
                    currentRank = customRanks.get(currentKey);
                } else if (placed.isPresent()) {
                    LineType place = checked(placed.get().place());
                    currentType = place == LineType.TITLEPAGE ? null : place;
                    currentRank = placed.get().rank();
                } else {
                    currentType = typeOfKey(currentKey);
                    currentRank = RANKS.getOrDefault(currentKey, CUSTOM_RANKS);
                }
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
                printed.add(new Printed(currentType, currentRank, line));
            }
            if (currentKey != null && !value.isEmpty()) {
                content.addTitlePageField(currentKey, line);
            }
            if (currentCustom != null && !value.isEmpty()) {
                content.addCustomTitlePageLine(currentCustom.key(), line);
            }

            line = line.getNext();
        }

        // each place in its fixed order; the sort is stable, so the lines of a key stay together and in their order
        printed.stream().sorted(Comparator.comparingInt(Printed::rank))
                .forEach(entry -> content.addTitlePageLine(entry.place(), entry.line()));

        // The body starts after the title page and the empty line that ends it.
        boolean emptyLineFollows = line != null;
        if (emptyLineFollows) {
            line.setType(LineType.EMPTY); // BodyParser only types the body, this line is before it
        }
        content.setTitleOffset(titleLines + (emptyLineFollows ? 1 : 0));
        return parserObject;
    }

    /** {@code place}, if it is a place on the title page, or {@link LineType#TITLEPAGE} for not printed. */
    private static LineType checked(LineType place) {
        if (place != LineType.TITLEPAGE_TITLE && place != LineType.TITLEPAGE_CENTERED
                && place != LineType.TITLEPAGE_LEFT && place != LineType.TITLEPAGE_RIGHT
                && place != LineType.TITLEPAGE) {
            throw new IllegalArgumentException("Not a place on the title page: " + place);
        }
        return place;
    }

    /** Whether {@code key}, as the parser compares keys, is a built-in key, one of an extension or of the dialect. */
    private boolean isKnown(String key) {
        return KEYS.containsKey(key) || customKeys.containsKey(key) || session.titlePlace(key).isPresent();
    }

    /** Where the value of a key of an extension is printed; null for not printed. */
    private static LineType typeOf(TitlePageField.Place place) {
        return switch (place) {
            case LEFT -> LineType.TITLEPAGE_LEFT;
            case RIGHT -> LineType.TITLEPAGE_RIGHT;
            case CENTERED -> LineType.TITLEPAGE_CENTERED;
            case HIDDEN -> null;
        };
    }

    private static Optional<String> keyOf(String text) {
        Matcher m = KEY_VALUE.matcher(text.trim());
        return m.matches() ? Optional.of(key(m.group(1))) : Optional.empty();
    }

    /** Where the value of a built-in key ({@link #key as the parser keeps it}) is printed; null for not printed. */
    private static LineType typeOfKey(String keptKey) {
        return KEYS.getOrDefault(keptKey, Optional.empty()).orElse(null);
    }

    /**
     * The name under which the parser keeps a key of the title page, as it is written in the script: in small
     * letters, with single spaces, and another name of a key as that key: "Authors" is "author", "Date" is "draft
     * date". The fields of the title page are kept under these names.
     */
    public static String key(String written) {
        String normalized = WHITESPACE.matcher(written.trim()).replaceAll(" ").toLowerCase(Locale.ROOT);
        return SAME_AS.getOrDefault(normalized, normalized);
    }
}
