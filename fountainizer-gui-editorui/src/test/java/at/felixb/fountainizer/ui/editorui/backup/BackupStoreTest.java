package at.felixb.fountainizer.ui.editorui.backup;

import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Newest backup and kept versions per script, found again by the file; old ones are deleted. */
class BackupStoreTest {

    private static final Instant NOW = Instant.parse("2026-12-07T14:30:05.120Z");

    @TempDir
    Path backups;

    private BackupStore store() {
        return new BackupStore(backups);
    }

    @Test
    void sameFileSameKey() {
        assertEquals(BackupStore.keyFor(Path.of("/a/b.fountain")), BackupStore.keyFor(Path.of("/a/x/../b.fountain")));
        assertNotEquals(BackupStore.keyFor(Path.of("/a/b.fountain")), BackupStore.keyFor(Path.of("/a/c.fountain")));
        assertNotEquals(BackupStore.newUnnamedKey(), BackupStore.newUnnamedKey());
    }

    @Test
    void onlyOurKeysAreKeys() {
        assertTrue(BackupStore.isKey(BackupStore.keyFor(Path.of("/a/b.fountain"))));
        assertTrue(BackupStore.isKey(BackupStore.newUnnamedKey()));
        assertTrue(BackupStore.isKey(BackupStore.keyFor("at.share", "room/../42")));
        assertEquals(BackupStore.keyFor("at.share", "42"), BackupStore.keyFor("at.share", "42"));
        assertNotEquals(BackupStore.keyFor("at.share", "42"), BackupStore.keyFor("at.other", "42"));
        assertFalse(BackupStore.isKey("../../etc"));
        assertFalse(BackupStore.isKey("f-123"));
    }

    @Test
    void aRestoredFileShowsTheNewerBackup() throws IOException {
        BackupStore store = store();
        store.writeCurrent("f-1", "file text\nunsaved", null);
        Files.setLastModifiedTime(backups.resolve("f-1/current.fountain"), FileTime.from(NOW));
        assertEquals("file text\nunsaved", store.textToRestore("f-1", "file text", NOW.minusSeconds(60)));
        assertEquals("file text", store.textToRestore("f-1", "file text", NOW.plusSeconds(60)));
        assertEquals("file text", store.textToRestore("f-2", "file text", NOW)); // no backup
        assertEquals(1, store.versions("f-1").size()); // kept as a version, only once
    }

    @Test
    void newestBackupIsOverwritten() {
        BackupStore store = store();
        store.writeCurrent("u-1", "first", null);
        store.writeCurrent("u-1", "second", null);
        assertEquals(Optional.of("second"), store.current("u-1"));
        assertEquals(Optional.empty(), store.current("u-2"));
    }

    @Test
    void versionsNewestFirst() {
        BackupStore store = store();
        store.keepVersion("u-1", "old", NOW.minusSeconds(60), BackupStore.Kind.EDITS);
        store.keepVersion("u-1", "new", NOW, BackupStore.Kind.EDITS);
        List<BackupStore.Version> versions = store.versions("u-1");
        assertEquals(List.of(NOW, NOW.minusSeconds(60)), versions.stream().map(BackupStore.Version::time).toList());
        assertEquals("new", store.read(versions.get(0)));
    }

    @Test
    void theKindIsKept() {
        BackupStore store = store();
        store.keepVersion("f-1", "as opened", NOW.minusMillis(2), BackupStore.Kind.OPENED);
        store.keepVersion("f-1", "never saved", NOW.minusMillis(1), BackupStore.Kind.UNSAVED);
        store.keepVersion("f-1", "edited", NOW, BackupStore.Kind.EDITS);
        List<BackupStore.Version> versions = store.versions("f-1");
        assertEquals(List.of(BackupStore.Kind.EDITS, BackupStore.Kind.UNSAVED, BackupStore.Kind.OPENED),
                versions.stream().map(BackupStore.Version::kind).toList());
        assertEquals("as opened", store.read(versions.get(2)));
    }

    @Test
    void unsavedChangesFromAnEarlierSessionAreKept() throws IOException {
        BackupStore store = store();
        store.writeCurrent("f-1", "file text\naha", null);
        Instant typed = Instant.parse("2026-12-07T12:15:53Z");
        Files.setLastModifiedTime(backups.resolve("f-1/current.fountain"), FileTime.from(typed));

        Optional<BackupStore.UnsavedChanges> unsaved = store.keepUnsavedChanges("f-1", "file text");

        List<BackupStore.Version> versions = store.versions("f-1");
        assertEquals(List.of(new BackupStore.Version(typed, BackupStore.Kind.UNSAVED, versions.get(0).file())),
                versions);
        assertEquals(Optional.of(new BackupStore.UnsavedChanges(typed, "file text\naha")), unsaved);
        assertEquals("file text\naha", store.read(versions.get(0)));
    }

    @Test
    void unsavedChangesAreAsNewAsTheBackupEvenIfTheTextWasKeptBefore() throws IOException {
        BackupStore store = store();
        store.keepVersion("f-1", "file text\naha", NOW.minusSeconds(3600), BackupStore.Kind.EDITS);
        store.writeCurrent("f-1", "file text\naha", null); // typed the same again, after the file was saved
        Files.setLastModifiedTime(backups.resolve("f-1/current.fountain"), FileTime.from(NOW));

        assertEquals(NOW, store.keepUnsavedChanges("f-1", "file text").orElseThrow().lastEdited());
        assertEquals("file text\naha", store.textToRestore("f-1", "file text", NOW.minusSeconds(60)));
    }

    @Test
    void unsavedScriptsAreThoseWithChangesInNoFile() throws IOException {
        BackupStore store = store();
        Path saved = Files.writeString(backups.resolveSibling("saved.fountain"), "in the file");
        Path changed = Files.writeString(backups.resolveSibling("changed.fountain"), "in the file");
        Path gone = backups.resolveSibling("gone.fountain");
        store.writeCurrent(BackupStore.keyFor(saved), "in the file", saved);
        store.writeCurrent(BackupStore.keyFor(changed), "in the file, and more", changed);
        store.writeCurrent(BackupStore.keyFor(gone), "its file was deleted", gone);
        store.writeCurrent("u-00000000-0000-0000-0000-000000000001", "never saved", null);
        store.writeCurrent("u-00000000-0000-0000-0000-000000000002", "  \n", null); // nothing typed
        store.writeCurrent("u-00000000-0000-0000-0000-000000000003", "open now", null);

        List<BackupStore.UnsavedScript> unsaved =
                store.unsavedScripts(List.of("u-00000000-0000-0000-0000-000000000003"));

        assertEquals(List.of("in the file, and more", "its file was deleted", "never saved"),
                unsaved.stream().map(BackupStore.UnsavedScript::text).sorted().toList());
        assertTrue(unsaved.stream().anyMatch(script -> changed.equals(script.file())));
    }

    @Test
    void discardingAScriptWithoutFileDeletesItsBackups() {
        BackupStore store = store();
        String key = "u-00000000-0000-0000-0000-000000000001";
        store.writeCurrent(key, "never saved", null);
        store.discard(store.unsavedScripts(List.of()).getFirst());
        assertFalse(Files.exists(backups.resolve(key)));
    }

    @Test
    void discardingChangesToAFileKeepsThemAsAVersion() throws IOException {
        BackupStore store = store();
        Path file = Files.writeString(backups.resolveSibling("script.fountain"), "in the file");
        String key = BackupStore.keyFor(file);
        store.writeCurrent(key, "in the file, and more", file);

        store.discard(store.unsavedScripts(List.of()).getFirst());

        assertEquals(List.of(), store.unsavedScripts(List.of()));
        assertEquals(List.of(BackupStore.Kind.UNSAVED),
                store.versions(key).stream().map(BackupStore.Version::kind).toList());
    }

    @Test
    void theSameTextIsKeptOnce() {
        BackupStore store = store();
        BackupStore.Version first = store.keepVersion("f-1", "as opened", NOW, BackupStore.Kind.OPENED);
        BackupStore.Version again = store.keepVersion("f-1", "as opened", NOW.plusSeconds(60), BackupStore.Kind.OPENED);
        store.keepVersion("f-1", "as opened, longer", NOW.plusSeconds(120), BackupStore.Kind.EDITS);
        assertEquals(first, again);
        assertEquals(2, store.versions("f-1").size());
    }

    @Test
    void nothingKeptWhenTheBackupIsTheFile() {
        BackupStore store = store();
        store.writeCurrent("f-1", "file text", null);
        assertEquals(Optional.empty(), store.keepUnsavedChanges("f-1", "file text"));
        assertEquals(Optional.empty(), store.keepUnsavedChanges("f-2", "no backup at all"));
        assertEquals(List.of(), store.versions("f-1"));
        assertEquals(List.of(), store.versions("f-2"));
    }

    @Test
    void otherFilesAreNotVersions() throws IOException {
        BackupStore store = store();
        store.keepVersion("u-1", "text", NOW, BackupStore.Kind.EDITS);
        Files.writeString(backups.resolve("u-1/versions/notes.txt"), "mine");
        assertEquals(1, store.versions("u-1").size());
    }

    @Test
    void movedToTheFolderOfTheFileWhenSaved() {
        BackupStore store = store();
        Path file = backups.resolve("script.fountain");
        String fileKey = BackupStore.keyFor(file);
        store.keepVersion(fileKey, "from an earlier session", NOW.minusSeconds(3600), BackupStore.Kind.EDITS);
        store.keepVersion("u-1", "unnamed version", NOW, BackupStore.Kind.EDITS);
        store.writeCurrent("u-1", "unnamed current", null);

        store.move("u-1", fileKey, file);

        assertEquals(Optional.of("unnamed current"), store.current(fileKey));
        assertEquals(2, store.versions(fileKey).size());
        assertFalse(Files.exists(backups.resolve("u-1")));
    }

    @Test
    void oldVersionsAndForgottenScriptsAreDeleted() throws IOException {
        BackupStore store = store();
        Instant limit = NOW.minus(Duration.ofDays(30));
        String kept = BackupStore.newUnnamedKey();
        String forgotten = BackupStore.newUnnamedKey();
        String open = BackupStore.newUnnamedKey();
        store.keepVersion(kept, "old", limit.minusSeconds(1), BackupStore.Kind.EDITS);
        store.keepVersion(kept, "new", limit.plusSeconds(1), BackupStore.Kind.EDITS);
        store.writeCurrent(forgotten, "nobody touched me", null);
        Files.setLastModifiedTime(backups.resolve(forgotten + "/current.fountain"),
                FileTime.from(limit.minusSeconds(1)));
        store.writeCurrent(open, "old but open", null);
        Files.setLastModifiedTime(backups.resolve(open + "/current.fountain"), FileTime.from(limit.minusSeconds(1)));

        store.deleteOlderThan(limit, List.of(open));

        assertEquals(List.of(limit.plusSeconds(1)),
                store.versions(kept).stream().map(BackupStore.Version::time).toList());
        assertFalse(Files.exists(backups.resolve(forgotten)));
        assertTrue(Files.exists(backups.resolve(open + "/current.fountain")));
    }

    @Test
    void allBackupsMoveToAnotherFolder() throws IOException {
        BackupStore store = store();
        String unnamed = BackupStore.newUnnamedKey();
        store.writeCurrent(unnamed, "never saved", null);
        store.keepVersion(unnamed, "a version", NOW, BackupStore.Kind.EDITS);
        Files.createDirectories(backups.resolve("Photos"));
        Path elsewhere = backups.resolveSibling("elsewhere");

        BackupStore.moveAll(backups, elsewhere);

        BackupStore moved = new BackupStore(elsewhere);
        assertEquals(Optional.of("never saved"), moved.current(unnamed));
        assertEquals(1, moved.versions(unnamed).size());
        assertFalse(Files.exists(backups.resolve(unnamed)));
        assertTrue(Files.exists(backups.resolve("Photos"))); // not ours: stays
    }

    @Test
    void movingMergesWithBackupsAlreadyThere() throws IOException {
        String key = BackupStore.newUnnamedKey();
        Path elsewhere = backups.resolveSibling("elsewhere");
        BackupStore there = new BackupStore(elsewhere);
        there.writeCurrent(key, "older", null);
        there.keepVersion(key, "version there", NOW.minusSeconds(60), BackupStore.Kind.EDITS);
        Files.setLastModifiedTime(elsewhere.resolve(key + "/current.fountain"), FileTime.from(NOW.minusSeconds(60)));
        store().writeCurrent(key, "newer", null);
        store().keepVersion(key, "version here", NOW, BackupStore.Kind.EDITS);

        BackupStore.moveAll(backups, elsewhere);

        assertEquals(Optional.of("newer"), there.current(key));
        assertEquals(2, there.versions(key).size());
        assertFalse(Files.exists(backups)); // nothing left in it
    }

    @Test
    void foldersThatAreNotBackupsAreNeverDeleted() throws IOException {
        Path photos = Files.createDirectories(backups.resolve("Photos"));
        Path oldVersions = Files.createDirectories(backups.resolve("u-1/versions"));
        store().deleteOlderThan(NOW, List.of());
        assertTrue(Files.exists(photos));
        assertTrue(Files.exists(oldVersions));
    }
}
