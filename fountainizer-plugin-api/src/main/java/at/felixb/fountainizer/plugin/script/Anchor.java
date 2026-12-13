package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.plugin.Registration;

/**
 * A place in the text that moves with it, made with {@link ScriptHandle#createAnchor}: text inserted or
 * removed before it moves it, text inserted exactly at it goes before or behind it as its {@link Gravity} says, and if
 * the text around it is removed, it stays where the removal was. It holds until it is closed or the script is
 * closed; then it stays where it was last.
 */
public interface Anchor extends Registration {

    /** Where it is now, in the text as the editor published it last. From any thread. */
    int position();

    /** Which side text inserted exactly at it goes to. */
    Gravity gravity();

    /** It no longer moves with the text. Closing it a second time does nothing. */
    @Override
    void close();

    /** Whether it was closed, or the script was. */
    boolean isClosed();
}
