package at.felixb.fountainizer.ui.editorui.text;

import java.util.regex.Pattern;

/**
 * The name of a script that was never saved: its title, or else the start of its text. Spaces become {@code _},
 * characters that are not allowed in file names are left out, and a long name is shortened in the middle:
 * {@code Die unglaubliche Geschichte} gives {@code Die_un...hichte}.
 */
public final class PlaceholderName {

    static final int MAX_LENGTH = 15;
    private static final String GAP = "...";
    /** Not allowed in file names on Windows, macOS or Linux. */
    /** Characters that file systems do not allow in a file name. */
    public static final Pattern NOT_IN_FILE_NAMES = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private PlaceholderName() {
    }

    /**
     * @param title the title of the title page, or null if there is none
     * @param text  the whole text
     * @return the name, empty if neither title nor text give one
     */
    public static String of(String title, String text) {
        String name = fileName(title == null ? "" : title);
        return name.isEmpty() ? fileName(firstLine(text)) : name;
    }

    private static String firstLine(String text) {
        return text.lines().filter(line -> !line.isBlank()).findFirst().orElse("");
    }

    private static String fileName(String text) {
        String name = NOT_IN_FILE_NAMES.matcher(text).replaceAll("").strip();
        name = SPACES.matcher(name).replaceAll("_");
        return shortenedInTheMiddle(name);
    }

    private static String shortenedInTheMiddle(String name) {
        if (name.length() <= MAX_LENGTH) {
            return name;
        }
        int kept = MAX_LENGTH - GAP.length();
        int head = (kept + 1) / 2;
        return name.substring(0, head) + GAP + name.substring(name.length() - (kept - head));
    }
}
