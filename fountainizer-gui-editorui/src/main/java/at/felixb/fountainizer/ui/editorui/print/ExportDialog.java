package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.print.ExportSettings;
import at.felixb.fountainizer.ui.editorui.print.Exporter;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * Asks how a script is exported: formats, where to, and what the output contains. The same options as
 * simplegui.
 */
public final class ExportDialog {

    /** What to export, and where to: {@code base} gets the extension of each format. */
    public record Request(ExportSettings settings, Path base) {
    }

    private final Dialog<Request> dialog = new Dialog<>();
    private final ObjectProperty<Path> base = new SimpleObjectProperty<>();
    private final CheckBox pdf = new CheckBox("PDF");
    private final CheckBox html = new CheckBox("HTML");
    /** A check box for each format of a plugin, by name. */
    private final Map<PluginFormat, CheckBox> pluginFormats = new LinkedHashMap<>();
    /** The formats chosen last time whose plugin is not there: they stay chosen for when it is again. */
    private final Set<String> formatsNotThere = new TreeSet<>();
    private final Label target = new Label();
    private final Label files = DialogParts.note(new Label());
    /** Up to about eight lines of files show without scrolling. */
    private static final double FILE_LIST_HEIGHT = 150;
    /** Room for about four lines of files from the start, so that the dialog grows less when more are added. */
    private static final double FILE_LIST_MIN_HEIGHT = 75;
    private final ExportOptionsChoice exportOptions;
    private final CheckBox openAfterwards = new CheckBox(Messages.get(MessageKey.EXPORT_OPEN_AFTERWARDS));

    private ExportDialog(Stage owner, String scriptName, Path initialBase, ExportSettings last,
                         List<String> characters) {
        base.set(initialBase);
        exportOptions = new ExportOptionsChoice(last.scriptOptions(), () -> characters); // those of the script
        pdf.setSelected(last.pdf());
        html.setSelected(last.html());
        formatsNotThere.addAll(last.formats());
        for (PluginFormat format : PluginFormats.shared().all()) {
            CheckBox box = new CheckBox(format.name());
            box.setTooltip(new Tooltip(Messages.get(MessageKey.EXPORT_PLUGIN_FORMAT_TOOLTIP, format.pluginName())));
            box.setSelected(last.formats().contains(format.key()));
            formatsNotThere.remove(format.key());
            pluginFormats.put(format, box);
        }
        List<Observable> choices = new ArrayList<>(List.of(base, pdf.selectedProperty(), html.selectedProperty()));
        pluginFormats.values().forEach(box -> choices.add(box.selectedProperty()));
        choices.add(exportOptions.optionsProperty()); // one script for each character writes more files
        openAfterwards.setSelected(last.openAfterwards());
        target.textProperty().bind(Bindings.createStringBinding(() -> base.get().getParent().toString(), base));
        files.textProperty().bind(Bindings.createStringBinding(this::filesText, choices.toArray(Observable[]::new)));
        BooleanBinding nothingToWrite = Bindings.createBooleanBinding(() -> {
            List<Path> outputs = outputs();
            return outputs.isEmpty() || !Exporter.sameFiles(outputs).isEmpty();
        }, choices.toArray(Observable[]::new));

        ButtonType export = new ButtonType(Messages.get(MessageKey.EXPORT_EXPORT), ButtonBar.ButtonData.OK_DONE);
        dialog.setTitle(Messages.get(MessageKey.EXPORT_TITLE));
        dialog.setHeaderText(Messages.get(MessageKey.EXPORT_HEADER, scriptName));
        dialog.initOwner(owner);
        dialog.getDialogPane().setContent(form());
        dialog.getDialogPane().getButtonTypes().addAll(export, ButtonType.CANCEL);
        Node exportButton = dialog.getDialogPane().lookupButton(export);
        exportButton.disableProperty().bind(nothingToWrite);
        Theme.openAtContentSize(dialog);
        // a longer list of files makes the dialog taller, a shorter one smaller again
        files.textProperty().addListener((observable, before, text) -> Platform.runLater(() -> {
            if (dialog.isShowing()) {
                dialog.getDialogPane().getScene().getWindow().sizeToScene();
            }
        }));
        dialog.setResultConverter(button -> button == export ? new Request(settings(), base.get()) : null);
    }

    /** Asks; none if the user cancels. {@code characters} are the ones of the script, to highlight one. */
    public static Optional<Request> show(Stage owner, String scriptName, Path base, ExportSettings last,
                                  List<String> characters) {
        return new ExportDialog(owner, scriptName, base, last, characters).dialog.showAndWait();
    }

    /** The files the chosen formats write, with the formats of plugins as they are shown. */
    private List<Path> outputs() {
        return Exporter.outputs(base.get(), settings(), chosenPluginFormats());
    }

    private List<PluginFormat> chosenPluginFormats() {
        return pluginFormats.entrySet().stream().filter(entry -> entry.getValue().isSelected())
                .map(Map.Entry::getKey).toList();
    }

    private String filesText() {
        List<Path> outputs = outputs();
        if (outputs.isEmpty()) {
            return Messages.get(MessageKey.EXPORT_NO_FORMAT);
        }
        List<Path> same = Exporter.sameFiles(outputs);
        if (!same.isEmpty()) {
            return Messages.get(MessageKey.EXPORT_SAME_FILE, names(same));
        }
        if (outputs.size() == 1) {
            return Messages.get(MessageKey.EXPORT_FILES, names(outputs));
        }
        // one below the other: a list beside each other would make the dialog wide
        return Messages.get(MessageKey.EXPORT_FILES_LIST) + outputs.stream()
                .map(path -> "\n    " + path.getFileName()).collect(Collectors.joining());
    }

    /** The names of {@code files}: "a, b and c". */
    private static String names(List<Path> files) {
        List<String> names = files.stream().map(path -> path.getFileName().toString()).toList();
        if (names.size() == 1) {
            return names.getFirst();
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + Messages.get(MessageKey.EXPORT_FILES_AND)
                + names.getLast();
    }

    private GridPane form() {
        Button change = new Button(Messages.get(MessageKey.EXPORT_CHANGE));
        change.setOnAction(event -> chooseTarget());

        GridPane form = new GridPane();
        form.setHgap(GAP);
        form.setVgap(GAP);
        form.setPadding(new Insets(GAP));
        form.add(new Label(Messages.get(MessageKey.EXPORT_FORMATS)), 0, 0);
        FlowPane formats = new FlowPane(2 * GAP, GAP, pdf, html);
        formats.getChildren().addAll(pluginFormats.values());
        form.add(formats, 1, 0, 2, 1);
        form.add(new Label(Messages.get(MessageKey.EXPORT_TARGET)), 0, 1);
        form.add(target, 1, 1);
        form.add(change, 2, 1);
        ScrollPane fileList = new ScrollPane(files);
        fileList.setFitToWidth(true);
        fileList.setMaxHeight(FILE_LIST_HEIGHT);
        fileList.setMinViewportHeight(FILE_LIST_MIN_HEIGHT);
        fileList.getStyleClass().add("edge-to-edge");
        form.add(fileList, 1, 2, 2, 1);
        form.add(new Label(Messages.get(MessageKey.EXPORT_CONTENT)), 0, 3);
        form.add(exportOptions.node(), 1, 3, 2, 1);
        form.add(openAfterwards, 1, 4, 2, 1);
        GridPane.setMargin(openAfterwards, new Insets(GAP, 0, 0, 0));
        return form;
    }

    private void chooseTarget() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.withoutEllipsis(MessageKey.EXPORT_CHANGE));
        File folder = base.get().getParent().toFile();
        if (folder.isDirectory()) {
            chooser.setInitialDirectory(folder);
        }
        chooser.setInitialFileName(base.get().getFileName().toString());
        Optional.ofNullable(chooser.showSaveDialog(dialog.getDialogPane().getScene().getWindow()))
                .ifPresent(chosen -> base.set(Exporter.withoutOutputExtension(chosen.toPath().toAbsolutePath())));
    }

    private ExportSettings settings() {
        Set<String> formats = new TreeSet<>(formatsNotThere);
        chosenPluginFormats().forEach(format -> formats.add(format.key()));
        return ExportSettings.of(pdf.isSelected(), html.isSelected(), formats, exportOptions.options(),
                openAfterwards.isSelected());
    }
}
