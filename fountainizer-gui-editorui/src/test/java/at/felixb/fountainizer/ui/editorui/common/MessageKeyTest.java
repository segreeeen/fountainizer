package at.felixb.fountainizer.ui.editorui.common;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link MessageKey} and the texts in the properties files belong together: every key has a text in every language,
 * no file has a text without a key, and the texts of one key take the same arguments in every language.
 */
class MessageKeyTest {

    /** The files of the languages, read as they are: a missing German text must not fall back to English. */
    private static final List<String> FILES = List.of("messages.properties", "messages_de.properties");
    /** {@code {0}}, also with a format: {@code {0,number}}. */
    private static final Pattern ARGUMENT = Pattern.compile("\\{(\\d+)[^}]*}");
    private static final Pattern WORD_START = Pattern.compile("([a-z0-9])([A-Z])");
    private static final Pattern SEPARATORS = Pattern.compile("[.\\-_]+");

    @Test
    void everyKeyHasATextInEveryLanguage() throws IOException {
        Set<String> keys = Stream.of(MessageKey.values()).map(MessageKey::key)
                .collect(Collectors.toCollection(TreeSet::new));
        for (String file : FILES) {
            Set<String> texts = new TreeSet<>(read(file).stringPropertyNames());
            assertEquals(Set.of(), difference(keys, texts), "keys without a text in " + file);
            assertEquals(Set.of(), difference(texts, keys), "texts in " + file + " without a MessageKey");
        }
    }

    @Test
    void theTextsOfAKeyTakeTheSameArgumentsInEveryLanguage() throws IOException {
        Properties english = read(FILES.get(0));
        Properties german = read(FILES.get(1));
        for (MessageKey key : MessageKey.values()) {
            assertEquals(arguments(english.getProperty(key.key())), arguments(german.getProperty(key.key())),
                    key.name());
        }
    }

    /** The name of a constant is its key in capitals: {@code dock.float.tip} is {@code DOCK_FLOAT_TIP}. */
    @Test
    void aConstantIsNamedAfterItsKey() {
        for (MessageKey key : MessageKey.values()) {
            String camelCaseSplit = WORD_START.matcher(key.key()).replaceAll("$1_$2");
            assertEquals(SEPARATORS.matcher(camelCaseSplit).replaceAll("_").toUpperCase(Locale.ROOT), key.name());
        }
    }

    private static Properties read(String file) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = Objects.requireNonNull(Messages.class.getResourceAsStream(file), file);
                Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    private static Set<String> difference(Set<String> from, Set<String> without) {
        return from.stream().filter(key -> !without.contains(key)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<Integer> arguments(String text) {
        return ARGUMENT.matcher(text).results().map(found -> Integer.parseInt(found.group(1)))
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
