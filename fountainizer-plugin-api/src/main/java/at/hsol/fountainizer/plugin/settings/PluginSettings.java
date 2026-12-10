package at.hsol.fountainizer.plugin.settings;

import at.hsol.fountainizer.plugin.Variable;

/**
 * The plugin's own settings (spec 8.8). They are saved in the editor's settings file, under names that start with
 * {@code plugin.<plugin-id>.}, so they survive a restart.
 * <p>
 * Each setting is a {@link Variable}: it starts with the saved value, or with {@code defaultValue} if nothing is
 * saved yet, and every change to it is saved right away. Asking twice for the same key gives the same variable, so
 * all parts of the plugin see the same value. A variable can be given directly to a building block, for example to
 * {@code Action.Builder.toggleWith} or {@code StatusItem.Builder.visibleWhen}.
 */
public interface PluginSettings {

    /** An on/off setting, for example whether something is visible. */
    Variable<Boolean> getBooleanSetting(String key, boolean defaultValue);

    /** A number setting. */
    Variable<Integer> getIntegerSetting(String key, int defaultValue);

    /** A text setting. */
    Variable<String> getStringSetting(String key, String defaultValue);
}
