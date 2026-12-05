package at.hsol.fountainizer.ui.simplegui;

import at.hsol.fountainizer.core.api.Options;
import javafx.application.HostServices;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/** The only window: script, output, options, and a log of what happened. */
final class MainWindow {
    private static final System.Logger LOG = System.getLogger(MainWindow.class.getName());
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Stage stage;
    private final HostServices hostServices;
    private final SettingsStore store;

    private final ObjectProperty<Path> script = new SimpleObjectProperty<>();
    private final ObjectProperty<Path> outputBase = new SimpleObjectProperty<>();
    private final ObjectProperty<List<Path>> lastOutputs = new SimpleObjectProperty<>(List.of());

    private final TextField scriptField = readOnlyField("Drop a .fountain or .txt file here, or click Choose…");
    private final TextField outputField = readOnlyField("Output files are created next to the script");
    private final Label outputFiles = new Label();

    private final CheckBox pdf = new CheckBox("PDF");
    private final CheckBox html = new CheckBox("HTML");

    private final CheckBox titlePage = new CheckBox("Title page");
    private final CheckBox characterPage = new CheckBox("Character index");
    private final RadioButton sortByName = new RadioButton("by name");
    private final RadioButton sortByTakes = new RadioButton("by number of takes");
    private final CheckBox takeNumbers = new CheckBox("Take numbers");
    private final CheckBox pageNumbers = new CheckBox("Page numbers");
    private final CheckBox highlight = new CheckBox("Highlight character");
    private final ComboBox<String> highlightCharacter = new ComboBox<>();

    private final Button create = new Button("Create");
    private final Button openPdf = new Button("Open PDF");
    private final Button openHtml = new Button("Open HTML");
    private final TextArea log = new TextArea();

    MainWindow(Stage stage, HostServices hostServices, SettingsStore store) {
        this.stage = stage;
        this.hostServices = hostServices;
        this.store = store;

        applySettings(store.load());
        Scene scene = new Scene(layout());
        enableDragAndDrop(scene);
        wireUp();

        stage.setTitle("Fountainizer");
        stage.setScene(scene);
        stage.setMinWidth(560);
        stage.setMinHeight(560);
        loadIcon();
        stage.setOnCloseRequest(e -> store.save(currentSettings()));
        log("Ready. Choose a script to start.");
    }

    void show() {
        stage.show();
    }

    // ---- layout ----

    private Parent layout() {
        Button chooseScript = new Button("Choose…");
        chooseScript.setOnAction(e -> chooseScript());
        Button chooseOutput = new Button("Change…");
        chooseOutput.setOnAction(e -> chooseOutput());
        chooseOutput.disableProperty().bind(script.isNull());

        GridPane files = new GridPane();
        files.setHgap(8);
        files.setVgap(6);
        files.getColumnConstraints().addAll(new ColumnConstraints(), grow(), new ColumnConstraints());
        files.addRow(0, new Label("Script:"), scriptField, chooseScript);
        files.addRow(1, new Label("Output:"), outputField, chooseOutput);
        files.add(outputFiles, 1, 2, 2, 1);
        outputFiles.managedProperty().bind(outputFiles.textProperty().isNotEmpty()); // no gap while empty
        outputFiles.setStyle("-fx-text-fill: -fx-mid-text-color; -fx-font-size: 0.9em;");

        HBox formats = new HBox(16, pdf, html);

        ToggleGroup sortGroup = new ToggleGroup();
        sortByName.setToggleGroup(sortGroup);
        sortByTakes.setToggleGroup(sortGroup);
        HBox sort = new HBox(12, new Label("Sorted"), sortByName, sortByTakes);
        sort.setAlignment(Pos.CENTER_LEFT);
        sort.setPadding(new Insets(0, 0, 0, 24));

        highlightCharacter.setPromptText("Choose a script first");
        highlightCharacter.setPrefWidth(220);
        HBox highlightRow = new HBox(8, highlight, highlightCharacter);
        highlightRow.setAlignment(Pos.CENTER_LEFT);

        VBox pdfOptions = new VBox(8, titlePage, characterPage, sort, takeNumbers, pageNumbers, highlightRow);
        TitledPane pdfPane = new TitledPane("PDF options", pdfOptions);
        pdfPane.setCollapsible(false);
        pdfPane.disableProperty().bind(pdf.selectedProperty().not());

        create.setDefaultButton(true);
        create.setStyle("-fx-font-weight: bold;");
        create.setPrefWidth(120);
        HBox buttons = new HBox(8, create, openPdf, openHtml);
        buttons.setAlignment(Pos.CENTER_LEFT);

        log.setEditable(false);
        log.setWrapText(true);
        log.setPrefRowCount(6);
        VBox.setVgrow(log, Priority.ALWAYS);

        TitledPane formatPane = new TitledPane("Create", formats);
        formatPane.setCollapsible(false);

        VBox root = new VBox(12, files, formatPane, pdfPane, buttons, log);
        root.setPadding(new Insets(16));
        return root;
    }

    private static ColumnConstraints grow() {
        ColumnConstraints c = new ColumnConstraints();
        c.setHgrow(Priority.ALWAYS);
        return c;
    }

    private static TextField readOnlyField(String prompt) {
        TextField f = new TextField();
        f.setEditable(false);
        f.setFocusTraversable(false);
        f.setPromptText(prompt);
        return f;
    }

    private void loadIcon() {
        try (InputStream in = MainWindow.class.getResourceAsStream("icon.png")) {
            if (in != null) {
                stage.getIcons().add(new Image(in));
            }
        } catch (IOException e) {
            LOG.log(System.Logger.Level.DEBUG, "No window icon", e);
        }
    }

    // ---- behavior ----

    private void wireUp() {
        script.addListener((obs, old, path) -> {
            scriptField.setText(path == null ? "" : path.toString());
            outputBase.set(path == null ? null : Converter.outputBase(path));
            lastOutputs.set(List.of());
        });
        outputBase.addListener((obs, old, base) -> updateOutputLabels());
        pdf.selectedProperty().addListener((obs, old, on) -> updateOutputLabels());
        html.selectedProperty().addListener((obs, old, on) -> updateOutputLabels());

        sortByName.disableProperty().bind(characterPage.selectedProperty().not());
        sortByTakes.disableProperty().bind(characterPage.selectedProperty().not());
        // a plain dropdown of the script's characters; picking one turns highlighting on
        highlightCharacter.disableProperty().bind(Bindings.isEmpty(highlightCharacter.getItems())
                .and(highlightCharacter.valueProperty().isNull()));
        highlightCharacter.valueProperty().addListener((obs, old, name) -> {
            if (name != null && !name.equals(old)) {
                highlight.setSelected(true);
            }
        });

        BooleanBinding noFormat = pdf.selectedProperty().not().and(html.selectedProperty().not());
        create.disableProperty().bind(script.isNull().or(noFormat));
        create.setOnAction(e -> create());

        openPdf.disableProperty().bind(Bindings.createBooleanBinding(
                () -> lastOutputs.get().stream().noneMatch(p -> p.toString().endsWith(".pdf")), lastOutputs));
        openHtml.disableProperty().bind(Bindings.createBooleanBinding(
                () -> lastOutputs.get().stream().noneMatch(p -> p.toString().endsWith(".html")), lastOutputs));
        openPdf.setOnAction(e -> open(".pdf"));
        openHtml.setOnAction(e -> open(".html"));

        updateOutputLabels();
    }

    private void updateOutputLabels() {
        Path base = outputBase.get();
        outputField.setText(base == null ? "" : base.getParent().toString());
        if (base == null) {
            outputFiles.setText("");
            return;
        }
        List<Path> files = Converter.outputs(base, currentSettings());
        outputFiles.setText(files.isEmpty() ? "Check PDF and/or HTML."
                : "Creates " + files.stream().map(p -> p.getFileName().toString())
                        .collect(Collectors.joining(" and ")));
    }

    private void enableDragAndDrop(Scene scene) {
        scene.setOnDragOver(e -> {
            if (e.getDragboard().hasFiles()) {
                e.acceptTransferModes(TransferMode.COPY_OR_MOVE);
            }
            e.consume();
        });
        scene.setOnDragDropped(e -> {
            Optional<File> file = e.getDragboard().hasFiles()
                    ? e.getDragboard().getFiles().stream().filter(MainWindow::isScript).findFirst()
                    : Optional.empty();
            file.ifPresentOrElse(f -> setScript(f.toPath()),
                    () -> log("Only .fountain and .txt files can be converted."));
            e.setDropCompleted(file.isPresent());
            e.consume();
        });
    }

    private static boolean isScript(File f) {
        String name = f.getName().toLowerCase(Locale.ROOT);
        return f.isFile() && (name.endsWith(".fountain") || name.endsWith(".txt"));
    }

    private void chooseScript() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose a Fountain script");
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Fountain scripts", "*.fountain", "*.txt"),
                new FileChooser.ExtensionFilter("All files", "*.*"));
        store.lastDirectory().ifPresent(d -> fc.setInitialDirectory(d.toFile()));
        File f = fc.showOpenDialog(stage);
        if (f != null) {
            setScript(f.toPath());
        }
    }

    private void chooseOutput() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Save as");
        Path base = outputBase.get();
        fc.setInitialDirectory(base.getParent().toFile());
        fc.setInitialFileName(base.getFileName().toString());
        File f = fc.showSaveDialog(stage);
        if (f != null) {
            // "name.pdf" or "name.html" typed in the dialog: the extension is added per format anyway
            outputBase.set(stripOutputExtension(f.toPath()));
        }
    }

    private static Path stripOutputExtension(Path p) {
        String name = p.getFileName().toString();
        String lower = name.toLowerCase(Locale.ROOT);
        for (String ext : List.of(".pdf", ".html")) {
            if (lower.endsWith(ext)) {
                return p.resolveSibling(name.substring(0, name.length() - ext.length()));
            }
        }
        return p;
    }

    private void setScript(Path path) {
        script.set(path);
        store.setLastDirectory(path.getParent());
        log("Script: " + path.getFileName());
        loadCharacters(path);
    }

    /** Fills the character list for highlighting; reads the script in the background. */
    private void loadCharacters(Path path) {
        Task<List<String>> task = new Task<>() {
            @Override
            protected List<String> call() throws IOException {
                return Converter.characters(path);
            }
        };
        task.setOnSucceeded(e -> {
            List<String> names = task.getValue();
            String selected = highlightCharacter.getValue();
            boolean wasHighlighting = highlight.isSelected();
            highlightCharacter.getItems().setAll(names);
            // keep the chosen character if this script has it too
            highlightCharacter.setValue(names.contains(selected) ? selected : null);
            highlight.setSelected(wasHighlighting && highlightCharacter.getValue() != null);
            highlightCharacter.setPromptText(names.isEmpty() ? "No characters in this script" : "Choose a character");
            log(names.size() + " characters found.");
        });
        task.setOnFailed(e -> logError("Could not read the script", task.getException()));
        start(task);
    }

    private void create() {
        Path source = script.get();
        Path base = outputBase.get();
        GuiSettings settings = currentSettings();
        if (settings.highlight() && settings.highlightCharacter().isEmpty()) {
            log("Choose a character to highlight, or uncheck \"Highlight character\".");
            return;
        }
        if (!confirmOverwrite(Converter.outputs(base, settings))) {
            log("Cancelled, nothing was written.");
            return;
        }
        store.save(settings);

        Task<Converter.Result> task = new Task<>() {
            @Override
            protected Converter.Result call() throws IOException {
                return Converter.convert(source, base, settings);
            }
        };
        create.setText("Creating…");
        task.setOnSucceeded(e -> {
            create.setText("Create");
            Converter.Result r = task.getValue();
            lastOutputs.set(r.written());
            log(String.format(Locale.ROOT, "Done: %s (%d lines, %d scenes, %d characters; parsed in %s, written in %s)",
                    r.written().stream().map(p -> p.getFileName().toString()).collect(Collectors.joining(", ")),
                    r.lines(), r.scenes(), r.characters(), format(r.parseTime()), format(r.printTime())));
        });
        task.setOnFailed(e -> {
            create.setText("Create");
            logError("Could not create the files", task.getException());
        });
        start(task);
    }

    private boolean confirmOverwrite(List<Path> files) {
        List<Path> existing = files.stream().filter(Files::exists).toList();
        if (existing.isEmpty()) {
            return true;
        }
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Overwrite " + existing.stream().map(p -> p.getFileName().toString())
                        .collect(Collectors.joining(" and ")) + "?",
                ButtonType.YES, ButtonType.CANCEL);
        a.setHeaderText("The file already exists");
        a.initOwner(stage);
        return a.showAndWait().filter(b -> b == ButtonType.YES).isPresent();
    }

    private void open(String extension) {
        lastOutputs.get().stream().filter(p -> p.toString().endsWith(extension)).findFirst()
                .ifPresent(p -> hostServices.showDocument(p.toUri().toString()));
    }

    private void start(Task<?> task) {
        Thread t = new Thread(task, "fountainizer-worker");
        t.setDaemon(true);
        t.start();
    }

    // ---- settings ----

    private void applySettings(GuiSettings s) {
        pdf.setSelected(s.pdf());
        html.setSelected(s.html());
        titlePage.setSelected(s.titlePage());
        characterPage.setSelected(s.characterPage());
        (s.sort() == Options.SortMode.BY_TAKE_COUNT ? sortByTakes : sortByName).setSelected(true);
        takeNumbers.setSelected(s.takeNumbers());
        pageNumbers.setSelected(s.pageNumbers());
        highlight.setSelected(s.highlight() && !s.highlightCharacter().isEmpty()); // nothing to highlight otherwise
        highlightCharacter.setValue(s.highlightCharacter().isEmpty() ? null : s.highlightCharacter());
    }

    private GuiSettings currentSettings() {
        String character = highlightCharacter.getValue();
        return new GuiSettings(pdf.isSelected(), html.isSelected(), titlePage.isSelected(),
                characterPage.isSelected(),
                sortByTakes.isSelected() ? Options.SortMode.BY_TAKE_COUNT : Options.SortMode.BY_NAME,
                takeNumbers.isSelected(), pageNumbers.isSelected(), highlight.isSelected(), character);
    }

    // ---- log ----

    private void log(String message) {
        log.appendText((log.getText().isEmpty() ? "" : "\n") + LocalTime.now().format(TIME) + "  " + message);
    }

    private void logError(String message, Throwable t) {
        LOG.log(System.Logger.Level.ERROR, message, t);
        log(message + ": " + (t == null ? "unknown error" : t.getMessage()));
    }

    private static String format(Duration d) {
        return d.toMillis() + " ms";
    }
}
