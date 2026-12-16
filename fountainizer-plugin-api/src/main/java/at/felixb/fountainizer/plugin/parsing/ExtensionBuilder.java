package at.felixb.fountainizer.plugin.parsing;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.ResultProcessor;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;

/**
 * Builds a parser extension; a plugin gets one from {@link Parsing#extension(String)}. The extension cannot be
 * changed once built, so the editor may parse with it on any thread.
 * <pre>{@code
 * Parsing parsing = context.parsing();
 * CustomLineType sound = parsing.lineType("at.example.radio.sound", "Sound").uppercase().build();
 * ParserExtension radio = parsing.extension("at.example.radio")
 *         .lineType(sound)
 *         .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
 *                 ? Optional.of(line.match(sound, 6)) : Optional.empty())
 *         .build();
 * parsing.addExtension(radio);
 * }</pre>
 */
public interface ExtensionBuilder {

    /** Adds a type of line. A rule finds its lines; a type no rule gives is still shown in the settings. */
    ExtensionBuilder lineType(CustomLineType type);

    /**
     * Adds a rule that finds lines of its types, asked at {@code place}. What it gives counts only if it is one of the
     * types added with {@link #lineType}; else the line is taken as not matched.
     */
    ExtensionBuilder lineRule(LineRule.Place place, LineRule rule);

    /**
     * Adds a key of the title page, whose value is printed at {@code place}.
     *
     * @throws IllegalArgumentException if {@code key} has other characters than letters A to Z and spaces, does not
     *                                  start and end with a letter, or is longer than 31 characters
     */
    ExtensionBuilder titlePageField(String key, TitlePageField.Place place);

    /**
     * Adds markup inside lines: the text between {@code open} and {@code close} is printed in {@code style}.
     *
     * @throws IllegalArgumentException if {@code markupId} has other characters than lower-case letters, digits, dots
     *                                  and hyphens, or a mark is empty, has a line break or contains built-in markup
     *                                  ({@code *}, {@code _}, {@code [[}, {@code ]]}, {@code /*})
     */
    ExtensionBuilder inlineMarkup(String markupId, String open, String close, InlineMarkup.Style style);

    /** Adds what works on the finished result; processors run in the order they are added. */
    ExtensionBuilder resultProcessor(ResultProcessor processor);

    /**
     * The extension.
     *
     * @throws IllegalArgumentException if its id is empty or has other characters than lower-case letters, digits,
     *                                  dots and hyphens; or the id of a line type or of a markup does not start with
     *                                  its id and a dot, or two have the same id; or two keys of the title page are
     *                                  the same, case not counting
     */
    ParserExtension build();
}
