package at.example.sounds;

import at.felixb.fountainizer.plugin.Plugin;
import at.felixb.fountainizer.plugin.PluginContext;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.action.Place;
import at.felixb.fountainizer.plugin.ui.Icon;

/**
 * The example plugin "Geräusche" for radio plays. It shows the parts of the plugin API most plugins need:
 * <ul>
 *   <li>lines of its own and a key of the title page ({@link SoundLines}),</li>
 *   <li>a view in the script details ({@link SoundList}),</li>
 *   <li>an action with a shortcut, in a menu of its own and in the toolbar ({@link InsertSound}),</li>
 *   <li>a marker for problems in the script ({@link EmptySounds}),</li>
 *   <li>a tab in the settings ({@link SoundSettings}).</li>
 * </ul>
 * The editor makes the plugin and calls {@link #start} once, on the plugin's own thread. Everything the plugin adds
 * goes away with it, so it has nothing to clean up in {@link #stop}.
 */
public final class SoundsPlugin implements Plugin {

    /**
     * A loudspeaker, drawn on a surface of 16 by 16 like the editor's own symbols: the frame in the color of the
     * lines, the sound waves in the accent color.
     */
    static final Icon ICON = Icon.of(
            Icon.frame("M2.5 6h3l4-3v10l-4-3h-3z"),
            Icon.accent("M11.5 5.5c1.3 1.4 1.3 3.6 0 5"),
            Icon.line("M13 3.5c2.3 2.5 2.3 6.5 0 9"));

    private PluginContext context;
    /** The parser extension with the prefixes of now; replaced when they change. On the plugin's thread. */
    private Registration extension = Registration.NONE;
    /** The lines as the settings say now; read by the action. */
    private volatile SoundLines lines = SoundLines.defaults();

    @Override
    public void start(PluginContext context) {
        this.context = context;
        SoundSettings settings = new SoundSettings(context);
        useLines(settings.lines());
        settings.start(this::useLines);

        context.parsing().addMarker(new EmptySounds(context.messages()));
        new SoundList(context).start();
        Place menu = context.ui().addMenu("sounds", context.messages().getString("menu.sounds"));
        new InsertSound(context, () -> lines).start(menu);
    }

    /**
     * Registers the parser extension for {@code newLines}, in place of the one before. The editor parses every open
     * script again then, so the editor, the list and the marks follow at once.
     */
    private void useLines(SoundLines newLines) {
        lines = newLines;
        extension.close();
        extension = context.parsing().addExtension(newLines.extension(context.parsing()), SoundLines.COLORS);
    }
}
