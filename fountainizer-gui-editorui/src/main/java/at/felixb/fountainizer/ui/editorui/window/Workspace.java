package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import at.felixb.fountainizer.ui.editorui.backup.Backups;
import at.felixb.fountainizer.ui.editorui.backup.Session;
import at.felixb.fountainizer.ui.editorui.backup.SessionDialog;
import at.felixb.fountainizer.ui.editorui.backup.UnsavedScriptsDialog;
import at.felixb.fountainizer.ui.editorui.backup.VersionsDialog;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.Question;
import at.felixb.fountainizer.ui.editorui.common.ScriptFiles;
import at.felixb.fountainizer.ui.editorui.dock.TabDragging;
import at.felixb.fountainizer.ui.editorui.editor.EditorZoom;
import at.felixb.fountainizer.ui.editorui.print.ExportDialog;
import at.felixb.fountainizer.ui.editorui.print.ExportSettings;
import at.felixb.fountainizer.ui.editorui.print.Exporter;
import at.felixb.fountainizer.ui.editorui.print.ScriptProperties;
import at.felixb.fountainizer.ui.editorui.plugin.PluginHost;
import at.felixb.fountainizer.ui.editorui.plugin.PluginsTab;
import at.felixb.fountainizer.ui.editorui.print.ScriptPropertiesDialog;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.script.ScriptSource;
import at.felixb.fountainizer.ui.editorui.settings.EditorHome;
import at.felixb.fountainizer.ui.editorui.settings.EditorSettings;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;
import at.felixb.fountainizer.ui.editorui.settings.RecentFiles;
import at.felixb.fountainizer.ui.editorui.settings.SettingsDialog;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteEditor;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import at.felixb.fountainizer.ui.editorui.update.Installation;
import at.felixb.fountainizer.ui.editorui.update.UpdateNotice;
import at.felixb.fountainizer.ui.editorui.help.Environment;
import at.felixb.fountainizer.ui.editorui.help.GuideWindow;
import at.felixb.fountainizer.ui.editorui.help.HelpDialogs;
import at.felixb.fountainizer.ui.editorui.help.HelpPages;
import at.felixb.fountainizer.ui.editorui.log.EditorLog;
import at.felixb.fountainizer.ui.editorui.plugin.InstalledPlugin;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Tab;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Everything that is open: the windows with their tabs, and the recent files. Opens, saves, closes and moves
 * scripts between windows.
 * <p>
 * Files are read and written in the background. Closing asks nothing: in this editor nothing gets lost, as
 * unsaved text is kept in backups.
 */
public final class Workspace {

    private static final System.Logger LOG = System.getLogger(Workspace.class.getName());
    private static final double NEW_WINDOW_OFFSET = 40;

    private final List<EditorWindow> windows = new ArrayList<>();
    /** What the windows show in their menus, and later what plugins add. */
    private final Extensions extensions = Extensions.withBuiltInParts();
    /** One after the other, so two saves never write a file at the same time: recent files and settings. */
    private final ExecutorService settingsSaver = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "settings-and-recent-files");
        thread.setDaemon(true);
        return thread;
    });
    /** The plugins: loaded with {@link #start()}, stopped with {@link #stop()}. */
    private final PluginHost plugins = new PluginHost(extensions, settingsSaver);
    /** How long the editor waits, when it closes, for the settings still to be saved. */
    private static final long SAVE_WAIT_SECONDS = 5;
    /** Whether the editor starts again once it has quit. */
    private boolean startAgain;
    private final RecentFiles recentFiles = RecentFiles.load(EditorHome.recentFiles());
    /** Read also by the thread that looks for newer versions. */
    private volatile EditorSettings settings = EditorSettings.load(EditorHome.settings());
    private final Palettes palettes = new Palettes(EditorHome.palettes());
    private ExportSettings exportSettings = ExportSettings.load(EditorHome.settings());
    /** Opens a file or an address in the program the system has for it, given as a URI. */
    private final Consumer<String> showDocument;
    private final Backups backups = new Backups(settings, this::documents);
    /** Offers newer versions of the editor. */
    private final UpdateNotice updates = new UpdateNotice(Installation.current(), EditorHome.settings(),
            () -> settings.lookForUpdates(), () -> settings.offerSnapshots(),
            () -> windows.isEmpty() ? null : windows.getFirst().stage(), this::showAddress);
    /**
     * What was open when the user quit or closed the last window; saved when the application stops. A window
     * closed while others stay open is not part of it.
     */
    private Session closedSession;
    /** Where the file choosers start: the folder of the file opened or saved last. */
    private File lastDirectory;

    /**
     * @param showDocument opens a file or an address, given as a URI, in the program the system has for it (an
     *                     exported PDF, a web page)
     */
    public Workspace(Consumer<String> showDocument) {
        this.showDocument = showDocument;
        EditorLog.onFirstUncaughtError(error -> Platform.runLater(this::showUncaughtError));
        List<Palette> all = new ArrayList<>(Palettes.builtIn());
        all.addAll(palettes.custom());
        Theme.use(Palettes.selected(EditorHome.settings(), all));
        Theme.useScreenplayLayout(settings.screenplayLayout());
        Theme.useLinesBelowCursor(settings.linesBelowCursor());
        Theme.useScrollTogether(settings.scrollTogether());
        Theme.useSuggestCharacters(settings.suggestCharacters());
        Shortcuts.use(Shortcuts.load(EditorHome.settings()));
        Theme.usePageSetup(PageSetup.load(EditorHome.settings()));
        Theme.useEditorZoom(EditorZoom.load(EditorHome.settings()));
        // kept at once, wherever it was changed: the keys, the mouse wheel, the toolbar
        Theme.editorZoomProperty().addListener((observable, oldZoom, zoom) -> {
            int percent = zoom.intValue();
            settingsSaver.execute(() -> EditorZoom.save(EditorHome.settings(), percent));
        });
    }

    /** Opens {@code address} in the browser of the system. */
    public void showAddress(URI address) {
        showDocument.accept(address.toString());
    }

    // ---- The menu Help ----

    /** The running editor, as a report of a problem and the window About describe it. */
    Environment environment() {
        List<String> running = plugins.installed().stream()
                .filter(plugin -> plugin.status() == InstalledPlugin.Status.ACTIVE)
                .flatMap(plugin -> plugin.info().stream())
                .map(info -> info.id() + " " + info.version())
                .toList();
        return Environment.current(Installation.current(), Messages.locale(), running);
    }

    /** The guide, in the language of the editor, with the shortcuts as they are set now. */
    void showGuide() {
        GuideWindow.show(Messages.locale(), Shortcuts.current(), this::showAddress);
    }

    /**
     * The example script, in the language of the editor, in a new tab that has no file. It counts as unchanged as
     * long as nobody edits it; the empty script of the start makes way for it.
     */
    void openExample(EditorWindow window) {
        ScriptDocument document = newDocument();
        window.addReplacingUnused(document);
        document.showExample(HelpPages.example(Messages.locale()));
    }

    /** The page of changes on the website, in the language of the editor. */
    void showWhatsNew() {
        showAddress(URI.create("https://segreeeen.github.io/fountainizer/"
                + (Messages.locale().getLanguage().equals("de") ? "de/" : "") + "changes/"));
    }

    void reportProblem(EditorWindow window) {
        HelpDialogs.reportProblem(window.stage(), environment(), Messages.locale().getLanguage().equals("de"),
                this::showAddress);
    }

    void openLogFolder() {
        HelpDialogs.openLogFolder(this::showAddress);
    }

    void checkForUpdates(EditorWindow window) {
        HelpDialogs.checkForUpdates(window.stage(), updates.checkNow(settings::offerSnapshots));
    }

    void showAbout(EditorWindow window) {
        HelpDialogs.about(window.stage(), environment(), this::showAddress);
    }

    /**
     * The first error of a run that nobody caught: a notice in the window in front, which offers to report it. The
     * error itself is in the log already.
     */
    private void showUncaughtError() {
        windows.stream().filter(window -> window.stage().isFocused()).findFirst()
                .or(() -> windows.stream().findFirst())
                .ifPresent(window -> window.showNotice(Notices.Level.ERROR, Messages.get(MessageKey.ERROR_NOTICE),
                        Messages.get(MessageKey.ERROR_NOTICE_REPORT), () -> reportProblem(window)));
    }

    Extensions extensions() {
        return extensions;
    }

    /** Starts the backups, the plugins and looking for newer versions; call once, when the first window is there. */
    public void start() {
        backups.start();
        plugins.useSourceOpener(this::openSource);
        plugins.useRestarter(this::restartAfterHang);
        rememberForHangs.setCycleCount(Animation.INDEFINITE);
        rememberForHangs.play();
        rememberForHang();
        plugins.start();
        updates.start();
    }

    /** The application is closing: remembers what was open, writes the last backups and waits for them. */
    public void stop() {
        Session session = closedSession != null ? closedSession : session();
        try {
            session.save(EditorHome.session());
        } catch (UncheckedIOException e) {
            LOG.log(System.Logger.Level.WARNING, "The session could not be saved", e);
        }
        backups.close();
        updates.stop();
        plugins.stop();
        settingsSaver.shutdown(); // what is still to be saved is saved: the next start reads it
        try {
            settingsSaver.awaitTermination(SAVE_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (startAgain) {
            startAgainNow();
        }
    }

    /** Quits the application; what is open in all windows is the session for the next start. */
    void quit() {
        closedSession = session();
        Platform.exit();
    }

    // ---- When a plugin hangs ----

    /**
     * What was open, kept every few seconds for when a plugin keeps the JavaFX thread busy: then the open windows
     * and tabs cannot be asked.
     *
     * @param session the windows and tabs
     * @param scripts the open scripts with what was saved of them
     */
    private record ForHang(Session session, List<OpenScript> scripts) {
    }

    /** An open script, with its backup key, file and saved text when it was kept. */
    private record OpenScript(ScriptDocument document, String key, Path file, String savedText) {
    }

    private volatile ForHang forHang;
    private final Timeline rememberForHangs = new Timeline(new KeyFrame(Duration.seconds(5),
            event -> rememberForHang()));

    private void rememberForHang() {
        forHang = new ForHang(session(), documents().stream().map(document -> new OpenScript(document,
                document.backupKey(), document.file().orElse(null), document.savedText())).toList());
    }

    /**
     * A plugin keeps the JavaFX thread busy and the user wants to start again without it: writes the backups of the
     * open scripts from the text their editors published last, which needs no JavaFX thread, and the session as it
     * was kept, lets the next start restore it without asking, starts the editor again and ends this one. Called on
     * a thread of its own.
     */
    private void restartAfterHang(boolean withoutDevelopmentPlugin) {
        ForHang kept = forHang;
        if (kept != null) {
            backups.writeNow(kept.scripts().stream()
                    .map(script -> new Backups.Emergency(script.key(), script.document().editor().snapshot().text(),
                            script.file()))
                    .filter(script -> script.file() == null || !script.text().equals(textAsSaved(kept, script)))
                    .toList());
            try {
                kept.session().save(EditorHome.session());
                Files.writeString(restoreOnce(), "");
            } catch (IOException | UncheckedIOException e) {
                LOG.log(System.Logger.Level.ERROR, "The session could not be kept for the restart", e);
            }
        }
        startAgainNow(withoutDevelopmentPlugin);
        Thread halt = new Thread(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            Runtime.getRuntime().halt(0); // if ending normally waits for the hanging JavaFX thread
        }, "fountainizer-halt");
        halt.setDaemon(true);
        halt.start();
        System.exit(0);
    }

    private static String textAsSaved(ForHang kept, Backups.Emergency script) {
        return kept.scripts().stream().filter(open -> open.key().equals(script.key())).findFirst()
                .map(OpenScript::savedText).orElse("");
    }

    /** A file whose presence lets the next start restore the session without asking: once, after a hang. */
    private static Path restoreOnce() {
        return EditorHome.session().resolveSibling("session.restore-once");
    }

    /** Quits the application and starts it again, such as for changed plugins. */
    private void restart() {
        startAgain = true;
        quit();
    }

    /**
     * Starts the editor again, as it was started, in a process of its own; when this one has written the last
     * backups. Nothing if the command it was started with is not known.
     */
    private static void startAgainNow() {
        startAgainNow(false);
    }

    /** The same; without the plugin under development if {@code withoutDevelopmentPlugin}. */
    private static void startAgainNow(boolean withoutDevelopmentPlugin) {
        ProcessHandle.Info started = ProcessHandle.current().info();
        if (started.command().isEmpty() || started.arguments().isEmpty()) {
            LOG.log(System.Logger.Level.WARNING, "The editor cannot start again: its command is not known");
            return;
        }
        List<String> command = new ArrayList<>();
        command.add(started.command().get());
        String development = "-D" + PluginHost.DEVELOPMENT_PROPERTY + "=";
        List.of(started.arguments().get()).stream()
                .filter(argument -> !(withoutDevelopmentPlugin && argument.startsWith(development)))
                .forEach(command::add);
        try {
            new ProcessBuilder(command).inheritIO().start();
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The editor could not start again", e);
        }
    }

    // ---- Last session ----

    /**
     * Restores the last session if there is one and the user wants it: asks, unless the answer holds for every
     * start. Its first window becomes {@code first}.
     *
     * @return whether anything was restored
     */
    public boolean restoreLastSession(EditorWindow first) {
        Optional<Session> last = Session.load(EditorHome.session()).filter(session -> session.tabCount() > 0);
        boolean afterHang = Files.exists(restoreOnce());
        try {
            Files.deleteIfExists(restoreOnce());
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The mark for restoring after a hang could not be removed", e);
        }
        if (last.isEmpty() || !(afterHang || wantsRestore(last.get()))) {
            return false;
        }
        restore(last.get(), first);
        return true;
    }

    private boolean wantsRestore(Session session) {
        return switch (settings.restoreSession()) {
            case ALWAYS -> true;
            case NEVER -> false;
            case ASK -> SessionDialog.ask(session).map(answer -> {
                if (answer.always()) {
                    settings = settings.withRestoreSession(answer.restore()
                            ? EditorSettings.RestoreSession.ALWAYS : EditorSettings.RestoreSession.NEVER);
                    saveSettings(CompletableFuture.completedFuture(null));
                }
                return answer.restore();
            }).orElse(false);
        };
    }

    // ---- Export ----

    /** Asks how to export the script, then writes it in the background: the text in the editor, saved or not. */
    void export(EditorWindow window, ScriptDocument document) {
        Path base = document.exportBase()
                .or(() -> document.file().map(Exporter::outputBase))
                .orElseGet(() -> startDirectory().resolve(document.nameProperty().get()));
        // what the print contains is the script's
        List<String> characters = document.characterNames();
        ExportSettings shown = exportSettings.withScriptOptions(document.properties().options(), characters);
        ExportDialog.show(window.stage(), document.nameProperty().get(), base, shown, characters)
                .ifPresent(request -> export(window, document, request));
    }

    private void export(EditorWindow window, ScriptDocument document, ExportDialog.Request request) {
        if (!confirmOverwrite(window, Exporter.outputs(request.base(), request.settings()))) {
            return;
        }
        exportSettings = request.settings();
        // options changed in the export dialog become the script's: the preview shows them from now on
        document.apply(document.properties().withOptions(request.settings().scriptOptions()), false);
        ExportSettings toSave = exportSettings;
        settingsSaver.execute(() -> toSave.save(EditorHome.settings()));
        document.exported(request.base());
        String text = document.text();
        String scriptName = document.scriptName();
        CompletableFuture.supplyAsync(() -> Exporter.export(text, request.base(), request.settings(), scriptName))
                .thenAcceptAsync(result -> exported(window, result, request.settings()), Platform::runLater)
                .exceptionallyAsync(error -> {
                    showError(window, MessageKey.ERROR_EXPORT, request.base(), error);
                    return null;
                }, Platform::runLater);
    }

    private void exported(EditorWindow window, Exporter.Result result, ExportSettings settings) {
        if (!result.failures().isEmpty()) {
            showFailedFormats(window, result.failures());
        }
        List<Path> written = result.written();
        if (written.isEmpty()) {
            return;
        }
        if (settings.openAfterwards() && Exporter.perCharacter(settings)) {
            // a script for each character: the folder, not each of the files
            showDocument.accept(written.getFirst().toAbsolutePath().getParent().toUri().toString());
            return;
        }
        if (settings.openAfterwards()) {
            written.forEach(file -> showDocument.accept(file.toUri().toString()));
            return;
        }
        Alert done = new Alert(Alert.AlertType.INFORMATION, Messages.get(MessageKey.EXPORT_DONE,
                written.stream().map(Path::toString).collect(Collectors.joining("\n"))));
        done.setHeaderText(null);
        done.initOwner(window.stage());
        Theme.openAtContentSize(done);
        done.show();
    }

    /** Tells which formats of plugins were not written, and why. */
    private static void showFailedFormats(EditorWindow window, List<Exporter.Failure> failures) {
        List<String> lines = new ArrayList<>();
        for (Exporter.Failure failure : failures) {
            LOG.log(System.Logger.Level.WARNING, "The export format " + failure.format().key() + " failed",
                    failure.error());
            Exception error = failure.error();
            String reason = error.getMessage() != null ? error.getClass().getSimpleName() + ": " + error.getMessage()
                    : error.getClass().getSimpleName();
            lines.add(Messages.get(MessageKey.EXPORT_FORMAT_FAILED, failure.format().name(),
                    failure.format().pluginName(), reason));
        }
        Alert alert = new Alert(Alert.AlertType.ERROR, String.join("\n", lines));
        alert.setHeaderText(null);
        alert.initOwner(window.stage());
        Theme.openAtContentSize(alert);
        alert.show();
    }

    /** Whether files that exist may be overwritten; asks only if there are any. */
    private static boolean confirmOverwrite(EditorWindow window, List<Path> files) {
        List<Path> existing = files.stream().filter(Files::exists).toList();
        if (existing.isEmpty()) {
            return true;
        }
        String names = existing.stream().map(path -> path.getFileName().toString())
                .collect(Collectors.joining(Messages.get(MessageKey.EXPORT_FILES_AND)));
        return Question.of(window.stage(), Messages.get(MessageKey.EXPORT_OVERWRITE_HEADER),
                        Messages.get(MessageKey.EXPORT_OVERWRITE, names))
                .yes(ButtonType.YES)
                .ask();
    }

    /** Where file choosers and new exports start: the folder used last, else the home folder. */
    private Path startDirectory() {
        return lastDirectory != null && lastDirectory.isDirectory()
                ? lastDirectory.toPath() : Path.of(System.getProperty("user.home"));
    }

    // ---- Settings ----

    /** Shows the settings; what is entered there is used at OK or Apply. */
    void showSettings(EditorWindow window) {
        PluginsTab pluginsTab = new PluginsTab(plugins);
        List<SettingsTab> tabs = extensions.settingsTabs().items();
        List<SettingsTab.Page> pages = tabs.stream().map(tab -> tab.make().apply(window)).toList();
        List<Tab> pluginTabs = new ArrayList<>();
        for (int i = 0; i < tabs.size(); i++) {
            pluginTabs.add(new Tab(tabs.get(i).name(), pages.get(i).node()));
        }
        Consumer<SettingsDialog.Result> use = result -> { // OK and Apply
            useSettings(result);
            pages.forEach(SettingsTab.Page::commit);
        };
        try {
            SettingsDialog.show(window.stage(), settings, palettes.custom(), Theme.palette(), Shortcuts.current(),
                            Theme.pageSetupProperty().get(), pluginTabs, pluginsTab.node(), updates, use,
                            () -> pages.stream().anyMatch(SettingsTab.Page::changed))
                    .ifPresent(use);
        } finally {
            pages.forEach(SettingsTab.Page::dispose);
        }
        if (pluginsTab.isRestartAsked()) {
            restart(); // now that the settings are closed: quitting from inside them would break their event loop
        }
    }

    private void useSettings(SettingsDialog.Result result) {
        settings = result.settings();
        Theme.useScreenplayLayout(settings.screenplayLayout());
        Theme.useLinesBelowCursor(settings.linesBelowCursor());
        Theme.useScrollTogether(settings.scrollTogether());
        Theme.useSuggestCharacters(settings.suggestCharacters());
        saveSettings(backups.changeSettings(settings)); // only once the backups have moved, if they move
        PaletteEditor.Changes colors = result.palettes();
        Theme.use(colors.selected());
        settingsSaver.execute(() -> savePalettes(colors));
        Shortcuts shortcuts = result.shortcuts();
        Shortcuts.use(shortcuts);
        settingsSaver.execute(() -> saveShortcuts(shortcuts));
        PageSetup page = result.page();
        if (!page.equals(Theme.pageSetupProperty().get())) {
            Theme.usePageSetup(page);
            settingsSaver.execute(() -> savePageSetup(page));
        }
    }

    /** Writes the page setup; on the settings thread. */
    private static void savePageSetup(PageSetup page) {
        try {
            page.save(EditorHome.settings());
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The page setup could not be saved", e);
        }
    }

    /** Writes the own palettes that changed and the choice; on the settings thread. */
    private void savePalettes(PaletteEditor.Changes changes) {
        try {
            changes.deleted().forEach(palettes::delete);
            changes.saved().forEach(palettes::save);
            Palettes.select(EditorHome.settings(), changes.selected().id());
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The palettes could not be saved", e);
        }
    }

    /** Writes the shortcuts; on the settings thread. */
    private static void saveShortcuts(Shortcuts shortcuts) {
        try {
            shortcuts.save(EditorHome.settings());
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The shortcuts could not be saved", e);
        }
    }

    /** Saves the settings in the background, when {@code ready} is done. */
    private void saveSettings(CompletableFuture<Void> ready) {
        EditorSettings toSave = settings;
        ready.thenRunAsync(() -> toSave.save(EditorHome.settings()), settingsSaver)
                .exceptionally(error -> {
                    LOG.log(System.Logger.Level.WARNING, "The settings could not be saved", error);
                    return null;
                });
    }

    private void restore(Session session, EditorWindow first) {
        for (int index = 0; index < session.windows().size(); index++) { // the first window is there already
            Session.Window state = session.windows().get(index);
            EditorWindow window = index == 0 ? first : addWindow(new EditorWindow(new Stage(), this));
            window.place(state);
            List<ScriptDocument> restored = state.tabs().stream().map(tab -> restoreTab(window, tab)).toList();
            window.select(restored.get(state.selected()));
            if (window != first) {
                window.show();
            }
        }
    }

    private ScriptDocument restoreTab(EditorWindow window, Session.Tab tab) {
        return addRestoredTab(window, tab, result -> backups.restore(tab, result));
    }

    /** Shows the scripts with changes in no file, to open one again or discard it. */
    void showUnsavedScripts(EditorWindow window) {
        UnsavedScriptsDialog.show(window.stage(), backups, script -> addRestoredTab(window,
                new Session.Tab(script.key(), script.file()), result -> backups.reopen(script, result)));
    }

    /**
     * A tab from the backups, at once in its place; its text when {@code read} has it: a tab of the last session
     * or an unsaved script.
     */
    private ScriptDocument addRestoredTab(EditorWindow window, Session.Tab tab,
                                          Consumer<Consumer<Backups.RestoredTab>> read) {
        ScriptDocument document = newDocument();
        document.restoring(tab.backupKey());
        if (tab.source() != null) {
            document.restoringSource(tab.source()); // its plugin may open the source again once it runs
        }
        window.addReplacingUnused(document);
        read.accept(restored -> {
            if (restored.text() == null) {
                LOG.log(System.Logger.Level.WARNING, "Neither file nor backup, the tab is left out: " + tab);
                close(document);
            } else if (restored.fileText() == null) {
                document.restored(restored.text()); // never saved, or the file is gone
            } else {
                document.load(tab.file(), restored.fileText());
                if (!restored.text().equals(restored.fileText())) {
                    document.replaceText(restored.text()); // Ctrl+Z goes back to the file
                }
            }
        });
        return document;
    }

    /** What is open now. */
    private Session session() {
        return new Session(windows.stream().map(EditorWindow::state).flatMap(Optional::stream).toList());
    }

    /** A window on the stage the application starts with. */
    public EditorWindow firstWindow(Stage stage) {
        return addWindow(new EditorWindow(stage, this));
    }

    private EditorWindow addWindow(EditorWindow window) {
        windows.add(window);
        plugins.windowAdded(window);
        window.stage().focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (focused) {
                plugins.frontChanged(window);
            }
        });
        return window;
    }

    /** Called by a window when it is closed: its scripts are closed too, without asking. */
    void windowClosed(EditorWindow window) {
        window.documents().forEach(backups::backUpNow); // first: nothing may keep the last changes from the backups
        if (windows.size() == 1 && closedSession == null) {
            closedSession = session(); // the last window: this is what was open
        }
        windows.remove(window);
        plugins.windowClosed(window);
        window.documents().forEach(this::closed);
    }

    /** Called by a window that has no tabs any more: it goes away unless it is the only one. */
    void windowEmptied(EditorWindow window) {
        if (windows.size() > 1) {
            window.close();
        }
    }

    // ---- New, open, save, close ----

    /** A new script: asks for its title page and options first, unless switched off. */
    void newScript(EditorWindow window) {
        if (!settings.askPropertiesOnNew()) {
            window.add(newDocument());
            return;
        }
        ScriptPropertiesDialog.show(window.stage(), "", ScriptProperties.of(""), List.of(), true)
                .ifPresent(properties -> {
                    ScriptDocument document = newDocument();
                    window.add(document);
                    document.apply(properties, true);
                });
    }

    /** The empty script of a window without files: no questions. */
    public void emptyScript(EditorWindow window) {
        window.add(newDocument());
    }

    /** Shows title page and options of the script, and puts what the user changes into its text. */
    void showProperties(EditorWindow window, ScriptDocument document) {
        ScriptPropertiesDialog.show(window.stage(), document.nameProperty().get(), document.properties(),
                document.characterNames(), false).ifPresent(properties -> document.apply(properties, false));
    }

    void open(EditorWindow window) {
        FileChooser chooser = fileChooser(MessageKey.MENU_FILE_OPEN);
        List<File> files = chooser.showOpenMultipleDialog(window.stage());
        if (files != null) {
            files.forEach(file -> open(window, file.toPath()));
        }
    }

    /**
     * Shows the script in a tab; one that is open already is only brought to the front. If its backups hold newer
     * changes that were never saved, the user is asked whether to load them.
     */
    void open(EditorWindow window, Path file) {
        open(window, file, newer -> offerNewerChanges(window, newer));
    }

    /**
     * Opens a file given when the editor starts. Like a tab of the last session it shows newer unsaved changes
     * right away, without asking: the user just started the editor and has not seen the file yet.
     */
    public void openAtStart(EditorWindow window, Path file) {
        open(window, file, newer -> newer.document().replaceText(newer.changes().text()));
    }

    /** Newer unsaved changes found when a file is opened, and the script they belong to. */
    private record NewerChanges(ScriptDocument document, BackupStore.UnsavedChanges changes) {
    }

    private void open(EditorWindow window, Path file, Consumer<NewerChanges> onNewerChanges) {
        Path normalized = file.toAbsolutePath().normalize();
        // by the key of its backups, not by its file: a tab of the last session gets its file only once it is read
        String key = BackupStore.keyFor(normalized);
        documents().stream()
                .filter(document -> document.backupKey().equals(key))
                .findFirst()
                .ifPresentOrElse(this::show, () -> read(window, normalized, onNewerChanges));
    }

    /** Opens a file that is not open yet in a new tab, in the background. */
    private void read(EditorWindow window, Path normalized, Consumer<NewerChanges> onNewerChanges) {
        CompletableFuture.supplyAsync(() -> ScriptFiles.read(normalized))
                .thenAcceptAsync(text -> {
                    ScriptDocument document = newDocument();
                    document.load(normalized, text);
                    window.addReplacingUnused(document);
                    backups.opened(document, newer -> onNewerChanges.accept(new NewerChanges(document, newer)));
                    remember(normalized);
                }, Platform::runLater)
                .exceptionallyAsync(error -> {
                    recentFiles.remove(normalized);
                    saveRecentFiles();
                    showError(window, MessageKey.ERROR_OPEN, normalized, error);
                    return null;
                }, Platform::runLater);
    }

    /**
     * The backups hold changes to the file that are newer and were never saved: asks whether to load them. They are
     * kept as a version either way.
     */
    private void offerNewerChanges(EditorWindow window, NewerChanges newerChanges) {
        ScriptDocument document = newerChanges.document();
        BackupStore.UnsavedChanges newer = newerChanges.changes();
        Question question = Question.of(window.stage(),
                        Messages.get(MessageKey.NEWER_CHANGES_HEADER, document.nameProperty().get()),
                        Messages.get(MessageKey.NEWER_CHANGES_TEXT, VersionsDialog.TIME.format(newer.lastEdited())))
                .yes(Messages.get(MessageKey.NEWER_CHANGES_LOAD))
                .no(Messages.get(MessageKey.NEWER_CHANGES_KEEP));
        window.select(document);
        if (question.ask()) {
            document.replaceText(newer.text());
        }
    }

    void save(EditorWindow window, ScriptDocument document) {
        Optional<ScriptSource> source = document.source();
        if (source.isPresent()) {
            saveAtSource(window, document, source.get());
            return;
        }
        document.file().ifPresentOrElse(file -> write(window, document, file), () -> saveAs(window, document));
    }

    /** Lets the source of the script save it; if it does not, asks for a file for a copy. */
    private void saveAtSource(EditorWindow window, ScriptDocument document, ScriptSource source) {
        document.namePluginsUsed(plugins.runningPlugins());
        String text = document.text();
        CompletableFuture<ScriptSource.SaveResult> saving;
        try {
            saving = source.save().apply(text);
        } catch (RuntimeException e) {
            saving = CompletableFuture.failedFuture(e);
        }
        saving.thenAcceptAsync(result -> {
                    if (result == ScriptSource.SaveResult.SAVED) {
                        document.savedAtSource(text);
                    } else {
                        saveAs(window, document);
                    }
                }, Platform::runLater)
                .exceptionallyAsync(error -> {
                    showError(window, MessageKey.ERROR_SAVE_AT_SOURCE, source.title(), error);
                    return null;
                }, Platform::runLater);
    }

    /** The one of {@code documents} that is the open script of the source {@code reference}, if any. */
    static Optional<ScriptDocument> withSource(List<ScriptDocument> documents, ScriptSource.Reference reference) {
        return documents.stream()
                .filter(document -> document.source().map(ScriptSource::reference).filter(reference::equals)
                        .isPresent())
                .findFirst();
    }

    /**
     * Opens the script of {@code source} in {@code window}, starting with {@code text}; if it is open already, brings
     * its tab to the front instead.
     */
    public ScriptDocument openSource(EditorWindow window, ScriptSource source, String text) {
        Optional<ScriptDocument> open = withSource(documents(), source.reference());
        if (open.isPresent()) {
            show(open.get());
            return open.get();
        }
        ScriptDocument document = newDocument();
        document.openSource(source, text);
        window.addReplacingUnused(document);
        show(document);
        return document;
    }

    void saveAs(EditorWindow window, ScriptDocument document) {
        FileChooser chooser = fileChooser(MessageKey.MENU_FILE_SAVE_AS);
        chooser.setInitialFileName(document.file().map(Path::getFileName).map(Path::toString)
                .orElse(document.nameProperty().get() + ".fountain"));
        File file = chooser.showSaveDialog(window.stage());
        if (file != null) {
            write(window, document, file.toPath().toAbsolutePath().normalize());
        }
    }

    private void write(EditorWindow window, ScriptDocument document, Path file) {
        document.namePluginsUsed(plugins.runningPlugins());
        String text = document.text();
        if (document.source().isPresent()) { // an independent copy: the tab stays the script of the source
            CompletableFuture.runAsync(() -> ScriptFiles.write(file, text))
                    .thenRunAsync(() -> remember(file), Platform::runLater)
                    .exceptionallyAsync(error -> {
                        showError(window, MessageKey.ERROR_SAVE, file, error);
                        return null;
                    }, Platform::runLater);
            return;
        }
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
                    showError(window, MessageKey.ERROR_SAVE, file, error);
                    return null;
                }, Platform::runLater);
    }

    /** Closes the script without asking; what changed since the last backup is backed up first. */
    void close(ScriptDocument document) {
        backups.backUpNow(document);
        windowOf(document).ifPresent(window -> window.remove(document));
        closed(document);
    }

    /** {@code document} is not used any more. */
    private void closed(ScriptDocument document) {
        plugins.documentClosed(document);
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
    public void move(ScriptDocument document, EditorWindow target, int index) {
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
    public void moveToNewWindow(ScriptDocument document, double screenX, double screenY) {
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
    public void moveToNewWindow(ScriptDocument document) {
        Stage source = windowOf(document).orElseThrow().stage();
        moveToNewWindow(document, source.getX() + NEW_WINDOW_OFFSET, source.getY() + NEW_WINDOW_OFFSET);
    }

    // ---- Helpers ----

    private ScriptDocument newDocument() {
        ScriptDocument document = new ScriptDocument(extensions.statusItems());
        document.tab().setOnCloseRequest(event -> {
            event.consume(); // closed here, the same way as from the menu
            close(document);
        });
        TabDragging.makeDraggable(document, this);
        plugins.documentAdded(document);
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

    private FileChooser fileChooser(MessageKey titleKey) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.withoutEllipsis(titleKey));
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter(Messages.get(MessageKey.FILTER_FOUNTAIN), "*.fountain", "*.txt"),
                new FileChooser.ExtensionFilter(Messages.get(MessageKey.FILTER_ALL), "*"));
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
        settingsSaver.execute(() -> {
            try {
                copy.save();
            } catch (IOException e) {
                LOG.log(System.Logger.Level.WARNING, "The recent files could not be saved", e);
            }
        });
    }

    private static void showError(EditorWindow window, MessageKey messageKey, Object file, Throwable error) {
        Throwable cause = error.getCause() != null ? error.getCause() : error;
        Alert alert = new Alert(Alert.AlertType.ERROR, Messages.get(messageKey, file, cause.getMessage()));
        alert.initOwner(window.stage());
        Theme.openAtContentSize(alert);
        alert.showAndWait();
    }
}
