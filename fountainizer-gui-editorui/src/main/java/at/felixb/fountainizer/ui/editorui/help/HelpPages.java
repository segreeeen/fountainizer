package at.felixb.fountainizer.ui.editorui.help;

import at.felixb.fountainizer.ui.editorui.settings.Command;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import javafx.scene.input.KeyCombination;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/**
 * The texts of the menu Help that come with the editor: the guide and the example script, in German for a German
 * editor and in English for every other language.
 */
public final class HelpPages {

    /** Where the guide gets the list of the shortcuts, which can be changed and so is not part of the page. */
    static final String SHORTCUTS_MARK = "<!-- shortcuts -->";

    private HelpPages() {
    }

    /** The example script, as Fountain text. */
    public static String example(Locale locale) {
        return read("sample." + language(locale) + ".fountain");
    }

    /** The guide as a page of HTML, with {@code shortcuts} in the list of the shortcuts. */
    public static String guide(Locale locale, Shortcuts shortcuts) {
        return read("guide." + language(locale) + ".html").replace(SHORTCUTS_MARK, shortcutList(shortcuts));
    }

    /**
     * The commands that have a shortcut, as tables in HTML, one per section of the list of shortcuts in the
     * settings, in its order. Commands without a shortcut are left out, and so is a section without any.
     */
    static String shortcutList(Shortcuts shortcuts) {
        StringBuilder html = new StringBuilder();
        Command.Section section = null;
        for (Command command : shortcuts.commands()) {
            Optional<KeyCombination> shortcut = shortcuts.of(command);
            if (shortcut.isEmpty()) {
                continue;
            }
            if (!command.section().equals(section)) {
                if (section != null) {
                    html.append("</table>\n");
                }
                section = command.section();
                html.append("<h3>").append(escape(section.title())).append("</h3>\n<table class=\"keys\">\n");
            }
            html.append("<tr><td>").append(escape(command.label())).append("</td><td><kbd>")
                    .append(escape(shortcut.get().getDisplayText())).append("</kbd></td></tr>\n");
        }
        if (section != null) {
            html.append("</table>\n");
        }
        return html.toString();
    }

    private static String language(Locale locale) {
        return locale.getLanguage().equals("de") ? "de" : "en";
    }

    private static String read(String name) {
        try (InputStream in = HelpPages.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("Missing in the editor: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
