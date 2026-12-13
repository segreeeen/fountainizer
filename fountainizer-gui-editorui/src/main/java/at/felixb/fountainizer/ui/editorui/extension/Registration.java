package at.felixb.fountainizer.ui.editorui.extension;

/**
 * Something that was added to an extendable place. Closing it takes it away again; closing it a second time does
 * nothing.
 */
@FunctionalInterface
public interface Registration extends AutoCloseable {

    @Override
    void close();
}
