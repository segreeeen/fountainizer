package at.felixb.fountainizer.ui.editorui.extension;

import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The entries of one extendable place, such as a menu, in blocks by their {@link Origin}. The editor's own block
 * comes first. After it come the blocks of the plugins, in the order in which each plugin added its first entry.
 * Within a block the entries keep the order in which they were added.
 * <p>
 * Whoever shows the place learns of every change, so that they can show it again: the owner of the register
 * through the callback it gives, others through {@link #revisionProperty()}. A register is used on the JavaFX thread
 * only.
 *
 * @param <T> what the entries are
 */
public final class Register<T> {

    /** One entry. Removed by identity, so that two equal entries can be told apart. */
    private record Entry<T>(Origin origin, T item) {
    }

    private final List<Entry<T>> entries = new ArrayList<>();
    private final Runnable changed;
    /** Counts the changes. */
    private final ReadOnlyIntegerWrapper revision = new ReadOnlyIntegerWrapper();

    /** @param changed is called after every change */
    public Register(Runnable changed) {
        Objects.requireNonNull(changed);
        this.changed = () -> {
            revision.set(revision.get() + 1);
            changed.run();
        };
    }

    /** Changes whenever an entry is added or taken away. */
    public ReadOnlyIntegerProperty revisionProperty() {
        return revision.getReadOnlyProperty();
    }

    /** Adds {@code item} at the end of the block of {@code origin}. */
    public Registration add(Origin origin, T item) {
        Entry<T> entry = new Entry<>(Objects.requireNonNull(origin), Objects.requireNonNull(item));
        entries.add(insertionIndex(origin), entry);
        changed.run();
        return () -> {
            if (entries.removeIf(existing -> existing == entry)) {
                changed.run();
            }
        };
    }

    /**
     * Where a new entry of {@code origin} goes: after the last entry of its block. An origin without a block yet
     * starts a new one: the editor at the start, a plugin at the end.
     */
    private int insertionIndex(Origin origin) {
        for (int index = entries.size() - 1; index >= 0; index--) {
            if (entries.get(index).origin().equals(origin)) {
                return index + 1;
            }
        }
        return origin.isEditor() ? 0 : entries.size();
    }

    /** All entries, block by block. */
    public List<T> items() {
        return entries.stream().map(Entry::item).toList();
    }

    /** The entries in their blocks, the editor's first; an origin without entries has no block. */
    public List<List<T>> blocks() {
        List<List<T>> blocks = new ArrayList<>();
        Origin current = null;
        for (Entry<T> entry : entries) {
            if (!entry.origin().equals(current)) {
                blocks.add(new ArrayList<>());
                current = entry.origin();
            }
            blocks.getLast().add(entry.item());
        }
        return blocks.stream().map(List::copyOf).toList();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }
}
