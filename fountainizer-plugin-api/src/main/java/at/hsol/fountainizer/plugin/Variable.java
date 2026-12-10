package at.hsol.fountainizer.plugin;

import at.hsol.fountainizer.plugin.internal.VariableImpl;

/**
 * A {@link Value} the plugin can change (spec 6.4). Make one with {@link PluginContext#createVariable}; settings
 * are variables too, which the editor also saves ({@code PluginSettings}). A variable is the same in every window.
 *
 * @param <T> the type of the value
 */
public sealed interface Variable<T> extends Value<T> permits VariableImpl {

    /** Changes the value. Can be called from any thread; everything that watches the value follows. */
    void set(T value);
}
