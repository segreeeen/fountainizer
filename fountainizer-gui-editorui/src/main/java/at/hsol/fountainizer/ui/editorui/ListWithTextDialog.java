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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A list on the left, the text of the chosen entry on the right (read only), and buttons for the chosen entry.
 * Used for the versions of a script and for the unsaved scripts.
 *
 * @param <T> the entries
 */
final class ListWithTextDialog<T> {

    private static final double WIDTH = 1000;
    private static final double HEIGHT = 650;
    private static final double LIST_WIDTH = 260;
    private static final double BUTTON_SPACING = 8;

    private final Stage stage = new Stage();
    private final ListView<T> list = new ListView<>();
    private final TextArea text = new TextArea();
    private final HBox buttons = new HBox(BUTTON_SPACING);
    /** Usable once the text of the chosen entry is shown. */
    private final List<Button> actions = new ArrayList<>();

    /**
     * @param label  what the list shows for an entry
     * @param textOf reads the text of an entry and gives it to the consumer, on the FX thread
     */
    ListWithTextDialog(Stage owner, String title, String emptyListText, Function<T, String> label,
                       BiConsumer<T, Consumer<String>> textOf) {
        list.setPrefWidth(LIST_WIDTH);
        list.setPlaceholder(new Label(emptyListText));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(T entry, boolean empty) {
                super.updateItem(entry, empty);
                setText(empty || entry == null ? null : label.apply(entry));
            }
        });
        text.setEditable(false);
        text.setWrapText(true);
        text.getStyleClass().add("list-dialog-text");

        list.getSelectionModel().selectedItemProperty().addListener((observable, oldEntry, entry) -> {
            actions.forEach(action -> action.setDisable(true));
            text.clear();
            if (entry != null) {
                textOf.accept(entry, entryText -> {
                    if (entry.equals(list.getSelectionModel().getSelectedItem())) { // still the chosen one
                        text.setText(entryText);
                        actions.forEach(action -> action.setDisable(false));
                    }
                });
            }
        });
        Button close = new Button(Messages.get("dialog.close"));
        close.setCancelButton(true);
        close.setOnAction(event -> close());
        buttons.getChildren().add(close);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        buttons.setPadding(new Insets(BUTTON_SPACING));

        Scene scene = new Scene(new BorderPane(text, null, null, buttons, list), WIDTH, HEIGHT);
        scene.getStylesheets().add(Objects.requireNonNull(
                ListWithTextDialog.class.getResource("editor.css"), "editor.css is missing").toExternalForm());
        stage.setScene(scene);
        stage.setTitle(title);
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
    }

    /** A button for the chosen entry, before "Close"; {@code action} gets the entry and its text. */
    void addAction(String buttonText, BiConsumer<T, String> action) {
        Button button = new Button(buttonText);
        button.setDisable(true);
        button.setOnAction(event -> {
            T entry = list.getSelectionModel().getSelectedItem();
            if (entry != null) {
                action.accept(entry, text.getText());
            }
        });
        actions.add(button);
        buttons.getChildren().add(buttons.getChildren().size() - 1, button);
    }

    /** Shows the entries and chooses the first one. */
    void setEntries(List<T> entries) {
        list.getItems().setAll(entries);
        list.getSelectionModel().selectFirst();
    }

    Stage stage() {
        return stage;
    }

    void show() {
        stage.show();
    }

    void close() {
        stage.close();
    }
}
