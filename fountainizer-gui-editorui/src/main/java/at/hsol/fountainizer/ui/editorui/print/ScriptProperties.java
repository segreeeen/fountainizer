package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.print.ScriptOptions;
import at.hsol.fountainizer.ui.editorui.text.TitlePage;

import at.hsol.fountainizer.ui.editorui.script.ParserExtensions;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Title page and options of a script, as the dialog of the script properties shows them, and the
 * change of the text that puts them in.
 *
 * @param titlePage    the values of the title page; a missing or blank one is not written
 * @param customFields the values of the keys of the title page of parser extensions, by the key as the extension
 *                     gives it, in the order they are shown; a blank one is not written
 * @param options      the options of the script
 */
public record ScriptProperties(Map<Field, String> titlePage, Map<String, String> customFields,
                               ScriptOptions options) {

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
        Map<String, String> customCopy = new LinkedHashMap<>();
        customFields.forEach((key, value) -> customCopy.put(key, value == null ? "" : value.strip()));
        customFields = Collections.unmodifiableMap(customCopy);
    }

    /** Title page and options without keys of parser extensions. */
    public ScriptProperties(Map<Field, String> titlePage, ScriptOptions options) {
        this(titlePage, Map.of(), options);
    }

    /** What the text has, with the keys of the title page of the active parser extensions. */
    public static ScriptProperties of(String text) {
        return of(text, activeKeys());
    }

    private static List<String> activeKeys() {
        return ParserExtensions.shared().titlePageFields().stream().map(field -> field.field().key()).toList();
    }

    /**
     * The title page of {@code text}; it may start with one of {@code customKeys} or with a key of an active parser
     * extension.
     */
    private static TitlePage page(String text, Collection<String> customKeys) {
        Set<String> keys = new LinkedHashSet<>(customKeys);
        keys.addAll(activeKeys());
        return TitlePage.of(text, keys);
    }

    /** What the text has, with {@code customKeys}, keys of the title page of parser extensions, in this order. */
    public static ScriptProperties of(String text, Collection<String> customKeys) {
        TitlePage page = page(text, customKeys);
        Map<Field, String> values = new EnumMap<>(Field.class);
        Stream.of(Field.values()).forEach(field ->
                page.value(field.keys).ifPresent(value -> values.put(field, value)));
        Map<String, String> customValues = new LinkedHashMap<>();
        customKeys.forEach(key -> customValues.put(key, page.value(key).orElse("")));
        return new ScriptProperties(values, customValues, ScriptOptions.of(page));
    }

    public ScriptProperties withOptions(ScriptOptions newOptions) {
        return new ScriptProperties(titlePage, customFields, newOptions);
    }

    String value(Field field) {
        return titlePage.getOrDefault(field, "");
    }

    /** The value of the key {@code key} of a parser extension; empty if there is none. */
    String customValue(String key) {
        return customFields.getOrDefault(key, "");
    }

    /**
     * The change of {@code text} that gives it these properties: its title page written anew, entries the dialog
     * does not know kept. The plugins the options name stay as {@code text} has them: they change only when the
     * script is saved ({@link #pluginsEditOf}). None if nothing changes.
     */
    public Optional<TitlePage.TextEdit> editOf(String text) {
        TitlePage page = page(text, customFields.keySet());
        ScriptProperties before = of(text, customFields.keySet());
        TitlePage changed = page;
        for (Field field : Field.values()) { // a loop: each change builds on the page before it
            if (!value(field).equals(before.value(field))) { // unchanged entries stay as written, all of them
                changed = changed.with(value(field), field.keys);
            }
        }
        for (String key : customFields.keySet()) { // a loop: each change builds on the page before it
            if (!customValue(key).equals(before.customValue(key))) {
                changed = changed.with(customValue(key), key);
            }
        }
        ScriptOptions newOptions = options.withPlugins(before.options().plugins());
        if (!newOptions.equals(before.options())) {
            changed = changed.with(newOptions.format(), ScriptOptions.KEY);
        }
        return page.editTo(changed, text);
    }

    /**
     * The change of {@code text} that makes its options name {@code plugins} as the plugins it uses, all other
     * options as they are. None if they name them already.
     */
    public static Optional<TitlePage.TextEdit> pluginsEditOf(String text, Set<String> plugins) {
        TitlePage page = page(text, List.of());
        ScriptOptions before = ScriptOptions.of(page);
        if (before.plugins().equals(Set.copyOf(plugins))) {
            return Optional.empty();
        }
        return page.editTo(page.with(before.withPlugins(plugins).format(), ScriptOptions.KEY), text);
    }
}
