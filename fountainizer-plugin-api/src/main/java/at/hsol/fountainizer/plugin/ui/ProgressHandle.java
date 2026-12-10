package at.hsol.fountainizer.plugin.ui;

import at.hsol.fountainizer.plugin.Registration;

/**
 * Something that takes a while, shown in the bar under the editor (spec 7.7), such as downloading a speech model:
 * its title, a text, and how far it is. Closing it takes it away, when the work is done or has failed. Can be used
 * from any thread.
 */
public interface ProgressHandle extends Registration {

    /** A value for "not known how far", the start. */
    double UNKNOWN = -1;

    /** The text after the title, such as "12 of 80 MB". */
    void setText(String text);

    /** How far it is, from 0 to 1; below 0 if that is not known, then the bar only shows that something goes on. */
    void setDone(double done);

    /** Whether the user has cancelled it; only possible if it was shown with an {@code onCancel}. */
    boolean isCancelled();
}
