package at.felixb.fountainizer.plugin;

import at.felixb.fountainizer.plugin.action.Actions;
import at.felixb.fountainizer.plugin.export.Exports;
import at.felixb.fountainizer.plugin.parsing.Parsing;
import at.felixb.fountainizer.plugin.script.Scripts;
import at.felixb.fountainizer.plugin.settings.PluginSettings;
import at.felixb.fountainizer.plugin.settings.Secrets;
import at.felixb.fountainizer.plugin.ui.Ui;

import java.nio.file.Path;
import java.util.ResourceBundle;
import java.util.concurrent.Executor;

/** Everything a plugin can do in the editor; the editor hands it to {@link Plugin#start}. */
public interface PluginContext {

    /** The plugin's name, version and so on, from {@code META-INF/fountainizer-plugin.properties} in its JAR. */
    PluginInfo info();

    /** Menu entries, toolbar buttons and shortcuts. */
    Actions actions();

    /** What the plugin shows in the windows: menus, panes, views, settings tabs, dialogs, progress, notices. */
    Ui ui();

    /** The open scripts. */
    Scripts scripts();

    /** The editor's parser: parsing text, and parser extensions that add to the Fountain syntax. */
    Parsing parsing();

    /** Formats of the plugin's own in the export dialog, besides PDF and HTML. */
    Exports exports();

    /** The plugin's own settings, saved in the editor's settings file. */
    PluginSettings settings();

    /**
     * The plugin's own folder, {@code ~/.fountainizer/plugin-data/<id>/}, for files it keeps, such as speech models.
     * It stays when the plugin is updated, and goes only when the user removes the plugin with its data.
     * Made when it is first asked for.
     */
    Path dataDirectory();

    /** The plugin's secrets, such as API keys, kept apart from its settings. */
    Secrets secrets();

    /**
     * The plugin's texts in the language the editor uses, from the {@code messages*.properties} files at the top
     * level of the plugin's JAR.
     */
    ResourceBundle messages();

    /**
     * For work that takes long, such as downloads or speech recognition, so that the plugin's own thread stays free
     * for the next call from the editor.
     */
    Executor background();

    /**
     * Runs work on the plugin's own thread, after everything that is already waiting there. Useful for
     * messages that arrive on a thread of a network library: handed over here, they run one after the other with the
     * plugin's events, and the plugin needs no locks.
     */
    Executor pluginThread();

    /**
     * A value of the plugin's own that building blocks can watch, for example the text "connected to 3 people" in
     * the bar under the editor.
     */
    <T> Variable<T> createVariable(T initialValue);
}
