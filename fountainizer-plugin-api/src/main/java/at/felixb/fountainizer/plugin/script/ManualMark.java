package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.plugin.Registration;

/**
 * A mark set by hand with {@link ScriptHandle#addMark}, such as the selection of another person. It moves with the
 * text: text inserted or removed before it moves it, text inserted exactly at its start or its end stays outside it,
 * and if all of its text is removed it is no longer shown. It stays until it is closed or the script is closed.
 */
public interface ManualMark extends Registration {

    /** Where it starts now, in the text as the editor published it last. From any thread. */
    int from();

    /** Where it ends now, in the text as the editor published it last. From any thread. */
    int to();

    /** Takes it away from the text. Closing it a second time does nothing. */
    @Override
    void close();

    /** Whether it was closed, or the script was. */
    boolean isClosed();
}
