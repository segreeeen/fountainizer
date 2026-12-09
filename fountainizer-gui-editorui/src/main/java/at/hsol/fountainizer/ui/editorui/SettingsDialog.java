package at.hsol.fountainizer.ui.editorui;

import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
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
import java.util.Locale;
import java.util.Optional;

/**
 * The settings of the editor, on three tabs: "General" with backups and what happens at the start (spec, 4.7 and
 * 4.8), "Colors" with the palette (spec, 4.10), "Shortcuts" (spec, 4.13).
 */
final class SettingsDialog {

    /** The settings confirmed: the general ones, what changed in the palettes, and the shortcuts. */
    record Result(EditorSettings settings, PaletteEditor.Changes palettes, Shortcuts shortcuts, PageSetup page) {
    }

    private static final int MIN_EDITS_PER_VERSION = 10;
    private static final int MAX_EDITS_PER_VERSION = 100_000;
    private static final int EDITS_STEP = 100;
    private static final int MAX_KEEP_DAYS = 3650;
    /** Shown when one switches from "for ever" to days. */
    private static final int SUGGESTED_KEEP_DAYS = 30;
    private static final double LINES_FIELD_WIDTH = 80;
    private static final double GAP = 8;
    private static final double SECTION_GAP = 16;
    private static final double FOLDER_FIELD_WIDTH = 360;

    private final Dialog<Result> dialog = new Dialog<>();
    private final PaletteEditor paletteEditor;
    private final ShortcutEditor shortcutEditor;
    private final PageEditor pageEditor;
    private final CheckBox autosave = new CheckBox(Messages.get("settings.autosave"));
    private final CheckBox screenplayLayout = new CheckBox(Messages.get("settings.screenplayLayout"));
    private final CheckBox askPropertiesOnNew = new CheckBox(Messages.get("settings.askPropertiesOnNew"));
    private final CheckBox scrollTogether = new CheckBox(Messages.get("settings.scrollTogether"));
    private final Spinner<Integer> editsPerVersion = new Spinner<>();
    private final Spinner<Integer> linesBelowCursor = new Spinner<>();
    private final ToggleGroup keep = new ToggleGroup();
    private final RadioButton keepForEver = new RadioButton(Messages.get("settings.keep.forEver"));
    private final RadioButton keepForDays = new RadioButton(Messages.get("settings.keep.forDays"));
    private final Spinner<Integer> keepDays = new Spinner<>();
    private final TextField backupDirectory = new TextField();
    private final ChoiceBox<EditorSettings.RestoreSession> restoreSession =
            new ChoiceBox<>(FXCollections.observableArrayList(EditorSettings.RestoreSession.values()));

    private SettingsDialog(Stage owner, EditorSettings current, List<Palette> customPalettes, Palette palette,
                           Shortcuts shortcuts, PageSetup page) {
        paletteEditor = new PaletteEditor(customPalettes, palette);
        shortcutEditor = new ShortcutEditor(shortcuts);
        pageEditor = new PageEditor(page);
        autosave.setSelected(current.autosave());
        screenplayLayout.setSelected(current.screenplayLayout());
        askPropertiesOnNew.setSelected(current.askPropertiesOnNew());
        scrollTogether.setSelected(current.scrollTogether());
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
                return answer == null
                        ? "" : Messages.get("settings.restoreSession." + answer.name().toLowerCase(Locale.ROOT));
            }

            @Override
            public EditorSettings.RestoreSession fromString(String text) {
                throw new UnsupportedOperationException("The choice box is not editable");
            }
        });

        dialog.setTitle(Messages.get("settings.title"));
        dialog.initOwner(owner);
        TabPane tabs = new TabPane(new Tab(Messages.get("settings.tab.general"), form()),
                new Tab(Messages.get("settings.tab.colors"), paletteEditor.node()),
                new Tab(Messages.get("settings.tab.page"), pageEditor.node()),
                new Tab(Messages.get("settings.tab.shortcuts"), shortcutEditor.node()));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        dialog.getDialogPane().setContent(tabs);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Node ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.disableProperty().bind(Bindings.createBooleanBinding(
                () -> folder(backupDirectory.getText()).isEmpty(), backupDirectory.textProperty()));
        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new Result(settings(), paletteEditor.changes(), shortcutEditor.shortcuts(), pageEditor.pageSetup())
                : null);
    }

    /**
     * Shows the settings; what is set if the user confirms.
     *
     * @param customPalettes the user's own palettes
     * @param palette        the palette in use
     * @param shortcuts      the shortcuts in use
     * @param page           the page setup in use
     */
    static Optional<Result> show(Stage owner, EditorSettings current, List<Palette> customPalettes,
                                 Palette palette, Shortcuts shortcuts, PageSetup page) {
        return new SettingsDialog(owner, current, customPalettes, palette, shortcuts, page).dialog.showAndWait();
    }

    private GridPane form() {
        Button choose = new Button(Messages.get("settings.backupDirectory.choose"));
        choose.setOnAction(event -> chooseFolder());

        GridPane form = new GridPane();
        form.setHgap(GAP);
        form.setVgap(GAP);
        form.setPadding(new Insets(GAP));
        int row = 0;
        form.add(section("settings.editor"), 0, row++, 3, 1);
        form.add(screenplayLayout, 0, row++, 3, 1);
        form.add(note("settings.screenplayLayout.note"), 0, row++, 3, 1);
        form.add(new Label(Messages.get("settings.linesBelowCursor")), 0, row);
        form.add(withUnit(linesBelowCursor, "settings.linesBelowCursor.unit"), 1, row++, 2, 1);
        form.add(note("settings.linesBelowCursor.note"), 0, row++, 3, 1);
        form.add(scrollTogether, 0, row++, 3, 1);
        form.add(note("settings.scrollTogether.note"), 0, row++, 3, 1);
        form.add(askPropertiesOnNew, 0, row++, 3, 1);
        Label backups = section("settings.backups");
        GridPane.setMargin(backups, new Insets(SECTION_GAP, 0, 0, 0));
        form.add(backups, 0, row++, 3, 1);
        form.add(autosave, 0, row++, 3, 1);
        form.add(new Label(Messages.get("settings.editsPerVersion")), 0, row);
        form.add(withUnit(editsPerVersion, "settings.editsPerVersion.unit"), 1, row++, 2, 1);
        form.add(new Label(Messages.get("settings.keep")), 0, row);
        form.add(keepForEver, 1, row++, 2, 1);
        HBox forDays = withUnit(keepDays, "settings.keep.days");
        forDays.getChildren().addFirst(keepForDays);
        form.add(forDays, 1, row++, 2, 1);
        form.add(new Label(Messages.get("settings.backupDirectory")), 0, row);
        form.add(backupDirectory, 1, row);
        form.add(choose, 2, row++);
        form.add(note("settings.backupDirectory.note"), 1, row++, 2, 1);
        Label start = section("settings.start");
        GridPane.setMargin(start, new Insets(SECTION_GAP, 0, 0, 0));
        form.add(start, 0, row++, 3, 1);
        form.add(new Label(Messages.get("settings.restoreSession")), 0, row);
        form.add(restoreSession, 1, row, 2, 1);
        GridPane.setHgrow(backupDirectory, Priority.ALWAYS);
        return form;
    }

    private void chooseFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(Messages.get("settings.backupDirectory"));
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
                askPropertiesOnNew.isSelected(), scrollTogether.isSelected());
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
    private static HBox withUnit(Spinner<Integer> spinner, String unitKey) {
        HBox box = new HBox(GAP, spinner, new Label(Messages.get(unitKey)));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Label section(String key) {
        Label label = new Label(Messages.get(key));
        label.getStyleClass().add("settings-section");
        return label;
    }

    private static Label note(String key) {
        Label label = new Label(Messages.get(key));
        label.getStyleClass().add("settings-note");
        label.setWrapText(true);
        // a wrapped label asks for the width of its whole text: the dialog opened far too wide, and too low for the
        // lines once wrapped. It is wrapped at a fixed width and as high as its lines.
        label.setPrefWidth(NOTE_WIDTH);
        label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        return label;
    }

    private static final double NOTE_WIDTH = 520;
}
