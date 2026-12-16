package at.felixb.fountainizer.core.api.parser.extension;

import java.util.List;

/**
 * An extension of the parser, such as one a plugin brings: what it adds to the Fountain syntax. It may not change, so
 * that a parser may use it on any thread, also while parsing in the background.
 * <p>
 * Extensions run in the order of their ids, so the result is always the same. A parser refuses an extension whose id
 * is empty or has other characters than lower-case letters, digits, dots and hyphens; where the id of a line type or
 * of a markup does not start with the id of the extension and a dot, or two have the same id; or where two keys of
 * the title page are the same, case and runs of spaces not counting.
 */
public interface ParserExtension {

    /** A rule and where it is asked. */
    interface Rule {

        /** Where it is asked. */
        LineRule.Place place();

        /** The rule. */
        LineRule rule();
    }

    /** Who it is: lower-case letters, digits, dots and hyphens, such as the id of the plugin that brings it. */
    String id();

    /** The types of lines it adds; each id starts with its id and a dot. */
    List<CustomLineType> lineTypes();

    /** The rules that find lines of its types, in the order they are asked. */
    List<Rule> lineRules();

    /** The keys of the title page it adds. */
    List<TitlePageField> titlePageFields();

    /** The markup inside lines it adds; each id starts with its id and a dot. */
    List<InlineMarkup> inlineMarkups();

    /** What works on the finished result, in the order they run. */
    List<ResultProcessor> resultProcessors();
}
