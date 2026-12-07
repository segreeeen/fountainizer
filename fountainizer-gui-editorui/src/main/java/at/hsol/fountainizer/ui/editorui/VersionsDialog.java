package at.hsol.fountainizer.ui.editorui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Objects;

/**
 * The kept versions of a script (spec, 4.7): a list by time, the text of the chosen one, and a button that puts it
 * into the editor. Restoring can be undone there.
 */
final class VersionsDialog {

    private static final double WIDTH = 1000;
    private static final double HEIGHT = 650;
    private static final double LIST_WIDTH = 240;
    /** How the time of a version is shown, in the language of the system. */
    static final DateTimeFormatter TIME =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault());

    private final Stage stage = new Stage();
    private final ListView<BackupStore.Version> versions = new ListView<>();
    private final TextArea text = new TextArea();
    private final Button restore = new Button(Messages.get("versions.restore"));

    private VersionsDialog(Stage owner, ScriptDocument document, Backups backups) {
        versions.setPrefWidth(LIST_WIDTH);
        versions.setPlaceholder(new Label(Messages.get("versions.none")));
        versions.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(BackupStore.Version version, boolean empty) {
                super.updateItem(version, empty);
                if (empty || version == null) {
                    setText(null);
                } else {
                    String time = TIME.format(version.time());
                    setText(switch (version.kind()) {
                        case EDITS -> time;
                        case OPENED -> Messages.get("versions.opened", time);
                        case UNSAVED -> Messages.get("versions.unsaved", time);
                    });
                }
            }
        });
        text.setEditable(false);
        text.setWrapText(true);
        text.getStyleClass().add("version-text");
        restore.setDisable(true);

        versions.getSelectionModel().selectedItemProperty().addListener((observable, oldVersion, version) -> {
            restore.setDisable(true);
            text.clear();
            if (version != null) {
                backups.read(version, versionText -> {
                    if (version.equals(versions.getSelectionModel().getSelectedItem())) { // still the chosen one
                        text.setText(versionText);
                        restore.setDisable(false);
                    }
                });
            }
        });
        restore.setOnAction(event -> {
            document.replaceText(text.getText());
            stage.close();
        });
        Button close = new Button(Messages.get("versions.close"));
        close.setCancelButton(true);
        close.setOnAction(event -> stage.close());

        HBox buttons = new HBox(8, restore, close);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        buttons.setPadding(new Insets(8));
        BorderPane root = new BorderPane(text, null, null, buttons, versions);

        Scene scene = new Scene(root, WIDTH, HEIGHT);
        scene.getStylesheets().add(Objects.requireNonNull(
                VersionsDialog.class.getResource("editor.css"), "editor.css is missing").toExternalForm());
        stage.setScene(scene);
        stage.setTitle(Messages.get("versions.title", document.nameProperty().get()));
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);

        backups.versions(document, found -> {
            versions.getItems().setAll(found);
            versions.getSelectionModel().selectFirst();
        });
    }

    /** Shows the versions of {@code document}; they are read in the background. */
    static void show(Stage owner, ScriptDocument document, Backups backups) {
        new VersionsDialog(owner, document, backups).stage.show();
    }
}
