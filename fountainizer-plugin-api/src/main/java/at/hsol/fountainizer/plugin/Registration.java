package at.hsol.fountainizer.plugin;

/**
 * Something a plugin has added to the editor, such as a listener or a menu entry. {@link #close()} removes it again
 * (spec 6.1); closing it a second time does nothing. Things that are never closed stay until the editor closes.
 */
@FunctionalInterface
public interface Registration extends AutoCloseable {

    /** Nothing; closing it does nothing. Useful as the start value of a field. */
    Registration NONE = () -> { };

    @Override
    void close();
}
