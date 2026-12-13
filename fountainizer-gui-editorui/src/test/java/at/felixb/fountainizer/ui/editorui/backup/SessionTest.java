package at.felixb.fountainizer.ui.editorui.backup;

import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import at.felixb.fountainizer.ui.editorui.backup.Session;
import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import at.felixb.fountainizer.ui.editorui.script.ScriptSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The last session is read back as it was written; what is broken or foreign is left out. */
class SessionTest {

    private static final String FILE_KEY = BackupStore.keyFor(Path.of("/scripts/urteil.fountain"));
    private static final String UNNAMED_KEY = BackupStore.newUnnamedKey();

    @TempDir
    Path directory;

    @Test
    void readBackAsWritten() {
        Session session = new Session(List.of(
                new Session.Window(10, 20, 1400, 800, false, 1, List.of(
                        new Session.Tab(FILE_KEY, Path.of("/scripts/urteil.fountain")),
                        new Session.Tab(UNNAMED_KEY, null),
                        new Session.Tab(BackupStore.keyFor("at.share", "room 42"), null,
                                new ScriptSource.Reference("at.share", "room 42"))),
                        DockLayout.defaults().floating(DockLayout.PREVIEW, new DockLayout.Bounds(50, 60, 600, 800.5))
                                .withSize(DockLayout.Side.BOTTOM, 0.4)),
                new Session.Window(500, 300.5, 900, 700, true, 0, List.of(
                        new Session.Tab(BackupStore.keyFor(Path.of("/b.fountain")), Path.of("/b.fountain"))),
                        DockLayout.defaults().dockedAt(DockLayout.PREVIEW, DockLayout.Side.BOTTOM, 0))));
        Path file = directory.resolve("session.properties");
        session.save(file);
        assertEquals(Optional.of(session), Session.load(file));
        assertEquals(4, session.tabCount());
    }

    @Test
    void aSessionOfAnEarlierVersionHasTheDefaultLayout() throws IOException {
        Path file = Files.writeString(directory.resolve("session.properties"), """
                windows=1
                window.0.tabs=1
                window.0.tab.0.backup=%s
                """.formatted(UNNAMED_KEY));
        assertEquals(DockLayout.defaults(), Session.load(file).orElseThrow().windows().getFirst().layout());
    }

    @Test
    void noSessionWithoutAFile() {
        assertEquals(Optional.empty(), Session.load(directory.resolve("session.properties")));
    }

    @Test
    void brokenFileIsNoSession() throws IOException {
        Path file = Files.writeString(directory.resolve("session.properties"), "windows=two\n");
        assertEquals(Optional.empty(), Session.load(file));
    }

    @Test
    void aScriptTwiceIsRestoredOnce() {
        Session.Tab tab = new Session.Tab(FILE_KEY, Path.of("/scripts/urteil.fountain"));
        Session.Tab other = new Session.Tab(UNNAMED_KEY, null);
        Path file = directory.resolve("session.properties");
        new Session(List.of(new Session.Window(0, 0, 800, 600, false, 0, List.of(tab, other, tab),
                DockLayout.defaults()))).save(file);
        assertEquals(List.of(tab, other), Session.load(file).orElseThrow().windows().get(0).tabs());
    }

    @Test
    void foreignBackupKeysAndEmptyWindowsAreLeftOut() throws IOException {
        Path file = Files.writeString(directory.resolve("session.properties"), """
                windows=2
                window.0.tabs=2
                window.0.selected=1
                window.0.tab.0.backup=../../etc
                window.0.tab.1.backup=%s
                window.1.tabs=1
                window.1.tab.0.backup=../elsewhere
                """.formatted(UNNAMED_KEY));
        Session session = Session.load(file).orElseThrow();
        assertEquals(1, session.windows().size());
        assertEquals(List.of(new Session.Tab(UNNAMED_KEY, null)), session.windows().get(0).tabs());
        assertEquals(0, session.windows().get(0).selected()); // the tab it pointed at is gone
    }
}
