package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.plugin.Registration;

import java.util.concurrent.CompletableFuture;

/**
 * The cursor of another person in the text, such as someone writing in the same script at the same time;
 * made with {@link ScriptHandle#addCursor}. It is shown in the person's color, with a tag with their name, and moves
 * with the text by itself: when the user types, when changes come in from elsewhere, and when the editor scrolls or
 * zooms. What the user types right at it goes behind it. The selection of another person is a marking at anchors.
 * <pre>{@code
 * OtherCursor anna = script.addCursor(version, 120, "Anna", Color.hex("#3a7bd5")).join();
 * anna.move(laterVersion, 140);   // where Anna is now, in the text of the version her client saw
 * anna.close();                   // Anna left
 * }</pre>
 * It is removed when the script is closed.
 */
public interface OtherCursor extends Registration {

    /**
     * Puts it at {@code position} of the text of {@code version}; fails if that version is too old or the position
     * is not in its text, and then it stays where it was.
     */
    CompletableFuture<Void> move(long version, int position);

    /** Where it is now, in the text as the editor published it last. From any thread. */
    int position();

    /** Removes it from the text. Closing it a second time does nothing. */
    @Override
    void close();

    /** Whether it was closed, or the script was. */
    boolean isClosed();
}
