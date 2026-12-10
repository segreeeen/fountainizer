package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.print.ExportSettings;
import at.hsol.fountainizer.ui.editorui.print.Exporter;
import at.hsol.fountainizer.ui.editorui.print.PrintOptionsForm;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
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
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static at.hsol.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * Asks how a script is exported (spec, 4.4): formats, where to, and what the output contains. The same options as
 * simplegui.
 */
public final class ExportDialog {

    /** What to export, and where to: {@code base} gets ".pdf" and ".html". */
    public record Request(ExportSettings settings, Path base) {
    }

    private final Dialog<Request> dialog = new Dialog<>();
    private final ObjectProperty<Path> base = new SimpleObjectProperty<>();
    private final CheckBox pdf = new CheckBox("PDF");
    private final CheckBox html = new CheckBox("HTML");
    private final Label target = new Label();
    private final Label files = DialogParts.note(new Label());
    private final PrintOptionsForm printOptions;
    private final CheckBox openAfterwards = new CheckBox(Messages.get(MessageKey.EXPORT_OPEN_AFTERWARDS));

    private ExportDialog(Stage owner, String scriptName, Path initialBase, ExportSettings last,
                         List<String> characters) {
        base.set(initialBase);
        printOptions = new PrintOptionsForm(last.scriptOptions(), characters); // the options of the last export
        pdf.setSelected(last.pdf());
        html.setSelected(last.html());
        openAfterwards.setSelected(last.openAfterwards());
        target.textProperty().bind(Bindings.createStringBinding(() -> base.get().getParent().toString(), base));
        files.textProperty().bind(Bindings.createStringBinding(this::filesText,
                base, pdf.selectedProperty(), html.selectedProperty()));

        ButtonType export = new ButtonType(Messages.get(MessageKey.EXPORT_EXPORT), ButtonBar.ButtonData.OK_DONE);
        dialog.setTitle(Messages.get(MessageKey.EXPORT_TITLE));
        dialog.setHeaderText(Messages.get(MessageKey.EXPORT_HEADER, scriptName));
        dialog.initOwner(owner);
        dialog.getDialogPane().setContent(form());
        dialog.getDialogPane().getButtonTypes().addAll(export, ButtonType.CANCEL);
        Node exportButton = dialog.getDialogPane().lookupButton(export);
        exportButton.disableProperty().bind(pdf.selectedProperty().not().and(html.selectedProperty().not())
                .or(printOptions.highlightIncomplete()));
        Theme.openAtContentSize(dialog);
        dialog.setResultConverter(button -> button == export ? new Request(settings(), base.get()) : null);
    }

    /** Asks; none if the user cancels. {@code characters} are the ones of the script, to highlight one. */
    public static Optional<Request> show(Stage owner, String scriptName, Path base, ExportSettings last,
                                  List<String> characters) {
        return new ExportDialog(owner, scriptName, base, last, characters).dialog.showAndWait();
    }

    private String filesText() {
        List<Path> outputs = Exporter.outputs(base.get(), settings());
        if (outputs.isEmpty()) {
            return Messages.get(MessageKey.EXPORT_NO_FORMAT);
        }
        return Messages.get(MessageKey.EXPORT_FILES, outputs.stream().map(path -> path.getFileName().toString())
                .collect(Collectors.joining(Messages.get(MessageKey.EXPORT_FILES_AND))));
    }

    private GridPane form() {
        Button change = new Button(Messages.get(MessageKey.EXPORT_CHANGE));
        change.setOnAction(event -> chooseTarget());

        GridPane form = new GridPane();
        form.setHgap(GAP);
        form.setVgap(GAP);
        form.setPadding(new Insets(GAP));
        form.add(new Label(Messages.get(MessageKey.EXPORT_FORMATS)), 0, 0);
        form.add(new HBox(2 * GAP, pdf, html), 1, 0, 2, 1);
        form.add(new Label(Messages.get(MessageKey.EXPORT_TARGET)), 0, 1);
        form.add(target, 1, 1);
        form.add(change, 2, 1);
        form.add(files, 1, 2, 2, 1);
        form.add(new Label(Messages.get(MessageKey.EXPORT_CONTENT)), 0, 3);
        int row = printOptions.addTo(form, 3, 1, 2);
        form.add(openAfterwards, 1, row, 2, 1);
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
        return ExportSettings.of(pdf.isSelected(), html.isSelected(), printOptions.options(),
                openAfterwards.isSelected());
    }
}
