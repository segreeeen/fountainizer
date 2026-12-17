package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.Match;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * @author Felix Batusic
 */
public class Formatter {
    private static final Pattern AT = Pattern.compile("@");
    private static final Pattern GT = Pattern.compile(">");
    private static final Pattern TILDE = Pattern.compile("~");
    private static final Pattern SECTION_MARKS = Pattern.compile("^#+");

    static String format(String text, LineType type) {
        Objects.requireNonNull(type);

        return formatLineType(text, type);
    }

    /**
     * The text of a line of a type of an extension, as that type is printed: without the marker,
     * unless the type prints it, and in capitals if the type says so. Emphasis is given to the parts of its text by
     * the line itself.
     */
    static String formatCustom(String text, Match match) {
        if (text == null) {
            return null;
        }
        CustomLineType type = match.type();
        String shown = type.printMarker() ? text : text.substring(match.markerLength());
        shown = shown.trim();
        return type.uppercase() ? shown.toUpperCase() : shown;
    }

    private static String formatLineType(String text, LineType type) {
        if (text == null) {
            return null;
        }

        String textTrimmed = text.trim();
        return switch (type) {
            case CHARACTER -> AT.matcher(textTrimmed).replaceFirst("");
            // forced heading ".FLASHBACK": the period is markup and not printed
            case HEADING -> ParserConstants.L_HEADING_CUSTOM.matcher(textTrimmed).matches()
                    ? textTrimmed.substring(1) : textTrimmed;
            case LYRICS -> TILDE.matcher(textTrimmed).replaceFirst("").trim();
            // trim after removing the markup, "> FADE OUT." must not keep the space after ">"
            case TRANSITION -> GT.matcher(textTrimmed.toUpperCase()).replaceFirst("").trim();
            // centered text stays as written ("> The End <"), only transitions are uppercase
            case CENTERED -> GT.matcher(textTrimmed).replaceFirst("")
                    .replace("<", "").trim();
            // the marks are markup: "## Arrival", "= Jim comes home.", "!JIM" for action
            case SECTION -> SECTION_MARKS.matcher(textTrimmed).replaceFirst("").trim();
            case SYNOPSIS -> textTrimmed.substring(1).trim();
            case ACTION -> textTrimmed.startsWith("!") ? textTrimmed.substring(1).trim() : textTrimmed;
            default -> textTrimmed;
        };
    }

}
