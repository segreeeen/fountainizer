package at.felixb.fountainizer.ui.editorui.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The newest file first, each once, at most ten; kept in a file. */
class RecentFilesTest {

    @TempDir
    Path directory;

    private RecentFiles empty() {
        return RecentFiles.load(directory.resolve("recent-files.txt"));
    }

    @Test
    void newestFirstAndEachOnce() {
        RecentFiles recent = empty();
        recent.add(directory.resolve("a.fountain"));
        recent.add(directory.resolve("b.fountain"));
        recent.add(directory.resolve("x/../a.fountain"));
        assertEquals(List.of(directory.resolve("a.fountain"), directory.resolve("b.fountain")), recent.paths());
    }

    @Test
    void atMostTen() {
        RecentFiles recent = empty();
        for (int i = 0; i < 12; i++) {
            recent.add(directory.resolve(i + ".fountain"));
        }
        assertEquals(RecentFiles.MAX, recent.paths().size());
        assertEquals(directory.resolve("11.fountain"), recent.paths().get(0));
    }

    @Test
    void removed() {
        RecentFiles recent = empty();
        recent.add(directory.resolve("a.fountain"));
        recent.remove(directory.resolve("a.fountain"));
        assertEquals(List.of(), recent.paths());
    }

    @Test
    void savedAndLoaded() throws IOException {
        Path store = directory.resolve("home/recent-files.txt"); // the folder is created
        RecentFiles recent = RecentFiles.load(store);
        recent.add(directory.resolve("a.fountain"));
        recent.add(directory.resolve("b.fountain"));
        recent.copy().save();
        assertEquals(recent.paths(), RecentFiles.load(store).paths());
    }

    @Test
    void unreadableStoreGivesAnEmptyList() throws IOException {
        Path store = Files.createDirectories(directory.resolve("a-folder"));
        assertEquals(List.of(), RecentFiles.load(store).paths());
    }
}
