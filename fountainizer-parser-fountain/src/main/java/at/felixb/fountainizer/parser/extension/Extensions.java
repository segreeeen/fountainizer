package at.felixb.fountainizer.parser.extension;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.Match;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.ResultProcessor;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * The rules every parser extension has to keep, whoever made it, and the parts of extensions the parser makes. The
 * parser checks each extension it is given with {@link #check(ParserExtension)}.
 */
public final class Extensions {

    private static final String ID = "[a-z0-9.\\-]+";
    private static final String KEY = "[A-Za-z]([A-Za-z ]{0,29}[A-Za-z])?";
    /** What the marks of a markup may not contain, as it is built-in markup. */
    private static final List<String> BUILT_IN = List.of("*", "_", "[[", "]]", "/*");

    private record LineMatch(CustomLineType type, int markerLength) implements Match {
    }

    private record Markup(String id, String open, String close, Style style) implements InlineMarkup {
    }

    private record Field(String key, Place place) implements TitlePageField {
    }

    private Extensions() {
    }

    /**
     * Checks {@code extension} and everything it adds.
     *
     * @throws IllegalArgumentException if its id is empty or has other characters than lower-case letters, digits,
     *                                  dots and hyphens; or a line type, markup or key of the title page breaks its
     *                                  rules ({@link #checkLineType}, {@link #markup}, {@link #titlePageField}); or the
     *                                  id of a line type does not start with its id and a dot, or two have the same
     *                                  id; or two keys of the title page are the same, case not counting; the same
     *                                  for the ids of markup
     * @throws NullPointerException     if a part of it is null
     */
    public static void check(ParserExtension extension) {
        String id = Objects.requireNonNull(extension.id());
        if (!id.matches(ID)) {
            throw new IllegalArgumentException(
                    "The id of a parser extension may only have lower-case letters, digits, dots and hyphens: '"
                            + id + "'");
        }
        extension.lineTypes().forEach(Extensions::checkLineType);
        extension.inlineMarkups().forEach(markup -> markup(markup.id(), markup.open(), markup.close(),
                markup.style()));
        extension.titlePageFields().forEach(field -> titlePageField(field.key(), field.place()));
        for (ParserExtension.Rule rule : extension.lineRules()) {
            Objects.requireNonNull(rule.place());
            Objects.requireNonNull(rule.rule());
        }
        extension.resultProcessors().forEach(Objects::requireNonNull);
        checkIds(id, "line type", extension.lineTypes().stream().map(CustomLineType::id).toList());
        checkIds(id, "markup", extension.inlineMarkups().stream().map(InlineMarkup::id).toList());
        Set<String> keys = new HashSet<>();
        for (TitlePageField field : extension.titlePageFields()) {
            if (!keys.add(normalizedKey(field.key()))) {
                throw new IllegalArgumentException("Two keys of the title page are " + field.key());
            }
        }
    }

    /**
     * Checks a type of line.
     *
     * @throws IllegalArgumentException if its id has other characters than lower-case letters, digits, dots and
     *                                  hyphens, or its name is blank
     */
    public static void checkLineType(CustomLineType type) {
        Objects.requireNonNull(type.id());
        Objects.requireNonNull(type.name());
        Objects.requireNonNull(type.spacing());
        if (!type.id().matches(ID)) {
            throw new IllegalArgumentException("The id of a line type may only have lower-case letters, digits, "
                    + "dots and hyphens: '" + type.id() + "'");
        }
        if (type.name().isBlank()) {
            throw new IllegalArgumentException("The line type " + type.id() + " needs a name");
        }
    }

    /** Each of {@code ids} of what an extension adds starts with its id and a dot, and none comes twice. */
    private static void checkIds(String id, String what, List<String> ids) {
        Set<String> seen = new HashSet<>();
        for (String added : ids) {
            if (!added.startsWith(id + ".") || added.length() == id.length() + 1) {
                throw new IllegalArgumentException("The id of the " + what + " " + added
                        + " has to start with the id of its extension and a dot: " + id + ".");
            }
            if (!seen.add(added)) {
                throw new IllegalArgumentException("Two of " + what + " have the id " + added);
            }
        }
    }

    /**
     * Markup with {@code id} between {@code open} and {@code close}, printed in {@code style}.
     *
     * @throws IllegalArgumentException if {@code id} has other characters than lower-case letters, digits, dots and
     *                                  hyphens, or a mark is empty, has a line break or contains built-in markup
     */
    public static InlineMarkup markup(String id, String open, String close, InlineMarkup.Style style) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(style);
        if (!id.matches(ID)) {
            throw new IllegalArgumentException(
                    "The id of a markup may only have lower-case letters, digits, dots and hyphens: '" + id + "'");
        }
        checkMark(id, open);
        checkMark(id, close);
        return new Markup(id, open, close, style);
    }

    private static void checkMark(String id, String mark) {
        Objects.requireNonNull(mark);
        if (mark.isEmpty() || mark.contains("\n") || mark.contains("\r")) {
            throw new IllegalArgumentException("A mark of the markup " + id + " is empty or has a line break");
        }
        for (String builtIn : BUILT_IN) {
            if (mark.contains(builtIn)) {
                throw new IllegalArgumentException("A mark of the markup " + id + " contains " + builtIn
                        + ", which is built-in markup: '" + mark + "'");
            }
        }
    }

    /**
     * A key of the title page whose value is printed at {@code place}.
     *
     * @throws IllegalArgumentException if {@code key} has other characters than letters A to Z and spaces, does not
     *                                  start and end with a letter, or is longer than 31 characters
     */
    public static TitlePageField titlePageField(String key, TitlePageField.Place place) {
        Objects.requireNonNull(key);
        Objects.requireNonNull(place);
        if (!key.matches(KEY)) {
            throw new IllegalArgumentException("A key of the title page has letters A to Z and spaces, starts and "
                    + "ends with a letter and has at most 31 characters: '" + key + "'");
        }
        return new Field(key, place);
    }

    /** {@code key} of the title page as the parser compares keys: lower case, with single spaces. */
    public static String normalizedKey(String key) {
        return key.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /**
     * The answer that a line is of {@code type}, with a marker of {@code markerLength} characters.
     *
     * @throws IllegalArgumentException if {@code markerLength} is negative
     */
    public static Match match(CustomLineType type, int markerLength) {
        Objects.requireNonNull(type);
        if (markerLength < 0) {
            throw new IllegalArgumentException("The length of a marker cannot be negative: " + markerLength);
        }
        return new LineMatch(type, markerLength);
    }

    /** Whether {@code type} is one of the types of {@code extension}. */
    public static boolean hasLineType(ParserExtension extension, CustomLineType type) {
        return extension.lineTypes().contains(type);
    }

    /** A rule and where it is asked. */
    record Rule(LineRule.Place place, LineRule rule) implements ParserExtension.Rule {

        Rule {
            Objects.requireNonNull(place);
            Objects.requireNonNull(rule);
        }
    }

    /** An extension as {@link ParserExtensionBuilder} builds it. */
    record Built(String id, List<CustomLineType> lineTypes, List<ParserExtension.Rule> lineRules,
                 List<TitlePageField> titlePageFields, List<InlineMarkup> inlineMarkups,
                 List<ResultProcessor> resultProcessors) implements ParserExtension {

        Built {
            lineTypes = List.copyOf(lineTypes);
            lineRules = List.copyOf(lineRules);
            titlePageFields = List.copyOf(titlePageFields);
            inlineMarkups = List.copyOf(inlineMarkups);
            resultProcessors = List.copyOf(resultProcessors);
        }
    }
}
