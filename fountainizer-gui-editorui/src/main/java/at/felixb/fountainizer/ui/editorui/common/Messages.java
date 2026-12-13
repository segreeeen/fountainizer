package at.felixb.fountainizer.ui.editorui.common;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Texts of the user interface, in the language of the operating system: German for a German system,
 * English otherwise. The texts are in {@code messages.properties} (English) and {@code messages_de.properties}.
 */
public final class Messages {

    /** messages.properties beside this class. */
    private static final ResourceBundle BUNDLE =
            ResourceBundle.getBundle(Messages.class.getPackageName() + ".messages");

    private Messages() {
    }

    /** The text for {@code key}, with {@code {0}}, {@code {1}} … replaced by the arguments. */
    public static String get(MessageKey key, Object... arguments) {
        String text = BUNDLE.getString(key.key());
        return arguments.length == 0 ? text : MessageFormat.format(text, arguments);
    }

    /** The language the texts are in: the one of the system if there are texts in it, else English. */
    public static Locale locale() {
        return BUNDLE.getLocale().getLanguage().isEmpty() ? Locale.ENGLISH : BUNDLE.getLocale();
    }

    /** The text of {@code key} without "…": a menu entry "Speichern unter…" as the title of its dialog. */
    public static String withoutEllipsis(MessageKey key) {
        return get(key).replace("…", "");
    }

    /** The name of a constant as it is written in keys: {@code SAVE_AS} is {@code saveAs}. */
    public static String keyName(Enum<?> constant) {
        String[] words = constant.name().toLowerCase(Locale.ROOT).split("_");
        return words[0] + Stream.of(words).skip(1)
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining());
    }
}
