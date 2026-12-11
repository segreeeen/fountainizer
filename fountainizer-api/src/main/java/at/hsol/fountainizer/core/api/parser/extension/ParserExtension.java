package at.hsol.fountainizer.core.api.parser.extension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * An extension of the parser, such as one a plugin brings (plugin spec, 9 and 13.1): what it adds to the Fountain
 * syntax. It cannot be changed once built, so a parser may use it on any thread, also while parsing in the background.
 * <p>
 * Extensions run in the order of their ids, so the result is always the same (plugin spec, 9.1). Build one with
 * {@link #builder(String)}:
 * <pre>{@code
 * CustomLineType sound = CustomLineType.builder("at.example.radio.sound", "Sound").uppercase().build();
 * ParserExtension radio = ParserExtension.builder("at.example.radio")
 *         .lineType(sound)
 *         .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
 *                 ? Optional.of(Match.of(sound, 6)) : Optional.empty())
 *         .build();
 * }</pre>
 *
 * @param id        who it is: lower-case letters, digits, dots and hyphens, such as the id of the plugin that brings it
 * @param lineTypes the types of lines it adds (plugin spec, 9.2); each id starts with its id and a dot
 * @param lineRules the rules that find lines of them, in the order they are asked
 * @param titlePageFields the keys of the title page it adds (plugin spec, 9.3)
 * @param inlineMarkups the markup inside lines it adds (plugin spec, 9.4); each id starts with its id and a dot
 * @param resultProcessors what works on the finished result (plugin spec, 9.5), in the order they run
 */
public record ParserExtension(String id, List<CustomLineType> lineTypes, List<Rule> lineRules,
                              List<TitlePageField> titlePageFields, List<InlineMarkup> inlineMarkups,
                              List<ResultProcessor> resultProcessors) {

    /**
     * A rule and where it is asked.
     *
     * @param place where it is asked
     * @param rule  the rule
     */
    public record Rule(LineRule.Place place, LineRule rule) {

        public Rule {
            Objects.requireNonNull(place);
            Objects.requireNonNull(rule);
        }
    }

    /**
     * @throws IllegalArgumentException if {@code id} is empty or has other characters than lower-case letters,
     *                                  digits, dots and hyphens; or the id of a line type does not start with it and a
     *                                  dot, or two have the same id; or two keys of the title page are the same,
     *                                  case not counting; the same for the ids of markup
     */
    public ParserExtension {
        Objects.requireNonNull(id);
        if (!id.matches("[a-z0-9.\\-]+")) {
            throw new IllegalArgumentException(
                    "The id of a parser extension may only have lower-case letters, digits, dots and hyphens: '"
                            + id + "'");
        }
        lineTypes = List.copyOf(lineTypes);
        lineRules = List.copyOf(lineRules);
        titlePageFields = List.copyOf(titlePageFields);
        inlineMarkups = List.copyOf(inlineMarkups);
        resultProcessors = List.copyOf(resultProcessors);
        checkIds(id, "line type", lineTypes.stream().map(CustomLineType::id).toList());
        checkIds(id, "markup", inlineMarkups.stream().map(InlineMarkup::id).toList());
        Set<String> keys = new HashSet<>();
        for (TitlePageField field : titlePageFields) {
            if (!keys.add(field.normalizedKey())) {
                throw new IllegalArgumentException("Two keys of the title page are " + field.key());
            }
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

    /** Whether {@code type} is one of its types. */
    public boolean hasLineType(CustomLineType type) {
        return lineTypes.contains(type);
    }

    /** Starts building an extension with {@code id}; see {@link ParserExtension#ParserExtension}. */
    public static Builder builder(String id) {
        return new Builder(id);
    }

    /** Builds a {@link ParserExtension}. */
    public static final class Builder {

        private final String id;
        private final List<CustomLineType> lineTypes = new ArrayList<>();
        private final List<Rule> lineRules = new ArrayList<>();
        private final List<TitlePageField> titlePageFields = new ArrayList<>();
        private final List<InlineMarkup> inlineMarkups = new ArrayList<>();
        private final List<ResultProcessor> resultProcessors = new ArrayList<>();

        private Builder(String id) {
            this.id = Objects.requireNonNull(id);
        }

        /**
         * Adds a type of line (plugin spec, 9.2). A rule finds its lines; a type no rule gives is still shown in the
         * settings.
         */
        public Builder lineType(CustomLineType type) {
            lineTypes.add(Objects.requireNonNull(type));
            return this;
        }

        /**
         * Adds a rule that finds lines of its types, asked at {@code place}. What it gives counts only if it is one
         * of the types added with {@link #lineType}; else the line is taken as not matched.
         */
        public Builder lineRule(LineRule.Place place, LineRule rule) {
            lineRules.add(new Rule(place, rule));
            return this;
        }

        /**
         * Adds a key of the title page (plugin spec, 9.3), whose value is printed at {@code place}.
         *
         * @throws IllegalArgumentException as {@link TitlePageField#TitlePageField} does
         */
        public Builder titlePageField(String key, TitlePageField.Place place) {
            titlePageFields.add(TitlePageField.of(key, place));
            return this;
        }

        /**
         * Adds markup inside lines (plugin spec, 9.4): the text between {@code open} and {@code close} is printed in
         * {@code style}.
         *
         * @throws IllegalArgumentException as {@link InlineMarkup#InlineMarkup} does
         */
        public Builder inlineMarkup(String markupId, String open, String close, InlineMarkup.Style style) {
            inlineMarkups.add(InlineMarkup.of(markupId, open, close, style));
            return this;
        }

        /** Adds what works on the finished result (plugin spec, 9.5); processors run in the order they are added. */
        public Builder resultProcessor(ResultProcessor processor) {
            resultProcessors.add(Objects.requireNonNull(processor));
            return this;
        }

        /**
         * @throws IllegalArgumentException as {@link ParserExtension#ParserExtension} does
         */
        public ParserExtension build() {
            return new ParserExtension(id, lineTypes, lineRules, titlePageFields, inlineMarkups, resultProcessors);
        }
    }
}
