package at.example.sounds;

import at.felixb.fountainizer.plugin.PluginContext;
import at.felixb.fountainizer.plugin.action.Action;
import at.felixb.fountainizer.plugin.action.Key;
import at.felixb.fountainizer.plugin.action.Modifier;
import at.felixb.fountainizer.plugin.action.Place;
import at.felixb.fountainizer.plugin.action.Shortcut;
import at.felixb.fountainizer.plugin.script.ScriptHandle;
import at.felixb.fountainizer.plugin.script.Snapshot;
import at.felixb.fountainizer.plugin.script.TextEdit;

import java.util.List;
import java.util.function.Supplier;

/**
 * The action "Insert sound": a new line with the prefix of sounds after the line of the cursor, and the cursor behind
 * the prefix, ready to describe the sound. On an empty line, the prefix goes into that line.
 * <p>
 * It has a shortcut, stands in the plugin's own menu, in the toolbar and in the editor's context menu. If another
 * action has the shortcut already, the editor says so and the action is there without it.
 */
final class InsertSound {

    private final PluginContext context;
    /** The lines as the settings say now; the prefix may change while the plugin runs. */
    private final Supplier<SoundLines> lines;

    InsertSound(PluginContext context, Supplier<SoundLines> lines) {
        this.context = context;
        this.lines = lines;
    }

    void start(Place menu) {
        context.actions().register(Action.builder("insert-sound")
                .setName(context.messages().getString("action.insert"))
                .setIcon(SoundsPlugin.ICON)
                .setDefaultShortcut(Shortcut.of(Key.G, Modifier.SHORTCUT, Modifier.ALT))
                .showIn(menu, Place.TOOLBAR, Place.EDITOR_CONTEXT_MENU)
                .enabledWhen(action -> action.hasScript())
                .onRun(action -> context.scripts().focused().ifPresent(this::insert))
                .build());
    }

    /**
     * Inserts the prefix into {@code script}. The edit names the version of the text it was computed for: if the
     * user typed in between, the editor refuses it, and nothing happens.
     */
    private void insert(ScriptHandle script) {
        Snapshot snapshot = script.snapshot();
        Insertion insertion = insertion(snapshot.text(), snapshot.cursor(), lines.get().soundPrefix());
        script.edit(snapshot.version(), List.of(TextEdit.insert(insertion.position(), insertion.text())))
                .thenAccept(done -> {
                    if (done) {
                        Snapshot after = script.snapshot();
                        script.select(after.version(), insertion.cursor(), insertion.cursor());
                    }
                });
    }

    /**
     * What to insert where, and where the cursor goes then.
     *
     * @param position where {@code text} goes
     * @param text     what is inserted
     * @param cursor   where the cursor stands afterwards
     */
    record Insertion(int position, String text, int cursor) {
    }

    /** The insertion of a line with {@code prefix} for the cursor at {@code cursor} in {@code text}. */
    static Insertion insertion(String text, int cursor, String prefix) {
        int at = Math.clamp(cursor, 0, text.length());
        int lineStart = text.lastIndexOf('\n', at - 1) + 1;
        int lineEnd = text.indexOf('\n', at);
        if (lineEnd < 0) {
            lineEnd = text.length();
        }
        String inserted = prefix + " ";
        if (text.substring(lineStart, lineEnd).isBlank()) {
            return new Insertion(lineStart, inserted, lineStart + inserted.length());
        }
        return new Insertion(lineEnd, "\n" + inserted, lineEnd + 1 + inserted.length());
    }
}
