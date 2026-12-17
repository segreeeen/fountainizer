package at.felixb.fountainizer.ui.editorui.update;

import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Tells the user when a newer version of the editor is out: asks the repository at every start and then, while the
 * editor runs, at most once a day, and offers the newer version in a dialog, at most once per start. The answer of
 * the repository is kept in the settings file with the time it was asked. A running editor uses it while it is less
 * than a day old, and so does a start that cannot reach the repository. An editor not started from a download asks
 * nothing.
 */
public final class UpdateNotice {

    /** The width of the text of the dialog, in pixels. */
    private static final double TEXT_WIDTH = 420;

    /** How long an answer of the repository counts. */
    static final Duration ASK_EVERY = Duration.ofDays(1);
    /** How often a running editor sees whether it is time to ask again. */
    private static final Duration LOOK_EVERY = Duration.ofHours(1);

    private static final System.Logger LOG = System.getLogger(UpdateNotice.class.getName());
    private static final String ASKED = "update.asked";
    private static final String RELEASE = "update.release";
    private static final String SNAPSHOT = "update.snapshot";
    private static final String SNAPSHOT_PUBLISHED = "update.snapshotPublished";
    private static final String SKIPPED = "update.skipped";

    private final Optional<Installation> installation;
    private final Path settingsFile;
    private final BooleanSupplier askAtAll;
    private final BooleanSupplier snapshotsToo;
    private final Supplier<Window> owner;
    private final Consumer<URI> browse;
    private final AtomicBoolean shown = new AtomicBoolean();
    /** Whether the repository was asked since the start, or at least tried. */
    private final AtomicBoolean askedSinceStart = new AtomicBoolean();
    private final ScheduledExecutorService asker = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "update-check");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * @param installation the running editor; none if it was not started from a download
     * @param settingsFile where the answer of the repository and a skipped version are kept
     * @param askAtAll     whether the user wants to know about newer versions
     * @param snapshotsToo whether the user wants snapshots too
     * @param owner        the window the dialog appears over
     * @param browse       opens an address in the browser
     */
    public UpdateNotice(Optional<Installation> installation, Path settingsFile, BooleanSupplier askAtAll,
                        BooleanSupplier snapshotsToo, Supplier<Window> owner, Consumer<URI> browse) {
        this.installation = installation;
        this.settingsFile = settingsFile;
        this.askAtAll = askAtAll;
        this.snapshotsToo = snapshotsToo;
        this.owner = owner;
        this.browse = browse;
    }

    /** Asks now in the background, and from then on whenever the last answer is a day old. */
    public void start() {
        if (installation.isPresent()) {
            asker.scheduleWithFixedDelay(this::lookIfDue, 0, LOOK_EVERY.toMinutes(), TimeUnit.MINUTES);
        }
    }

    /** Stops asking. */
    public void stop() {
        asker.shutdownNow();
    }

    /** On the thread of the asker: offers a newer version, if there is one, the user wants to know and it is time. */
    private void lookIfDue() {
        if (!askAtAll.getAsBoolean() || shown.get()) {
            return;
        }
        Installation running = installation.orElseThrow();
        Properties kept = kept();
        // the first look after the start always asks, so a version released since the last answer shows at once
        Optional<Repository.Found> found = askedSinceStart.compareAndSet(false, true)
                ? askAndKeep().or(() -> keptFound(kept))
                : keptFound(kept).or(this::askAndKeep);
        Optional<Offer> offer = found.flatMap(answer -> Offer.of(running, answer, snapshotsToo.getAsBoolean()))
                .filter(newer -> !newer.name().equals(kept.getProperty(SKIPPED)));
        if (offer.isPresent() && shown.compareAndSet(false, true)) {
            Platform.runLater(() -> offer(running, offer.get()));
        }
    }

    /** The answer kept from the last question, if it is less than a day old. */
    private Optional<Repository.Found> keptFound(Properties kept) {
        Optional<Instant> asked = instant(kept.getProperty(ASKED));
        if (asked.isEmpty() || asked.get().plus(ASK_EVERY).isBefore(Instant.now())
                || asked.get().isAfter(Instant.now())) {
            return Optional.empty();
        }
        Optional<Repository.Snapshot> snapshot = Version.of(kept.getProperty(SNAPSHOT))
                .flatMap(version -> instant(kept.getProperty(SNAPSHOT_PUBLISHED))
                        .map(published -> new Repository.Snapshot(version, published)));
        return Optional.of(new Repository.Found(Version.of(kept.getProperty(RELEASE)), snapshot));
    }

    /** Asks the repository and keeps its answer; none if it cannot be asked. */
    private Optional<Repository.Found> askAndKeep() {
        try {
            Repository.Found found = Repository.ask();
            Map<String, String> entries = new HashMap<>();
            entries.put(ASKED, Instant.now().toString());
            entries.put(RELEASE, found.release().map(Version::text).orElse(""));
            entries.put(SNAPSHOT, found.snapshot().map(snapshot -> snapshot.version().text()).orElse(""));
            entries.put(SNAPSHOT_PUBLISHED, found.snapshot().map(snapshot -> snapshot.published().toString())
                    .orElse(""));
            SettingsFile.update(settingsFile, entries);
            return Optional.of(found);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.INFO, "The repository could not be asked for newer versions", e);
            return Optional.empty();
        }
    }

    /** The dialog that offers {@code offer}: download it, ask again at the next start, or skip it. */
    private void offer(Installation running, Offer offer) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner.get());
        alert.setTitle(Messages.get(MessageKey.UPDATE_TITLE));
        alert.setHeaderText(offer.snapshot()
                ? Messages.get(MessageKey.UPDATE_HEADER_SNAPSHOT, offer.version().text(), Date.from(offer.published()))
                : Messages.get(MessageKey.UPDATE_HEADER, offer.version().text()));
        ButtonType download = new ButtonType(Messages.get(MessageKey.UPDATE_DOWNLOAD), ButtonBar.ButtonData.OK_DONE);
        ButtonType later = new ButtonType(Messages.get(MessageKey.UPDATE_LATER), ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType skip = new ButtonType(Messages.get(MessageKey.UPDATE_SKIP), ButtonBar.ButtonData.LEFT);
        Optional<String> command = running.upgradeCommand();
        if (command.isPresent()) {
            // the package manager updates it: the command to copy instead of a download
            alert.getDialogPane().setContent(upgradeHint(running, command.get()));
            alert.getButtonTypes().setAll(later, skip);
        } else {
            alert.getDialogPane().setContent(DialogParts.wrapped(
                    Messages.get(MessageKey.UPDATE_TEXT, running.version().text()), TEXT_WIDTH));
            alert.getButtonTypes().setAll(download, later, skip);
        }
        Theme.openAtContentSize(alert);
        Optional<ButtonType> answer = alert.showAndWait();
        if (answer.filter(download::equals).isPresent()) {
            browse.accept(offer.download());
        } else if (answer.filter(skip::equals).isPresent()) {
            asker.execute(() -> SettingsFile.update(settingsFile, Map.of(SKIPPED, offer.name())));
        }
    }

    /** What to do for a newer version that the package manager installs, with the command to copy. */
    private static Node upgradeHint(Installation running, String command) {
        Label text = DialogParts.wrapped(Messages.get(MessageKey.UPDATE_TEXT_PACKAGE, running.version().text()),
                TEXT_WIDTH);
        TextField copy = new TextField(command);
        copy.setEditable(false);
        copy.setPrefColumnCount(command.length());
        return new VBox(DialogParts.SMALL_GAP, text, copy);
    }

    /** Whether snapshots can be offered at all: not to an editor from a Linux package. */
    public boolean offersSnapshots() {
        return installation.map(running -> !running.fromPackage()).orElse(true);
    }

    /**
     * For the settings: the version that runs, and a button that asks the repository now, whatever the time of the
     * last question, and tells the answer beside it, with a button for the download if there is a newer version.
     *
     * @param snapshotsToo whether snapshots count, as set in the settings now
     */
    public Node checkNow(BooleanSupplier snapshotsToo) {
        if (installation.isEmpty()) {
            return DialogParts.note(MessageKey.SETTINGS_UPDATES_NOT_DOWNLOADED);
        }
        Installation running = installation.get();
        Label answer = new Label();
        Button download = new Button(Messages.get(MessageKey.UPDATE_DOWNLOAD));
        download.setVisible(false);
        Button ask = new Button(Messages.get(MessageKey.SETTINGS_UPDATES_CHECK_NOW));
        ask.setOnAction(event -> {
            boolean snapshots = snapshotsToo.getAsBoolean();
            ask.setDisable(true);
            download.setVisible(false);
            answer.setText(Messages.get(MessageKey.SETTINGS_UPDATES_ASKING));
            CompletableFuture.supplyAsync(this::askAndKeep, asker).thenAcceptAsync(found -> {
                ask.setDisable(false);
                Optional<Offer> offer = found.flatMap(newer -> Offer.of(running, newer, snapshots));
                answer.setText(found.isEmpty() ? Messages.get(MessageKey.SETTINGS_UPDATES_FAILED)
                        : offer.map(newer -> Messages.get(MessageKey.SETTINGS_UPDATES_FOUND, newer.version().text()))
                        .orElse(Messages.get(MessageKey.SETTINGS_UPDATES_UP_TO_DATE, running.version().text())));
                offer.ifPresent(newer -> running.upgradeCommand().ifPresentOrElse(
                        command -> answer.setText(Messages.get(MessageKey.SETTINGS_UPDATES_FOUND_PACKAGE,
                                newer.version().text(), command)),
                        () -> {
                            download.setOnAction(click -> browse.accept(newer.download()));
                            download.setVisible(true);
                        }));
            }, Platform::runLater);
        });
        HBox row = new HBox(DialogParts.GAP, ask, answer, download);
        row.setAlignment(Pos.CENTER_LEFT);
        Label version = new Label(Messages.get(MessageKey.SETTINGS_UPDATES_RUNNING, running.version().text()));
        return new VBox(DialogParts.SMALL_GAP, version, row);
    }

    private Properties kept() {
        try {
            return SettingsFile.read(settingsFile);
        } catch (IOException e) {
            return new Properties();
        }
    }

    private static Optional<Instant> instant(String text) {
        try {
            return text == null || text.isBlank() ? Optional.empty() : Optional.of(Instant.parse(text.strip()));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
