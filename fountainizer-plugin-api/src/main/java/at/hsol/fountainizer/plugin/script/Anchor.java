package at.hsol.fountainizer.plugin.script;

/**
 * A place in the text that moves with it (spec 8.3), made with {@link ScriptHandle#createAnchor}: text inserted or
 * removed before it moves it, text inserted exactly at it goes before or behind it as its {@link Gravity} says, and if
 * the text around it is removed, it stays where the removal was. It holds until it is released or the script is
 * closed; then it stays where it was last.
 */
public interface Anchor {

    /** Where it is now, in the text as the editor published it last. From any thread. */
    int position();

    Gravity gravity();

    /** It no longer moves with the text. */
    void release();

    boolean isReleased();
}
