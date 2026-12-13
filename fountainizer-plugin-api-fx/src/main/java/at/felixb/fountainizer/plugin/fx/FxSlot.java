package at.felixb.fountainizer.plugin.fx;

import at.felixb.fountainizer.plugin.Value;
import javafx.scene.Node;

import java.util.function.Consumer;

/**
 * A place in the editor's window for a plugin's own JavaFX interface. The editor makes one for each window the
 * component is shown in, and puts it where the component stands; there it behaves like any other building block.
 * The slot has the stylesheets and the palette of the editor, so JavaFX controls in it look like the editor's own,
 * also after the palette changed.
 * <p>
 * All its methods are called on the JavaFX thread, and code in the slot runs there. The rest of the plugin runs on
 * its own thread: values come in with {@link #bind}, and calls into the plugin API can be made from the slot as from
 * any other thread.
 * <p>
 * An exception from code of the plugin in the slot (while it is built, in a value given to {@link #bind}, or while
 * the slot handles the mouse or the keyboard) replaces only this slot with a note; the editor goes on. If code of
 * the plugin keeps the JavaFX thread busy for more than two seconds, the editor names the plugin and offers to start
 * again without it.
 */
public interface FxSlot {

    /** Shows {@code content} in the slot, in place of what it showed before; null for nothing. */
    void setContent(Node content);

    /**
     * Calls {@code show} on the JavaFX thread with the value of {@code value} now, if it is known, and every time it
     * changes, until the slot is disposed. When the value changes faster than it can be shown, only its newest state
     * is shown.
     */
    <T> void bind(Value<T> value, Consumer<? super T> show);

    /**
     * Runs {@code dispose} on the JavaFX thread when the slot goes away: when its window closes, when the part it
     * stands in is built anew, or when the plugin is switched off. Values given to {@link #bind} are let go of by
     * the editor itself.
     */
    void onDispose(Runnable dispose);
}
