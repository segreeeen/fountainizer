package at.hsol.fountainizer.ui.editorui;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Everything that is open: the windows with their tabs, and the recent files. Opens, saves, closes and moves
 * scripts between windows.
 * <p>
 * Files are read and written in the background. Closing asks nothing: in this editor nothing gets lost (backups,
 * see the spec, 4.7).
 */
final class Workspace {

    private static final System.Logger LOG = System.getLogger(Workspace.class.getName());
    private static final double NEW_WINDOW_OFFSET = 40;

    private final List<EditorWindow> windows = new ArrayList<>();
    /** One after the other, so two saves never write the file at the same time. */
    private final ExecutorService recentFilesSaver = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "recent-files");
        thread.setDaemon(true);
        return thread;
    });
    private final RecentFiles recentFiles = RecentFiles.load(EditorHome.recentFiles());
    private final Backups backups = new Backups(EditorSettings.load(EditorHome.settings()), this::documents);
    /** Where the file choosers start: the folder of the file opened or saved last. */
    private File lastDirectory;

    /** Starts the backups; call once, when the first window is there. */
    void start() {
        backups.start();
    }

    /** The application is closing: writes the last backups and waits for them. */
    void stop() {
        backups.close();
    }

    /** A window on the stage the application starts with. */
    EditorWindow firstWindow(Stage stage) {
        return addWindow(new EditorWindow(stage, this));
    }

    private EditorWindow addWindow(EditorWindow window) {
        windows.add(window);
        return window;
    }

    /** Called by a window when it is closed: its scripts are closed too, without asking. */
    void windowClosed(EditorWindow window) {
        windows.remove(window);
        for (ScriptDocument document : window.documents()) {
            backups.backUpNow(document);
            document.close();
        }
    }

    /** Called by a window that has no tabs any more: it goes away unless it is the only one. */
    void windowEmptied(EditorWindow window) {
        if (windows.size() > 1) {
            window.close();
        }
    }

    // ---- New, open, save, close ----

    void newScript(EditorWindow window) {
        window.add(newDocument());
    }

    void open(EditorWindow window) {
        FileChooser chooser = fileChooser("menu.file.open");
        List<File> files = chooser.showOpenMultipleDialog(window.stage());
        if (files != null) {
            files.forEach(file -> open(window, file.toPath()));
        }
    }

    /** Shows the script in a tab; one that is open already is only brought to the front. */
    void open(EditorWindow window, Path file) {
        Path normalized = file.toAbsolutePath().normalize();
        Optional<ScriptDocument> open = documents().stream()
                .filter(document -> document.file().map(normalized::equals).orElse(false))
                .findFirst();
        if (open.isPresent()) {
            show(open.get());
            return;
        }
        CompletableFuture.supplyAsync(() -> ScriptFiles.read(normalized))
                .thenAcceptAsync(text -> {
                    ScriptDocument document = newDocument();
                    document.load(normalized, text);
                    window.addReplacingUnused(document);
                    backups.opened(document, newer -> offerNewerChanges(window, document, newer));
                    remember(normalized);
                }, Platform::runLater)
                .exceptionallyAsync(error -> {
                    recentFiles.remove(normalized);
                    saveRecentFiles();
                    showError(window, "error.open", normalized, error);
                    return null;
                }, Platform::runLater);
    }

    /**
     * The backups hold changes to the file that are newer and were never saved: asks whether to load them. They are
     * kept as a version either way.
     */
    private void offerNewerChanges(EditorWindow window, ScriptDocument document, BackupStore.UnsavedChanges newer) {
        ButtonType load = new ButtonType(Messages.get("newerChanges.load"), ButtonBar.ButtonData.YES);
        ButtonType keep = new ButtonType(Messages.get("newerChanges.keep"), ButtonBar.ButtonData.NO);
        Alert question = new Alert(Alert.AlertType.CONFIRMATION, Messages.get("newerChanges.text",
                VersionsDialog.TIME.format(newer.lastEdited())), load, keep);
        question.setHeaderText(Messages.get("newerChanges.header", document.nameProperty().get()));
        question.initOwner(window.stage());
        window.select(document);
        if (question.showAndWait().orElse(keep) == load) {
            document.replaceText(newer.text());
        }
    }

    void save(EditorWindow window, ScriptDocument document) {
        Optional<Path> file = document.file();
        if (file.isPresent()) {
            write(window, document, file.get());
        } else {
            saveAs(window, document);
        }
    }

    void saveAs(EditorWindow window, ScriptDocument document) {
        FileChooser chooser = fileChooser("menu.file.saveAs");
        chooser.setInitialFileName(document.file().map(Path::getFileName).map(Path::toString)
                .orElse(document.nameProperty().get() + ".fountain"));
        File file = chooser.showSaveDialog(window.stage());
        if (file != null) {
            write(window, document, file.toPath().toAbsolutePath().normalize());
        }
    }

    private void write(EditorWindow window, ScriptDocument document, Path file) {
        String text = document.text();
        CompletableFuture.runAsync(() -> ScriptFiles.write(file, text))
                .thenRunAsync(() -> {
                    String oldKey = document.backupKey();
                    document.saved(file, text);
                    if (!oldKey.equals(document.backupKey())) {
                        backups.moved(oldKey, document.backupKey(), file);
                    }
                    remember(file);
                }, Platform::runLater)
                .exceptionallyAsync(error -> {
                    showError(window, "error.save", file, error);
                    return null;
                }, Platform::runLater);
    }

    /** Closes the script without asking; what changed since the last backup is backed up first. */
    void close(ScriptDocument document) {
        backups.backUpNow(document);
        windowOf(document).ifPresent(window -> window.remove(document));
        document.close();
    }

    /** Shows the kept versions of the script, to look at and restore one. */
    void showVersions(EditorWindow window, ScriptDocument document) {
        VersionsDialog.show(window.stage(), document, backups);
    }

    List<Path> recentFiles() {
        return recentFiles.paths();
    }

    // ---- Moving tabs ----

    /**
     * Moves a script to another place in a window, maybe another window.
     *
     * @param index where it goes among the tabs of {@code target}, counted before it is taken out
     */
    void move(ScriptDocument document, EditorWindow target, int index) {
        EditorWindow source = windowOf(document).orElseThrow();
        int position = index;
        if (source == target && target.indexOf(document) < index) {
            position--; // the tabs behind it move up when it is taken out
        }
        source.remove(document);
        target.add(document, position);
        target.stage().toFront();
    }

    /**
     * Gives a script its own window at a place on the screen. If it is alone in its window, that window just moves
     * there.
     */
    void moveToNewWindow(ScriptDocument document, double screenX, double screenY) {
        EditorWindow source = windowOf(document).orElseThrow();
        if (source.documents().size() == 1) {
            source.stage().setX(screenX);
            source.stage().setY(screenY);
            return;
        }
        Stage stage = new Stage();
        stage.setX(screenX);
        stage.setY(screenY);
        stage.setWidth(source.stage().getWidth());
        stage.setHeight(source.stage().getHeight());
        EditorWindow window = addWindow(new EditorWindow(stage, this));
        source.remove(document);
        window.add(document);
        window.show();
    }

    /** Next to the window of the script, for the menu entry (there is no mouse position). */
    void moveToNewWindow(ScriptDocument document) {
        Stage source = windowOf(document).orElseThrow().stage();
        moveToNewWindow(document, source.getX() + NEW_WINDOW_OFFSET, source.getY() + NEW_WINDOW_OFFSET);
    }

    // ---- Helpers ----

    private ScriptDocument newDocument() {
        ScriptDocument document = new ScriptDocument();
        document.tab().setOnCloseRequest(event -> {
            event.consume(); // closed here, the same way as from the menu
            close(document);
        });
        MenuItem toNewWindow = new MenuItem(Messages.get("tab.moveToNewWindow"));
        toNewWindow.setOnAction(event -> moveToNewWindow(document));
        MenuItem close = new MenuItem(Messages.get("tab.close"));
        close.setOnAction(event -> close(document));
        document.tab().setContextMenu(new ContextMenu(toNewWindow, close));
        TabDragging.makeDraggable(document, this);
        return document;
    }

    private void show(ScriptDocument document) {
        windowOf(document).ifPresent(window -> {
            window.select(document);
            window.stage().toFront();
        });
    }

    private List<ScriptDocument> documents() {
        return windows.stream().flatMap(window -> window.documents().stream()).toList();
    }

    private Optional<EditorWindow> windowOf(ScriptDocument document) {
        return windows.stream().filter(window -> window.documents().contains(document)).findFirst();
    }

    private FileChooser fileChooser(String titleKey) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.get(titleKey).replace("…", ""));
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter(Messages.get("filter.fountain"), "*.fountain", "*.txt"),
                new FileChooser.ExtensionFilter(Messages.get("filter.all"), "*"));
        if (lastDirectory != null && lastDirectory.isDirectory()) {
            chooser.setInitialDirectory(lastDirectory);
        }
        return chooser;
    }

    private void remember(Path file) {
        lastDirectory = file.getParent().toFile();
        recentFiles.add(file);
        saveRecentFiles();
    }

    private void saveRecentFiles() {
        RecentFiles copy = recentFiles.copy();
        recentFilesSaver.execute(() -> {
            try {
                copy.save();
            } catch (IOException e) {
                LOG.log(System.Logger.Level.WARNING, "The recent files could not be saved", e);
            }
        });
    }

    private static void showError(EditorWindow window, String messageKey, Path file, Throwable error) {
        Throwable cause = error.getCause() != null ? error.getCause() : error;
        Alert alert = new Alert(Alert.AlertType.ERROR, Messages.get(messageKey, file, cause.getMessage()));
        alert.initOwner(window.stage());
        alert.showAndWait();
    }
}
