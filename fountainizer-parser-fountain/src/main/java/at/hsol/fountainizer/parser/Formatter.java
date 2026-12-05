package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.types.LineType;

import java.util.Objects;
import java.util.regex.Matcher;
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
            case CENTERED -> GT.matcher(textTrimmed.toUpperCase()).replaceFirst("")
                    .replace("<", "").trim();
            case TITLEPAGE_CENTERED -> formatTitleText(textTrimmed, ParserConstants.TP_CENTERED);
            case TITLEPAGE_LEFT -> formatTitleText(textTrimmed, ParserConstants.TP_LEFT);
            case TITLEPAGE_TITLE -> formatTitleText(textTrimmed, ParserConstants.TP_TITLE);
            default -> textTrimmed;
        };
    }

    private static String formatTitleText(String s, Pattern p) {
        Matcher m = p.matcher(s);
        if (m.find()) {
            String rets = s.substring(m.end());
            if (rets.isEmpty()) {
                return s;
            }
        }

        return s;
    }
}
