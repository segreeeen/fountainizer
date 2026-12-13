package at.felixb.fountainizer.plugin.script;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Where a script comes from that is not a file, such as a script shared over a network; opened with
 * {@link Scripts#open}. The editor shows it in a tab of its own with the source's title and mark, keeps backups of it
 * like of any script, and asks the source when the user saves it.
 */
public interface DocumentSource {

    /**
     * Tells this script apart from the plugin's other sources, also after the editor starts again, such as the id of
     * a shared session. The editor keeps the backups under it and gives it to the plugin's {@link SourceRestorer}
     * when it restores the last session.
     */
    String key();

    /** The title in the tab. */
    String title();

    /** The text the script starts with. */
    String text();

    /** What the tab shows besides the title, if anything. */
    default Optional<TabMark> mark() {
        return Optional.empty();
    }

    /**
     * The user saves the script (Ctrl+S). Called on the plugin's thread; the answer may come later.
     *
     * @param text the text of the script as it is now
     * @return {@link SaveResult#DONE} if the source has it now, so it counts as saved; {@link SaveResult#SAVE_AS} to
     *         let the editor ask for a file, which gets an independent copy of the text
     */
    CompletableFuture<SaveResult> save(String text);
}
