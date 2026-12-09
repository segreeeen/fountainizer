package at.hsol.fountainizer.ui.editorui.details;

import at.hsol.fountainizer.ui.editorui.common.Symbols;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Which entries of a list of the script details are open, by a key of each ({@code K}): an open entry shows more
 * below it (the speakers of a scene, the fields of a character; spec, 4.28, 4.35). The arrow before an entry
 * shows it, and a click on the arrow opens or closes the entry without going to it.
 */
final class OpenEntries<K> {

    private final Set<K> open = new HashSet<>();
    private final Runnable changed;

    /** {@code changed} shows the entries again after a click on an arrow. */
    OpenEntries(Runnable changed) {
        this.changed = changed;
    }

    boolean isOpen(K key) {
        return open.contains(key);
    }

    void open(K key) {
        open.add(key);
    }

    /** Closes the entry; gives whether it was open. */
    boolean close(K key) {
        return open.remove(key);
    }

    /** Another script: all its entries are closed. */
    void closeAll() {
        open.clear();
    }

    /** The entry keeps being open under its new key (a renamed character). */
    void rename(K oldKey, K newKey) {
        if (close(oldKey)) {
            open(newKey);
        }
    }

    private void toggle(K key) {
        if (!close(key)) {
            open(key);
        }
    }

    /**
     * The arrow for the entries of a list cell, with {@code styleClass}. {@code shown} gives the key of the entry the
     * cell shows; none while it shows nothing.
     */
    Label arrow(String styleClass, Supplier<Optional<K>> shown) {
        Label arrow = new Label();
        arrow.getStyleClass().add(styleClass);
        arrow.setMinWidth(Label.USE_PREF_SIZE);
        arrow.setOnMouseClicked(event -> { // opens or closes the entry; does not go there
            if (event.getButton() == MouseButton.PRIMARY) {
                shown.get().ifPresent(key -> {
                    toggle(key);
                    changed.run();
                });
            }
            event.consume();
        });
        return arrow;
    }

    /** Shows on {@code arrow} whether the entry of {@code key} is open. */
    void show(Label arrow, K key) {
        arrow.setText(Symbols.arrow(isOpen(key)));
    }
}
