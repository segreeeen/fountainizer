package at.hsol.fountainizer.ui.editorui;

import java.text.MessageFormat;
import java.util.ResourceBundle;

/**
 * Texts of the user interface, in the language of the operating system: German for a German system,
 * English otherwise. The texts are in {@code messages.properties} (English) and {@code messages_de.properties}.
 */
final class Messages {

    private static final ResourceBundle BUNDLE = ResourceBundle.getBundle("at.hsol.fountainizer.ui.editorui.messages");

    private Messages() {
    }

    /** The text for {@code key}, with {@code {0}}, {@code {1}} … replaced by the arguments. */
    static String get(String key, Object... arguments) {
        String text = BUNDLE.getString(key);
        return arguments.length == 0 ? text : MessageFormat.format(text, arguments);
    }

    /** The text of {@code key} without "…": a menu entry "Speichern unter…" as the title of its dialog. */
    static String withoutEllipsis(String key) {
        return get(key).replace("…", "");
    }
}
