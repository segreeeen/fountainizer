package at.felixb.fountainizer.ui.editorui.backup;

import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import at.felixb.fountainizer.ui.editorui.backup.Session;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.ScriptFiles;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.settings.EditorSettings;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.util.Duration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Backs up every open script, so nothing gets lost:
 * <ul>
 *   <li>every 5 seconds the text of each script that changed goes to its newest backup;</li>
 *   <li>after {@link EditorSettings#editsPerVersion()} edits the backup is also kept as a version; for a file, the
 *   text it had when it was opened is kept as a version too, with its first backup;</li>
 *   <li>with autosave the file itself is saved at the same time;</li>
 *   <li>at the start versions and backups older than {@link EditorSettings#keepVersions()} are deleted, unless
 *   they are kept for ever.</li>
 * </ul>
 * The text is taken on the FX thread; files are written in the background, one after the other.
 */
public final class Backups {

    private static final System.Logger LOG = System.getLogger(Backups.class.getName());
    private static final Duration INTERVAL = Duration.seconds(5);
    /** How long closing the application waits for the last backups. */
    private static final long CLOSE_TIMEOUT_SECONDS = 10;

    private EditorSettings settings;
    /** Used on the writer thread only, so it can be replaced there when the backups move. */
    private BackupStore store;
    private final Supplier<List<ScriptDocument>> documents;
    private final Timeline timer = new Timeline(new KeyFrame(INTERVAL, event -> backUpChanged()));
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "backups");
        thread.setDaemon(true); // close() waits for it
        return thread;
    });
    /** Scripts whose text as opened is kept as a version already (in this session). */
    private final Set<String> openedTextKept = new HashSet<>();
    /** Only the first failure is shown; the others are logged. */
    private boolean failureShown;

    /**
     * @param documents the open scripts
     */
    public Backups(EditorSettings settings, Supplier<List<ScriptDocument>> documents) {
        this.settings = settings;
        this.store = new BackupStore(settings.backupDirectory());
        this.documents = documents;
        timer.setCycleCount(Animation.INDEFINITE);
    }

    /** Deletes what is too old and backs up from now on. */
    public void start() {
        if (settings.keepVersions() != null) {
            Instant limit = Instant.now().minus(settings.keepVersions());
            List<String> open = documents.get().stream().map(ScriptDocument::backupKey).toList();
            run("Cleaning up old backups", () -> store.deleteOlderThan(limit, open));
        }
        timer.play();
    }

    /**
     * A file was opened: changes from an earlier session that were never saved are kept as a version before the
     * first backup overwrites them. If they are newer than the file, {@code newerChanges} gets them, to offer
     * loading them.
     */
    public void opened(ScriptDocument document, Consumer<BackupStore.UnsavedChanges> newerChanges) {
        String key = document.backupKey();
        String fileText = document.savedText();
        Path file = document.file().orElseThrow();
        supply("Keeping unsaved changes of " + file, () -> store.keepUnsavedChanges(key, fileText)
                        .filter(unsaved -> unsaved.lastEdited().isAfter(lastModified(file))),
                newer -> newer.ifPresent(newerChanges));
    }

    private static Instant lastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toInstant();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * A tab of the last session, read again.
     *
     * @param fileText the text of its file; null if it has none or the file cannot be read
     * @param text     what to show: the newest backup or the file, whichever is newer; null if there is neither
     */
    public record RestoredTab(String fileText, String text) {
    }

    /** Reads a tab of the last session in the background; {@code result} gets it on the FX thread. */
    public void restore(Session.Tab tab, Consumer<RestoredTab> result) {
        supply("Restoring " + tab, () -> restoredTab(tab), result);
    }

    private RestoredTab restoredTab(Session.Tab tab) {
        return Optional.ofNullable(tab.file()).flatMap(Backups::fileText)
                .map(fileText -> new RestoredTab(fileText,
                        store.textToRestore(tab.backupKey(), fileText, lastModified(tab.file()))))
                .orElseGet(() -> new RestoredTab(null, store.current(tab.backupKey()).orElse(null)));
    }

    /** The text of a script's file; none if it cannot be read (it may be gone): its backup is shown then. */
    private static Optional<String> fileText(Path file) {
        try {
            return Optional.of(ScriptFiles.read(file));
        } catch (UncheckedIOException e) {
            LOG.log(System.Logger.Level.WARNING, "Cannot read " + file + ", its backup is shown", e);
            return Optional.empty();
        }
    }

    /** Opens an unsaved script again: its text is the newest backup, its file is read too if it has one. */
    public void reopen(BackupStore.UnsavedScript script, Consumer<RestoredTab> result) {
        supply("Reopening " + script.key(), () -> new RestoredTab(
                Optional.ofNullable(script.file()).flatMap(Backups::fileText).orElse(null), script.text()), result);
    }

    /** The scripts with changes in no file, except the open ones; {@code result} gets them on the FX thread. */
    void unsavedScripts(Consumer<List<BackupStore.UnsavedScript>> result) {
        List<String> open = documents.get().stream().map(ScriptDocument::backupKey).toList();
        supply("Finding unsaved scripts", () -> store.unsavedScripts(open), result);
    }

    /** Puts unsaved changes aside ({@link BackupStore#discard}); then {@code done} runs on the FX thread. */
    void discard(BackupStore.UnsavedScript script, Runnable done) {
        supply("Discarding " + script.key(), () -> {
            store.discard(script);
            return script;
        }, discarded -> done.run());
    }

    /**
     * Uses changed settings from now on. A new backup folder gets the backups of the old one first; the returned
     * future fails if that does not work, and the old folder stays in use.
     */
    public CompletableFuture<Void> changeSettings(EditorSettings changed) {
        Path from = settings.backupDirectory();
        Path to = changed.backupDirectory();
        settings = changed;
        if (from.equals(to)) {
            return CompletableFuture.completedFuture(null);
        }
        return run("Moving the backups to " + to, () -> {
            BackupStore.moveAll(from, to);
            store = new BackupStore(to);
        });
    }

    /** Backs up a script right away if it changed, e.g. before it is closed. */
    public void backUpNow(ScriptDocument document) {
        if (document.editsSinceBackup() > 0) {
            backUp(document);
        }
    }

    /** A script was saved under a file for the first time or under another name: its backups move along. */
    public void moved(String fromKey, String toKey, Path file) {
        run("Moving backups to " + file, () -> store.move(fromKey, toKey, file));
    }

    /** The kept versions of a script, newest first; in the background, {@code result} gets them on the FX thread. */
    void versions(ScriptDocument document, Consumer<List<BackupStore.Version>> result) {
        String key = document.backupKey();
        supply("Reading the versions", () -> store.versions(key), result);
    }

    /** The text of a version; in the background, {@code result} gets it on the FX thread. */
    void read(BackupStore.Version version, Consumer<String> result) {
        supply("Reading a version", () -> store.read(version), result);
    }

    /** Runs {@code task} in the background, after the backups before it; {@code result} gets its result. */
    private <T> void supply(String what, Supplier<T> task, Consumer<T> result) {
        CompletableFuture.supplyAsync(task, writer)
                .whenCompleteAsync((value, error) -> {
                    if (error != null) {
                        failed(what, error);
                    } else {
                        result.accept(value);
                    }
                }, Platform::runLater);
    }

    /**
     * A script's text to back up while the JavaFX thread hangs.
     *
     * @param key  the script's backup key
     * @param text its text as the editor published it last
     * @param file its file, if it has one
     */
    public record Emergency(String key, String text, Path file) {
    }

    /**
     * Writes {@code scripts} as their current backups and waits until they are written, at most a few seconds; for
     * when the JavaFX thread hangs and the editor starts again. Any thread but the JavaFX thread.
     */
    public void writeNow(List<Emergency> scripts) {
        try {
            CompletableFuture.runAsync(() -> scripts.forEach(script -> store.writeCurrent(script.key(), script.text(),
                    script.file())), writer).get(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            LOG.log(System.Logger.Level.ERROR, "The backups could not be written before the restart", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Backs up what changed and waits until everything is written; the application is closing. */
    public void close() {
        timer.stop();
        documents.get().forEach(this::backUpNow);
        writer.shutdown();
        try {
            if (!writer.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                LOG.log(System.Logger.Level.WARNING, "The last backups were not written in time");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void backUpChanged() {
        documents.get().stream().filter(document -> document.editsSinceBackup() > 0).forEach(this::backUp);
    }

    private void backUp(ScriptDocument document) {
        String key = document.backupKey();
        String text = document.text();
        Optional<Path> file = document.file();
        boolean keepVersion = document.editsSinceVersion() >= settings.editsPerVersion();
        Optional<String> openedText = file.isPresent() && openedTextKept.add(key)
                ? Optional.of(document.savedText()) : Optional.empty();
        document.backedUp(keepVersion);
        Instant now = Instant.now();

        run("Backing up " + key, () -> {
            openedText.ifPresent(opened -> store.keepVersion(key, opened, now.minusMillis(1), BackupStore.Kind.OPENED));
            store.writeCurrent(key, text, file.orElse(null));
            if (keepVersion) {
                store.keepVersion(key, text, now, BackupStore.Kind.EDITS);
            }
        });
        file.filter(path -> settings.autosave() && !text.equals(document.savedText()))
                .ifPresent(path -> run("Saving " + path, () -> ScriptFiles.write(path, text))
                        .thenRunAsync(() -> document.saved(path, text), Platform::runLater));
    }

    private CompletableFuture<Void> run(String what, Runnable task) {
        CompletableFuture<Void> done = CompletableFuture.runAsync(task, writer);
        done.exceptionally(error -> {
            Platform.runLater(() -> failed(what, error));
            return null;
        });
        return done;
    }

    private void failed(String what, Throwable error) {
        LOG.log(System.Logger.Level.WARNING, what + " failed", error);
        if (failureShown) {
            return;
        }
        failureShown = true;
        Throwable cause = error.getCause() != null ? error.getCause() : error;
        Alert alert = new Alert(Alert.AlertType.WARNING,
                Messages.get(MessageKey.ERROR_BACKUP, settings.backupDirectory(), cause.toString()));
        Theme.openAtContentSize(alert);
        alert.show();
    }
}
