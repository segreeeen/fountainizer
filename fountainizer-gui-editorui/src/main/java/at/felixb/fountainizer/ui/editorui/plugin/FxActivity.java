package at.felixb.fountainizer.ui.editorui.plugin;

import java.util.Optional;

/**
 * What code of a plugin the editor runs on the JavaFX thread right now: the building of a slot, a value shown in it,
 * an event it handles, or an event or message of one of its web pages. The watchdog reads it from its own thread to
 * name the plugin and the place when the JavaFX thread hangs.
 */
final class FxActivity {

    /** What runs. */
    enum Kind {
        /** Code in a slot of the plugin. */
        SLOT,
        /** JavaScript of a web page of the plugin. */
        WEB
    }

    /**
     * Code of a plugin that runs.
     *
     * @param plugin the plugin's id
     * @param name   the plugin's name, for the user
     * @param kind   what runs
     * @param place  where it stands, such as the name of its pane; empty if not known
     */
    record Activity(String plugin, String name, Kind kind, String place) {
    }

    private static volatile Activity current;

    private FxActivity() {
    }

    /** Marks {@code activity} as running; returns what ran before, to give to {@link #leave}. JavaFX thread. */
    static Activity enter(Activity activity) {
        Activity before = current;
        current = activity;
        return before;
    }

    /** Ends what {@link #enter} began. JavaFX thread. */
    static void leave(Activity before) {
        current = before;
    }

    /** What runs now, if code of a plugin runs. Any thread. */
    static Optional<Activity> current() {
        return Optional.ofNullable(current);
    }
}
