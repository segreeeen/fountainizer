package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.types.LineType;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author Felix Batusic
 */
public class Formatter {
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
            case CHARACTER -> textTrimmed.replaceFirst("@", "");
            case TRANSITION -> textTrimmed.trim()
                    .toUpperCase()
                    .replaceFirst(">", "");
            case CENTERED -> textTrimmed.trim()
                    .toUpperCase()
                    .replaceFirst(">", "")
                    .replace("<", "");
            case TITLEPAGE_CENTERED -> formatTitleText(textTrimmed, ParserConstants.TP_CENTERED);
            case TITLEPAGE_LEFT -> formatTitleText(textTrimmed, ParserConstants.TP_LEFT);
            case TITLEPAGE_TITLE -> formatTitleText(textTrimmed, ParserConstants.TP_TITLE);
            default -> textTrimmed;
        };
    }

    private static String formatTitleText(String s, String regex) {
        Pattern p = Pattern.compile(regex);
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
