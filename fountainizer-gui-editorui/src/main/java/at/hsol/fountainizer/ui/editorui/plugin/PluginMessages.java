package at.hsol.fountainizer.ui.editorui.plugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * The texts of a plugin (plugin spec, 8.8): {@code messages.properties} at the top level of its JAR, and the files
 * for languages beside it ({@code messages_de.properties}), in the language of the editor. Read from the plugin's
 * module directly: a module may not use {@code ResourceBundle.Control}.
 */
final class PluginMessages {

    private PluginMessages() {
    }

    static ResourceBundle load(Module module, Locale locale) {
        ResourceBundle bundle = new Empty();
        List<String> names = List.of("messages", "messages_" + locale.getLanguage(),
                "messages_" + locale.getLanguage() + "_" + locale.getCountry());
        for (String name : names) { // the general texts first: the more special ones fall back to them
            try (InputStream in = module.getResourceAsStream(name + ".properties")) {
                if (in != null) {
                    bundle = new Bundle(new InputStreamReader(in, StandardCharsets.UTF_8), bundle);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return bundle;
    }

    /** The texts of one file, with those of a more general file behind them. */
    private static final class Bundle extends PropertyResourceBundle {

        Bundle(InputStreamReader reader, ResourceBundle parent) throws IOException {
            super(reader);
            setParent(parent);
        }
    }

    /** No texts: for a plugin without any. */
    private static final class Empty extends ResourceBundle {

        @Override
        protected Object handleGetObject(String key) {
            return null;
        }

        @Override
        public Enumeration<String> getKeys() {
            return Collections.emptyEnumeration();
        }
    }
}
