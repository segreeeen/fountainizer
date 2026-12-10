package at.hsol.fountainizer.plugin.action;

import at.hsol.fountainizer.plugin.Registration;

/** Adds the plugin's actions to the editor (spec 7.1). */
public interface Actions {

    /**
     * Adds {@code action} to the editor. In the editor's settings the action is called
     * {@code plugin.<plugin-id>.<action-id>}; its shortcut is saved under that name.
     *
     * @throws IllegalArgumentException if the plugin has an action with the same id already
     */
    Registration register(Action action);

    /**
     * Starts one of the editor's own actions for the script in front, as a click in its menu would; for example
     * {@code run(BuiltInAction.BOLD)}. Nothing happens if it cannot be used now, such as saving without a script.
     * It runs a little later, on the editor's thread; this method does not wait for it.
     */
    void run(BuiltInAction action);
}
