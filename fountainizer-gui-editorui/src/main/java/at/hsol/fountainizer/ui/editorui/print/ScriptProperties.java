package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.print.ScriptOptions;
import at.hsol.fountainizer.ui.editorui.text.TitlePage;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Title page and options of a script, as the dialog of the script properties shows them (spec, 4.17), and the
 * change of the text that puts them in.
 *
 * @param titlePage the values of the title page; a missing or blank one is not written
 * @param options   the options of the script
 */
public record ScriptProperties(Map<Field, String> titlePage, ScriptOptions options) {

    /** The entries of the title page the dialog offers, with their keys: the first one is written. */
    enum Field {
        TITLE(MessageKey.PROPERTIES_FIELD_TITLE, false, "Title"),
        CREDIT(MessageKey.PROPERTIES_FIELD_CREDIT, false, "Credit"),
        AUTHOR(MessageKey.PROPERTIES_FIELD_AUTHOR, false, "Author", "Authors"),
        SOURCE(MessageKey.PROPERTIES_FIELD_SOURCE, false, "Source"),
        DATE(MessageKey.PROPERTIES_FIELD_DATE, false, "Draft date", "Date"),
        CONTACT(MessageKey.PROPERTIES_FIELD_CONTACT, true, "Contact"),
        NOTES(MessageKey.PROPERTIES_FIELD_NOTES, true, "Notes"),
        COPYRIGHT(MessageKey.PROPERTIES_FIELD_COPYRIGHT, false, "Copyright");

        private final MessageKey messageKey;
        private final boolean multiline;
        private final String[] keys;

        Field(MessageKey messageKey, boolean multiline, String... keys) {
            this.messageKey = messageKey;
            this.multiline = multiline;
            this.keys = keys;
        }

        /** Its name in the dialog. */
        MessageKey messageKey() {
            return messageKey;
        }

        /** Whether the value often has several lines (an address). */
        boolean multiline() {
            return multiline;
        }

        String[] keys() {
            return Arrays.copyOf(keys, keys.length);
        }
    }

    public ScriptProperties {
        EnumMap<Field, String> copy = new EnumMap<>(Field.class);
        titlePage.forEach((field, value) -> copy.put(field, value == null ? "" : value.strip()));
        titlePage = Map.copyOf(copy);
    }

    /** What the text has. */
    public static ScriptProperties of(String text) {
        TitlePage page = TitlePage.of(text);
        Map<Field, String> values = new EnumMap<>(Field.class);
        Stream.of(Field.values()).forEach(field ->
                page.value(field.keys).ifPresent(value -> values.put(field, value)));
        return new ScriptProperties(values, ScriptOptions.of(page));
    }

    public ScriptProperties withOptions(ScriptOptions newOptions) {
        return new ScriptProperties(titlePage, newOptions);
    }

    String value(Field field) {
        return titlePage.getOrDefault(field, "");
    }

    /**
     * The change of {@code text} that gives it these properties: its title page written anew, entries the dialog
     * does not know kept. None if nothing changes.
     */
    public Optional<TitlePage.TextEdit> editOf(String text) {
        TitlePage page = TitlePage.of(text);
        ScriptProperties before = of(text);
        TitlePage changed = page;
        for (Field field : Field.values()) { // a loop: each change builds on the page before it
            if (!value(field).equals(before.value(field))) { // unchanged entries stay as written, all of them
                changed = changed.with(value(field), field.keys);
            }
        }
        if (!options.equals(before.options())) {
            changed = changed.with(options.format(), ScriptOptions.KEY);
        }
        return page.editTo(changed, text);
    }
}
