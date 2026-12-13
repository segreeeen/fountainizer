package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;
import at.felixb.fountainizer.ui.editorui.settings.EditorSettings;
import at.felixb.fountainizer.ui.editorui.settings.PageEditor;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;
import at.felixb.fountainizer.ui.editorui.settings.ShortcutEditor;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteEditor;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import at.felixb.fountainizer.ui.editorui.update.UpdateNotice;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * The settings of the editor, on tabs: "General" with backups, what happens at the start and newer versions,
 * "Colors" with the palette, "Page", "Shortcuts" and "Plugins".
 * <p>
 * OK uses what was entered and closes the settings; Apply uses it and leaves them open, and is enabled only while
 * something differs from what was used last. Cancel then discards only what was entered since.
 */
public final class SettingsDialog {

    /** Where notes wrap: the dialog keeps its width. */
    private static final double NOTE_WIDTH = 520;

    /** The settings confirmed: the general ones, what changed in the palettes, and the shortcuts. */
    public record Result(EditorSettings settings, PaletteEditor.Changes palettes, Shortcuts shortcuts, PageSetup page) {
    }

    private static final int MIN_EDITS_PER_VERSION = 10;
    private static final int MAX_EDITS_PER_VERSION = 100_000;
    private static final int EDITS_STEP = 100;
    private static final int MAX_KEEP_DAYS = 3650;
    /** Shown when one switches from "for ever" to days. */
    private static final int SUGGESTED_KEEP_DAYS = 30;
    private static final double LINES_FIELD_WIDTH = 80;
    private static final double FOLDER_FIELD_WIDTH = 360;

    private final Dialog<Result> dialog = new Dialog<>();
    /** Uses what was entered, for Apply: the same as for OK. */
    private final Consumer<Result> apply;
    /** Whether something entered on the tabs of the plugins differs from what is used. */
    private final BooleanSupplier pluginsChanged;
    /** What was used last: as the settings opened, or at the last Apply. */
    private Result used;
    private final BooleanProperty changed = new SimpleBooleanProperty();
    private final PaletteEditor paletteEditor;
    private final ShortcutEditor shortcutEditor;
    private final PageEditor pageEditor;
    private final CheckBox autosave = new CheckBox(Messages.get(MessageKey.SETTINGS_AUTOSAVE));
    private final CheckBox screenplayLayout = new CheckBox(Messages.get(MessageKey.SETTINGS_SCREENPLAY_LAYOUT));
    private final CheckBox askPropertiesOnNew = new CheckBox(Messages.get(MessageKey.SETTINGS_ASK_PROPERTIES_ON_NEW));
    private final CheckBox scrollTogether = new CheckBox(Messages.get(MessageKey.SETTINGS_SCROLL_TOGETHER));
    private final CheckBox suggestCharacters =
            new CheckBox(Messages.get(MessageKey.SETTINGS_SUGGEST_CHARACTERS));
    private final CheckBox lookForUpdates = new CheckBox(Messages.get(MessageKey.SETTINGS_UPDATES_CHECK));
    private final CheckBox offerSnapshots = new CheckBox(Messages.get(MessageKey.SETTINGS_UPDATES_SNAPSHOTS));
    /** Asks for newer versions now, and tells the answer. */
    private final Node checkNow;
    /** Whether this editor can get snapshots at all: not one from a Linux package. */
    private final boolean snapshotsOffered;
    private final Spinner<Integer> editsPerVersion = new Spinner<>();
    private final Spinner<Integer> linesBelowCursor = new Spinner<>();
    private final ToggleGroup keep = new ToggleGroup();
    private final RadioButton keepForEver = new RadioButton(Messages.get(MessageKey.SETTINGS_KEEP_FOR_EVER));
    private final RadioButton keepForDays = new RadioButton(Messages.get(MessageKey.SETTINGS_KEEP_FOR_DAYS));
    private final Spinner<Integer> keepDays = new Spinner<>();
    private final TextField backupDirectory = new TextField();
    private final ChoiceBox<EditorSettings.RestoreSession> restoreSession =
            new ChoiceBox<>(FXCollections.observableArrayList(EditorSettings.RestoreSession.values()));

    private SettingsDialog(Stage owner, EditorSettings current, List<Palette> customPalettes, Palette palette,
                           Shortcuts shortcuts, PageSetup page, List<Tab> pluginTabs, Node plugins,
                           UpdateNotice updates, Consumer<Result> apply, BooleanSupplier pluginsChanged) {
        this.apply = apply;
        checkNow = updates.checkNow(offerSnapshots::isSelected);
        lookForUpdates.setSelected(current.lookForUpdates());
        offerSnapshots.setSelected(current.offerSnapshots());
        snapshotsOffered = updates.offersSnapshots();
        offerSnapshots.setDisable(!snapshotsOffered);
        this.pluginsChanged = pluginsChanged;
        paletteEditor = new PaletteEditor(customPalettes, palette);
        shortcutEditor = new ShortcutEditor(shortcuts);
        pageEditor = new PageEditor(page, ParserExtensions.shared());
        autosave.setSelected(current.autosave());
        screenplayLayout.setSelected(current.screenplayLayout());
        askPropertiesOnNew.setSelected(current.askPropertiesOnNew());
        scrollTogether.setSelected(current.scrollTogether());
        suggestCharacters.setSelected(current.suggestCharacters());
        linesBelowCursor.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                0, EditorSettings.MAX_LINES_BELOW_CURSOR, current.linesBelowCursor()));
        linesBelowCursor.setEditable(true);
        linesBelowCursor.setPrefWidth(LINES_FIELD_WIDTH);
        editsPerVersion.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                MIN_EDITS_PER_VERSION, MAX_EDITS_PER_VERSION, current.editsPerVersion(), EDITS_STEP));
        keepDays.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, MAX_KEEP_DAYS,
                current.keepVersions() == null ? SUGGESTED_KEEP_DAYS : (int) current.keepVersions().toDays()));
        keepForEver.setToggleGroup(keep);
        keepForDays.setToggleGroup(keep);
        keep.selectToggle(current.keepVersions() == null ? keepForEver : keepForDays);
        keepDays.disableProperty().bind(keepForDays.selectedProperty().not());
        editsPerVersion.setEditable(true);
        keepDays.setEditable(true);
        backupDirectory.setText(current.backupDirectory().toString());
        backupDirectory.setPrefWidth(FOLDER_FIELD_WIDTH);
        restoreSession.setValue(current.restoreSession());
        restoreSession.setConverter(new StringConverter<>() {
            @Override
            public String toString(EditorSettings.RestoreSession answer) {
                return answer == null ? "" : Messages.get(answer.messageKey());
            }

            @Override
            public EditorSettings.RestoreSession fromString(String text) {
                throw new UnsupportedOperationException("The choice box is not editable");
            }
        });

        dialog.setTitle(Messages.get(MessageKey.SETTINGS_TITLE));
        dialog.initOwner(owner);
        TabPane tabs = new TabPane(new Tab(Messages.get(MessageKey.SETTINGS_TAB_GENERAL), form()),
                new Tab(Messages.get(MessageKey.SETTINGS_TAB_COLORS), paletteEditor.node()),
                new Tab(Messages.get(MessageKey.SETTINGS_TAB_PAGE), pageEditor.node()),
                new Tab(Messages.get(MessageKey.SETTINGS_TAB_SHORTCUTS), shortcutEditor.node()));
        tabs.getTabs().addAll(pluginTabs);
        tabs.getTabs().add(new Tab(Messages.get(MessageKey.SETTINGS_TAB_PLUGINS), plugins));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        dialog.getDialogPane().setContent(tabs);
        ButtonType applyType = new ButtonType(Messages.get(MessageKey.SETTINGS_APPLY), ButtonBar.ButtonData.APPLY);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL, applyType);
        BooleanBinding noFolder = Bindings.createBooleanBinding(
                () -> folder(backupDirectory.getText()).isEmpty(), backupDirectory.textProperty());
        dialog.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(noFolder);
        Node applyButton = dialog.getDialogPane().lookupButton(applyType);
        applyButton.disableProperty().bind(noFolder.or(changed.not()));
        applyButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume(); // the button would close the settings
            applyNow();
        });
        // after each input in the settings, also in the lists that open from them: whether something differs now
        for (EventType<? extends Event> input : List.of(KeyEvent.KEY_RELEASED, MouseEvent.MOUSE_RELEASED,
                ActionEvent.ACTION)) {
            dialog.getDialogPane().addEventFilter(input, event -> Platform.runLater(this::checkChanged));
        }
        Theme.openAtContentSize(dialog);
        dialog.setResultConverter(button -> button == ButtonType.OK ? result() : null);
        used = result();
    }

    /** What is entered now. */
    private Result result() {
        return new Result(settings(), paletteEditor.changes(), shortcutEditor.shortcuts(), pageEditor.pageSetup());
    }

    /** Apply: uses what is entered; from here on, that is what Cancel goes back to. */
    private void applyNow() {
        apply.accept(result());
        paletteEditor.applied();
        used = result();
        checkChanged();
    }

    /** Enables Apply while something entered differs from what was used last. */
    private void checkChanged() {
        if (folder(backupDirectory.getText()).isEmpty()) {
            changed.set(true); // Apply stays disabled for the folder, and the rest is not known
            return;
        }
        Result now = result();
        changed.set(!now.settings().equals(used.settings())
                || !now.palettes().saved().isEmpty() || !now.palettes().deleted().isEmpty()
                || !now.palettes().selected().equals(used.palettes().selected())
                || !now.shortcuts().equals(used.shortcuts())
                || !now.page().equals(used.page())
                || pluginsChanged.getAsBoolean());
    }

    /**
     * Shows the settings; what is set if the user confirms.
     *
     * @param customPalettes the user's own palettes
     * @param palette        the palette in use
     * @param shortcuts      the shortcuts in use
     * @param page           the page setup in use
     * @param pluginTabs     the tabs that plugins add, before the tab of the plugins
     * @param plugins        the tab of the plugins: what is done there is done at once
     * @param updates        what looks for newer versions of the editor
     * @param apply          uses what was entered, at Apply; OK gives it as the result instead
     * @param pluginsChanged whether something entered on {@code pluginTabs} differs from what is used
     */
    public static Optional<Result> show(Stage owner, EditorSettings current, List<Palette> customPalettes,
                                 Palette palette, Shortcuts shortcuts, PageSetup page, List<Tab> pluginTabs,
                                 Node plugins, UpdateNotice updates, Consumer<Result> apply,
                                 BooleanSupplier pluginsChanged) {
        SettingsDialog settings = new SettingsDialog(owner, current, customPalettes, palette, shortcuts, page,
                pluginTabs, plugins, updates, apply, pluginsChanged);
        try {
            return settings.dialog.showAndWait();
        } finally {
            settings.pageEditor.close();
        }
    }

    private GridPane form() {
        Button choose = new Button(Messages.get(MessageKey.SETTINGS_BACKUP_DIRECTORY_CHOOSE));
        choose.setOnAction(event -> chooseFolder());

        GridPane form = new GridPane();
        form.setHgap(GAP);
        form.setVgap(GAP);
        form.setPadding(new Insets(GAP));
        int row = 0;
        form.add(DialogParts.section(MessageKey.SETTINGS_EDITOR), 0, row++, 3, 1);
        form.add(screenplayLayout, 0, row++, 3, 1);
        form.add(note(MessageKey.SETTINGS_SCREENPLAY_LAYOUT_NOTE), 0, row++, 3, 1);
        form.add(new Label(Messages.get(MessageKey.SETTINGS_LINES_BELOW_CURSOR)), 0, row);
        form.add(withUnit(linesBelowCursor, MessageKey.SETTINGS_LINES_BELOW_CURSOR_UNIT), 1, row++, 2, 1);
        form.add(note(MessageKey.SETTINGS_LINES_BELOW_CURSOR_NOTE), 0, row++, 3, 1);
        form.add(scrollTogether, 0, row++, 3, 1);
        form.add(note(MessageKey.SETTINGS_SCROLL_TOGETHER_NOTE), 0, row++, 3, 1);
        form.add(suggestCharacters, 0, row++, 3, 1);
        form.add(note(MessageKey.SETTINGS_SUGGEST_CHARACTERS_NOTE), 0, row++, 3, 1);
        form.add(askPropertiesOnNew, 0, row++, 3, 1);
        Label backups = DialogParts.spacedAbove(DialogParts.section(MessageKey.SETTINGS_BACKUPS));
        form.add(backups, 0, row++, 3, 1);
        form.add(autosave, 0, row++, 3, 1);
        form.add(new Label(Messages.get(MessageKey.SETTINGS_EDITS_PER_VERSION)), 0, row);
        form.add(withUnit(editsPerVersion, MessageKey.SETTINGS_EDITS_PER_VERSION_UNIT), 1, row++, 2, 1);
        form.add(new Label(Messages.get(MessageKey.SETTINGS_KEEP)), 0, row);
        form.add(keepForEver, 1, row++, 2, 1);
        HBox forDays = withUnit(keepDays, MessageKey.SETTINGS_KEEP_DAYS);
        forDays.getChildren().addFirst(keepForDays);
        form.add(forDays, 1, row++, 2, 1);
        form.add(new Label(Messages.get(MessageKey.SETTINGS_BACKUP_DIRECTORY)), 0, row);
        form.add(backupDirectory, 1, row);
        form.add(choose, 2, row++);
        form.add(note(MessageKey.SETTINGS_BACKUP_DIRECTORY_NOTE), 1, row++, 2, 1);
        Label start = DialogParts.spacedAbove(DialogParts.section(MessageKey.SETTINGS_START));
        form.add(start, 0, row++, 3, 1);
        form.add(new Label(Messages.get(MessageKey.SETTINGS_RESTORE_SESSION)), 0, row);
        form.add(restoreSession, 1, row++, 2, 1);
        Label updates = DialogParts.spacedAbove(DialogParts.section(MessageKey.SETTINGS_UPDATES));
        form.add(updates, 0, row++, 3, 1);
        form.add(lookForUpdates, 0, row++, 3, 1);
        form.add(note(MessageKey.SETTINGS_UPDATES_CHECK_NOTE), 0, row++, 3, 1);
        form.add(offerSnapshots, 0, row++, 3, 1);
        form.add(note(snapshotsOffered ? MessageKey.SETTINGS_UPDATES_SNAPSHOTS_NOTE
                : MessageKey.SETTINGS_UPDATES_SNAPSHOTS_PACKAGE), 0, row++, 3, 1);
        form.add(checkNow, 0, row, 3, 1);
        GridPane.setHgrow(backupDirectory, Priority.ALWAYS);
        return form;
    }

    private void chooseFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(Messages.get(MessageKey.SETTINGS_BACKUP_DIRECTORY));
        folder(backupDirectory.getText()).map(Path::toFile).filter(File::isDirectory)
                .ifPresent(chooser::setInitialDirectory);
        File chosen = chooser.showDialog(dialog.getDialogPane().getScene().getWindow());
        if (chosen != null) {
            backupDirectory.setText(chosen.getAbsolutePath());
        }
    }

    private EditorSettings settings() {
        return new EditorSettings(folder(backupDirectory.getText()).orElseThrow(), autosave.isSelected(),
                typedValue(editsPerVersion), keepForEver.isSelected() ? null : Duration.ofDays(typedValue(keepDays)),
                restoreSession.getValue(), screenplayLayout.isSelected(), typedValue(linesBelowCursor),
                askPropertiesOnNew.isSelected(), scrollTogether.isSelected(), suggestCharacters.isSelected(),
                lookForUpdates.isSelected(), offerSnapshots.isSelected());
    }

    /** The folder typed in; none if it is not a full path. */
    private static Optional<Path> folder(String text) {
        try {
            return Optional.of(Path.of(text.strip())).filter(path -> !text.isBlank() && path.isAbsolute());
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    /** The number in the field, also when it was typed without pressing Enter (a spinner takes it only then). */
    private static int typedValue(Spinner<Integer> spinner) {
        SpinnerValueFactory.IntegerSpinnerValueFactory range =
                (SpinnerValueFactory.IntegerSpinnerValueFactory) spinner.getValueFactory();
        try {
            int typed = Integer.parseInt(spinner.getEditor().getText().strip());
            return Math.clamp(typed, range.getMin(), range.getMax());
        } catch (NumberFormatException e) {
            return spinner.getValue();
        }
    }

    /** The number field with its unit right behind it: "30 days". */
    private static HBox withUnit(Spinner<Integer> spinner, MessageKey unitKey) {
        HBox box = new HBox(GAP, spinner, new Label(Messages.get(unitKey)));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }


    private static Label note(MessageKey key) {
        return DialogParts.note(key, NOTE_WIDTH);
    }
}
