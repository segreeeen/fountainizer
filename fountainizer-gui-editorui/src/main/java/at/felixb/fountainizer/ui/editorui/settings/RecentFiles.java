package at.felixb.fountainizer.ui.editorui.settings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The files opened or saved last, the newest first, each once. Kept in a text file, one path per line.
 * <p>
 * Not thread-safe: use it on the FX thread; {@link #save()} may run elsewhere with a {@link #copy()}.
 */
public final class RecentFiles {

    static final int MAX = 10;
    private static final System.Logger LOG = System.getLogger(RecentFiles.class.getName());

    private final Path store;
    private final List<Path> paths = new ArrayList<>();

    private RecentFiles(Path store, List<Path> paths) {
        this.store = store;
        this.paths.addAll(paths);
    }

    /** The list kept in {@code store}; an empty one if there is none or it cannot be read. */
    public static RecentFiles load(Path store) {
        List<Path> paths = new ArrayList<>();
        try {
            if (Files.exists(store)) {
                Files.readAllLines(store, StandardCharsets.UTF_8).stream()
                        .filter(line -> !line.isBlank())
                        .limit(MAX)
                        .map(Path::of)
                        .forEach(paths::add);
            }
        } catch (IOException | InvalidPathException e) {
            LOG.log(System.Logger.Level.WARNING, "The recent files could not be read from " + store, e);
        }
        return new RecentFiles(store, paths);
    }

    public List<Path> paths() {
        return List.copyOf(paths);
    }

    /** Puts the file at the top. */
    public void add(Path file) {
        Path normalized = file.toAbsolutePath().normalize();
        paths.remove(normalized);
        paths.add(0, normalized);
        if (paths.size() > MAX) {
            paths.subList(MAX, paths.size()).clear();
        }
    }

    /** Takes a file out, e.g. one that does not exist any more. */
    public void remove(Path file) {
        paths.remove(file.toAbsolutePath().normalize());
    }

    /** A copy to save on another thread. */
    public RecentFiles copy() {
        return new RecentFiles(store, paths);
    }

    public void save() throws IOException {
        Files.createDirectories(store.toAbsolutePath().getParent());
        Files.write(store, paths.stream().map(Path::toString).toList(), StandardCharsets.UTF_8);
    }
}
