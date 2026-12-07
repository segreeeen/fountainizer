package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.types.LineType;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * @author Felix Batusic
 */
public class Formatter {
    private static final Pattern AT = Pattern.compile("@");
    private static final Pattern GT = Pattern.compile(">");
    private static final Pattern TILDE = Pattern.compile("~");

    static String format(String text, LineType type) {
        Objects.requireNonNull(type);

        return formatLineType(text, type);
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
            default -> textTrimmed;
        };
    }

}
