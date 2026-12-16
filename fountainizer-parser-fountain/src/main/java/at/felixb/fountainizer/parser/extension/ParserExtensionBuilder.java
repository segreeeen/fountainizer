package at.felixb.fountainizer.parser.extension;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.ResultProcessor;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Builds a {@link ParserExtension} that cannot be changed once built:
 * <pre>{@code
 * CustomLineType sound = CustomLineTypeBuilder.lineType("at.example.radio.sound", "Sound").uppercase().build();
 * ParserExtension radio = ParserExtensionBuilder.extension("at.example.radio")
 *         .lineType(sound)
 *         .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
 *                 ? Optional.of(line.match(sound, 6)) : Optional.empty())
 *         .build();
 * }</pre>
 */
public final class ParserExtensionBuilder {

    private final String id;
    private final List<CustomLineType> lineTypes = new ArrayList<>();
    private final List<ParserExtension.Rule> lineRules = new ArrayList<>();
    private final List<TitlePageField> titlePageFields = new ArrayList<>();
    private final List<InlineMarkup> inlineMarkups = new ArrayList<>();
    private final List<ResultProcessor> resultProcessors = new ArrayList<>();

    private ParserExtensionBuilder(String id) {
        this.id = Objects.requireNonNull(id);
    }

    /** Starts building an extension with {@code id}. */
    public static ParserExtensionBuilder extension(String id) {
        return new ParserExtensionBuilder(id);
    }

    /** Adds a type of line. A rule finds its lines; a type no rule gives is still shown in the settings. */
    public ParserExtensionBuilder lineType(CustomLineType type) {
        lineTypes.add(Objects.requireNonNull(type));
        return this;
    }

    /**
     * Adds a rule that finds lines of its types, asked at {@code place}. What it gives counts only if it is one of the
     * types added with {@link #lineType}; else the line is taken as not matched.
     */
    public ParserExtensionBuilder lineRule(LineRule.Place place, LineRule rule) {
        lineRules.add(new Extensions.Rule(place, rule));
        return this;
    }

    /**
     * Adds a key of the title page, whose value is printed at {@code place}.
     *
     * @throws IllegalArgumentException as {@link Extensions#titlePageField} does
     */
    public ParserExtensionBuilder titlePageField(String key, TitlePageField.Place place) {
        titlePageFields.add(Extensions.titlePageField(key, place));
        return this;
    }

    /**
     * Adds markup inside lines: the text between {@code open} and {@code close} is printed in {@code style}.
     *
     * @throws IllegalArgumentException as {@link Extensions#markup} does
     */
    public ParserExtensionBuilder inlineMarkup(String markupId, String open, String close, InlineMarkup.Style style) {
        inlineMarkups.add(Extensions.markup(markupId, open, close, style));
        return this;
    }

    /** Adds what works on the finished result; processors run in the order they are added. */
    public ParserExtensionBuilder resultProcessor(ResultProcessor processor) {
        resultProcessors.add(Objects.requireNonNull(processor));
        return this;
    }

    /**
     * @throws IllegalArgumentException as {@link Extensions#check} does
     */
    public ParserExtension build() {
        ParserExtension extension = new Extensions.Built(id, lineTypes, lineRules, titlePageFields, inlineMarkups,
                resultProcessors);
        Extensions.check(extension);
        return extension;
    }
}
