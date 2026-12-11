package at.hsol.fountainizer.core.api.parser.extension;

import java.util.Optional;

/**
 * Tells whether a line is of a type of an extension (plugin spec, 9.2 and 13.2). Where it is asked is given when it is
 * added to the extension ({@link ParserExtension.Builder#lineRule}): before the built-in types, or only for lines that
 * would else be action. The first rule that matches wins, in the order of the extensions' ids.
 * <p>
 * A rule sees only the line and its neighbors, and must give the same answer for the same text: the parser runs it in
 * the background, and may run it again at any time.
 */
@FunctionalInterface
public interface LineRule {

    /** Where a rule is asked. */
    enum Place {
        /** Before the built-in types, right after a line is found not to be empty: the rule wins over them. */
        BEFORE_BUILTIN,
        /** Only for lines that would else be action; never for lines of dialogue. */
        INSTEAD_OF_ACTION
    }

    /** The type of {@code line} and the length of its marker, or nothing if it is not one of the extension's. */
    Optional<Match> test(LineContext line);
}
