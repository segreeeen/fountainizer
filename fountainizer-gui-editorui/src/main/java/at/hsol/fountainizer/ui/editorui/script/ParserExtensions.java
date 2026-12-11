package at.hsol.fountainizer.ui.editorui.script;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtension;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtensionException;
import at.hsol.fountainizer.parser.FountainParserFactory;
import at.hsol.fountainizer.ui.editorui.extension.Registration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The parser extensions that are active in the editor: one set for the whole application, which plugins add to.
 * Every parser that {@link Parsers} makes uses them, in the order of their ids.
 * <p>
 * The set may be read and changed on any thread. Each change replaces the list as a whole, so a parse sees one state
 * from start to end. An extension that throws while parsing is taken away, whoever added it is told, and the text is
 * parsed again without it: a broken extension must not leave a script without highlighting on every key.
 */
public final class ParserExtensions {

    private static final ParserExtensions SHARED = new ParserExtensions();

    /** An active extension, and who is told when it fails. */
    private record Entry(ParserExtension extension, Consumer<ParserExtensionException> failed) {
    }

    /** Sorted by the ids of the extensions. Replaced as a whole, under the lock of this object. */
    private volatile List<Entry> active = List.of();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    ParserExtensions() {
    }

    /** The set of the editor. */
    public static ParserExtensions shared() {
        return SHARED;
    }

    /**
     * Adds {@code extension}; the open scripts are parsed again.
     *
     * @param failed told, on the thread that parsed, when the extension throws while parsing; it is taken away then
     * @return takes the extension away again
     * @throws IllegalArgumentException if an extension with the same id is active
     */
    public Registration add(ParserExtension extension, Consumer<ParserExtensionException> failed) {
        Entry entry = new Entry(extension, failed);
        synchronized (this) {
            if (find(extension.id(), active).isPresent()) {
                throw new IllegalArgumentException("There is already a parser extension " + extension.id());
            }
            List<Entry> changed = new ArrayList<>(active);
            changed.add(entry);
            changed.sort(Comparator.comparing(added -> added.extension().id()));
            active = List.copyOf(changed);
        }
        changed();
        return () -> remove(entry);
    }

    /** The active extensions, in the order of their ids. */
    public List<ParserExtension> active() {
        return active.stream().map(Entry::extension).toList();
    }

    /**
     * {@code listener} is called after every change of the set, on the thread that made it; that may be any thread,
     * also the one that parses, when an extension failed.
     */
    public Registration onChange(Runnable listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /**
     * {@code text} parsed with {@code options} and the active extensions. If one of them throws, it is taken away,
     * whoever added it is told, and the text is parsed again without it.
     */
    public ParserResult parse(Options options, String text) {
        while (true) {
            List<Entry> entries = active;
            try {
                return FountainParserFactory.create(options, entries.stream().map(Entry::extension).toList())
                        .parse(text);
            } catch (ParserExtensionException e) {
                Entry failed = find(e.extensionId(), entries).orElseThrow(() -> e);
                if (remove(failed)) {
                    failed.failed().accept(e);
                }
                // else another parse took it away already; the next round runs without it all the same
            }
        }
    }

    /** Takes {@code entry} away; whether it was still active. */
    private boolean remove(Entry entry) {
        synchronized (this) {
            List<Entry> changed = new ArrayList<>(active);
            if (!changed.removeIf(added -> added == entry)) {
                return false;
            }
            active = List.copyOf(changed);
        }
        changed();
        return true;
    }

    private static Optional<Entry> find(String id, List<Entry> entries) {
        return entries.stream().filter(entry -> entry.extension().id().equals(id)).findFirst();
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }
}
