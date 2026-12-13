package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.plugin.internal.Values;
import at.felixb.fountainizer.plugin.settings.PluginSettings;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * The settings of one plugin: kept in the editor's settings file, each under
 * {@code plugin.<plugin-id>.<key>}, and saved in the background whenever the plugin sets one. A setting that cannot
 * be read as its type has its default.
 */
final class StoredSettings implements PluginSettings {

    private static final System.Logger LOG = System.getLogger(StoredSettings.class.getName());

    private final String prefix;
    private final Properties saved;
    private final Path file;
    private final Executor saver;
    private final Executor pluginThread;
    /** Every setting asked for, by its key: asked again, it is the same variable. */
    private final Map<String, Setting> settings = new HashMap<>();

    private record Setting(Class<?> type, Variable<?> variable) {
    }

    /**
     * @param saved        the editor's settings, as read at the start
     * @param file         where they are saved
     * @param saver        the thread that saves the editor's settings, one change after the other
     * @param pluginThread where the plugin learns of changes
     */
    StoredSettings(String pluginId, Properties saved, Path file, Executor saver, Executor pluginThread) {
        this.prefix = "plugin." + pluginId + ".";
        this.saved = saved;
        this.file = file;
        this.saver = saver;
        this.pluginThread = pluginThread;
    }

    @Override
    public Variable<Boolean> booleanSetting(String key, boolean defaultValue) {
        return setting(key, Boolean.class, defaultValue, text -> switch (text) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException(text);
        });
    }

    @Override
    public Variable<Integer> integerSetting(String key, int defaultValue) {
        return setting(key, Integer.class, defaultValue, Integer::valueOf);
    }

    @Override
    public Variable<String> stringSetting(String key, String defaultValue) {
        return setting(key, String.class, Objects.requireNonNull(defaultValue), text -> text);
    }

    @SuppressWarnings("unchecked")
    private synchronized <T> Variable<T> setting(String key, Class<T> type, T defaultValue,
                                                 Function<String, T> read) {
        if (!key.matches("[a-zA-Z0-9.\\-_]+")) {
            throw new IllegalArgumentException("The setting key '" + key
                    + "' may only have letters, digits, dots, hyphens and underscores");
        }
        Setting known = settings.get(key);
        if (known != null) {
            if (known.type() != type) {
                throw new IllegalArgumentException("The setting " + key + " is a " + known.type().getSimpleName()
                        + ", not a " + type.getSimpleName());
            }
            return (Variable<T>) known.variable();
        }
        Variable<T> variable = Values.setting(pluginThread, stored(key, defaultValue, read));
        Scope.GLOBAL.live(variable).listen(false, value -> save(key, String.valueOf(value)));
        settings.put(key, new Setting(type, variable));
        return variable;
    }

    private <T> T stored(String key, T defaultValue, Function<String, T> read) {
        String text = saved.getProperty(prefix + key);
        if (text == null) {
            return defaultValue;
        }
        try {
            return read.apply(text.strip());
        } catch (IllegalArgumentException e) {
            LOG.log(System.Logger.Level.WARNING, "The setting {0} is not readable, its default is used: {1}",
                    prefix + key, text);
            return defaultValue;
        }
    }

    private void save(String key, String value) {
        saver.execute(() -> SettingsFile.update(file, Map.of(prefix + key, value)));
    }
}
