package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.Options;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Asks how a script is exported (spec, 4.4): formats, where to, and what the output contains. The same options as
 * simplegui.
 */
final class ExportDialog {

    private static final double GAP = 8;
    private static final double INDENT = 24;
    private static final double CHARACTER_LIST_WIDTH = 220;

    /** What to export, and where to: {@code base} gets ".pdf" and ".html". */
    record Request(ExportSettings settings, Path base) {
    }

    private final Dialog<Request> dialog = new Dialog<>();
    private final ObjectProperty<Path> base = new SimpleObjectProperty<>();
    private final CheckBox pdf = new CheckBox("PDF");
    private final CheckBox html = new CheckBox("HTML");
    private final Label target = new Label();
    private final Label files = new Label();
    private final CheckBox titlePage = new CheckBox(Messages.get("export.titlePage"));
    private final CheckBox characterPage = new CheckBox(Messages.get("export.characterPage"));
    private final RadioButton sortByName = new RadioButton(Messages.get("export.sort.name"));
    private final RadioButton sortByTakes = new RadioButton(Messages.get("export.sort.takes"));
    private final CharacterDetailsChoice characterDetails =
            new CharacterDetailsChoice(GAP, INDENT, characterPage.selectedProperty());
    private final CheckBox takeNumbers = new CheckBox(Messages.get("export.takeNumbers"));
    private final CheckBox pageNumbers = new CheckBox(Messages.get("export.pageNumbers"));
    private final CheckBox highlight = new CheckBox(Messages.get("export.highlight"));
    private final ComboBox<String> highlightCharacter = new ComboBox<>();
    private final CheckBox openAfterwards = new CheckBox(Messages.get("export.openAfterwards"));

    private ExportDialog(Stage owner, String scriptName, Path initialBase, ExportSettings last,
                         List<String> characters) {
        base.set(initialBase);
        fill(last, characters);

        ButtonType export = new ButtonType(Messages.get("export.export"), ButtonBar.ButtonData.OK_DONE);
        dialog.setTitle(Messages.get("export.title"));
        dialog.setHeaderText(Messages.get("export.header", scriptName));
        dialog.initOwner(owner);
        dialog.getDialogPane().setContent(form());
        dialog.getDialogPane().getButtonTypes().addAll(export, ButtonType.CANCEL);
        Node exportButton = dialog.getDialogPane().lookupButton(export);
        exportButton.disableProperty().bind(pdf.selectedProperty().not().and(html.selectedProperty().not())
                .or(highlight.selectedProperty().and(highlightCharacter.valueProperty().isNull())));
        dialog.setResultConverter(button -> button == export ? new Request(settings(), base.get()) : null);
    }

    /** Asks; none if the user cancels. {@code characters} are the ones of the script, to highlight one. */
    static Optional<Request> show(Stage owner, String scriptName, Path base, ExportSettings last,
                                  List<String> characters) {
        return new ExportDialog(owner, scriptName, base, last, characters).dialog.showAndWait();
    }

    /** Starts with the options of the last export. */
    private void fill(ExportSettings last, List<String> characters) {
        pdf.setSelected(last.pdf());
        html.setSelected(last.html());
        titlePage.setSelected(last.titlePage());
        characterPage.setSelected(last.characterPage());
        ToggleGroup sort = new ToggleGroup();
        sortByName.setToggleGroup(sort);
        sortByTakes.setToggleGroup(sort);
        sort.selectToggle(last.sort() == Options.SortMode.BY_TAKE_COUNT ? sortByTakes : sortByName);
        sortByName.disableProperty().bind(characterPage.selectedProperty().not());
        sortByTakes.disableProperty().bind(characterPage.selectedProperty().not());
        characterDetails.select(last.characterDetails());
        takeNumbers.setSelected(last.takeNumbers());
        pageNumbers.setSelected(last.pageNumbers());
        openAfterwards.setSelected(last.openAfterwards());

        // the character of the last export, if this script has it too
        highlightCharacter.getItems().setAll(characters);
        highlightCharacter.setPrefWidth(CHARACTER_LIST_WIDTH);
        highlightCharacter.setPromptText(Messages.get(characters.isEmpty()
                ? "export.highlight.noCharacters" : "export.highlight.choose"));
        boolean known = characters.contains(last.highlightCharacter());
        highlightCharacter.setValue(known ? last.highlightCharacter() : null);
        highlight.setSelected(known);
        highlight.setDisable(characters.isEmpty());
        highlightCharacter.disableProperty().bind(highlight.disabledProperty());
        highlightCharacter.valueProperty().addListener((observable, oldName, name) -> {
            if (name != null) {
                highlight.setSelected(true); // choosing a character means highlighting it
            }
        });

        target.textProperty().bind(Bindings.createStringBinding(() -> base.get().getParent().toString(), base));
        files.textProperty().bind(Bindings.createStringBinding(this::filesText,
                base, pdf.selectedProperty(), html.selectedProperty()));
        files.getStyleClass().add("settings-note");
    }

    private String filesText() {
        List<Path> outputs = Exporter.outputs(base.get(), settings());
        if (outputs.isEmpty()) {
            return Messages.get("export.noFormat");
        }
        return Messages.get("export.files", outputs.stream().map(path -> path.getFileName().toString())
                .collect(Collectors.joining(Messages.get("export.files.and"))));
    }

    private GridPane form() {
        Button change = new Button(Messages.get("export.change"));
        change.setOnAction(event -> chooseTarget());
        HBox sort = new HBox(GAP, new Label(Messages.get("export.sort")), sortByName, sortByTakes);
        sort.setAlignment(Pos.CENTER_LEFT);
        sort.setPadding(new Insets(0, 0, 0, INDENT));
        HBox highlightRow = new HBox(GAP, highlight, highlightCharacter);
        highlightRow.setAlignment(Pos.CENTER_LEFT);

        GridPane form = new GridPane();
        form.setHgap(GAP);
        form.setVgap(GAP);
        form.setPadding(new Insets(GAP));
        int row = 0;
        form.add(new Label(Messages.get("export.formats")), 0, row);
        form.add(new HBox(2 * GAP, pdf, html), 1, row++, 2, 1);
        form.add(new Label(Messages.get("export.target")), 0, row);
        form.add(target, 1, row);
        form.add(change, 2, row++);
        form.add(files, 1, row++, 2, 1);
        form.add(new Label(Messages.get("export.content")), 0, row);
        form.add(titlePage, 1, row++, 2, 1);
        form.add(characterPage, 1, row++, 2, 1);
        form.add(sort, 1, row++, 2, 1);
        form.add(characterDetails.node(), 1, row++, 2, 1);
        form.add(takeNumbers, 1, row++, 2, 1);
        form.add(pageNumbers, 1, row++, 2, 1);
        form.add(highlightRow, 1, row++, 2, 1);
        form.add(openAfterwards, 1, row, 2, 1);
        GridPane.setMargin(openAfterwards, new Insets(GAP, 0, 0, 0));
        return form;
    }

    private void chooseTarget() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.get("export.change").replace("…", ""));
        File folder = base.get().getParent().toFile();
        if (folder.isDirectory()) {
            chooser.setInitialDirectory(folder);
        }
        chooser.setInitialFileName(base.get().getFileName().toString());
        File chosen = chooser.showSaveDialog(dialog.getDialogPane().getScene().getWindow());
        if (chosen != null) {
            base.set(Exporter.withoutOutputExtension(chosen.toPath().toAbsolutePath()));
        }
    }

    private ExportSettings settings() {
        String character = highlight.isSelected() && highlightCharacter.getValue() != null
                ? highlightCharacter.getValue() : "";
        return new ExportSettings(pdf.isSelected(), html.isSelected(), titlePage.isSelected(),
                characterPage.isSelected(),
                sortByTakes.isSelected() ? Options.SortMode.BY_TAKE_COUNT : Options.SortMode.BY_NAME,
                takeNumbers.isSelected(), pageNumbers.isSelected(), character, openAfterwards.isSelected(),
                characterDetails.selected());
    }
}
