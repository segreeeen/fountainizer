package at.hsol.fountainizer.plugin;

/**
 * A plugin (spec 6.1). Exactly one class in the plugin's JAR implements this interface; {@code module-info.java}
 * names it with {@code provides ... with ...}, which is how the editor finds it.
 */
public interface Plugin {

    /**
     * Called once when the editor starts, on the plugin's own thread (spec 6.2). Here the plugin adds its menus,
     * views and so on.
     */
    void start(PluginContext context);

    /** Called when the editor closes. Here the plugin lets go of what it holds: the microphone, connections, ... */
    default void stop() {
    }
}
