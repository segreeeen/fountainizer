package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.ui.editorui.extension.Registration;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The formats of the plugins that the export dialog offers. Thread-safe. */
public final class PluginFormats {

    private static final PluginFormats SHARED = new PluginFormats();

    private final Map<String, PluginFormat> formats = new LinkedHashMap<>();

    /** The editor's formats, which the plugins add to. */
    public static PluginFormats shared() {
        return SHARED;
    }

    /**
     * Adds {@code format} until the registration is closed.
     *
     * @throws IllegalArgumentException if there is a format with the same key already
     */
    public Registration add(PluginFormat format) {
        Objects.requireNonNull(format);
        synchronized (formats) {
            if (formats.containsKey(format.key())) {
                throw new IllegalArgumentException("There is an export format " + format.key() + " already");
            }
            formats.put(format.key(), format);
        }
        return () -> {
            synchronized (formats) {
                formats.remove(format.key(), format);
            }
        };
    }

    /** All formats, by name. */
    public List<PluginFormat> all() {
        synchronized (formats) {
            return formats.values().stream().sorted(Comparator.comparing(PluginFormat::name)
                    .thenComparing(PluginFormat::key)).toList();
        }
    }

    /** Those of {@code keys} that there are, by name; keys of formats that are gone are left out. */
    public List<PluginFormat> of(Collection<String> keys) {
        return all().stream().filter(format -> keys.contains(format.key())).toList();
    }
}
