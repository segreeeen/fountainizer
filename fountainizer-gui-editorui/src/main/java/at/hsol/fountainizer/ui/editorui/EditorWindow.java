package at.hsol.fountainizer.ui.editorui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/** The main window: for now editor and preview of one script. Tabs and menus follow. */
final class EditorWindow {

    private static final double WIDTH = 1400;
    private static final double HEIGHT = 800;

    private final Stage stage;
    private final ScriptView scriptView = new ScriptView();

    EditorWindow(Stage stage) {
        this.stage = stage;

        Scene scene = new Scene(new BorderPane(scriptView.node()), WIDTH, HEIGHT);
        scene.getStylesheets().add(Objects.requireNonNull(
                EditorWindow.class.getResource("editor.css"), "editor.css is missing").toExternalForm());
        stage.setScene(scene);
        showTitle(Messages.get("document.untitled"));
    }

    void show() {
        stage.show();
        scriptView.requestFocus();
    }

    /** Loads a script in the background and shows it in the editor. */
    void open(Path script) {
        CompletableFuture.supplyAsync(() -> read(script))
                .thenAcceptAsync(text -> {
                    scriptView.setText(text);
                    showTitle(script.getFileName().toString());
                }, Platform::runLater)
                .exceptionallyAsync(error -> {
                    showOpenError(script, error);
                    return null;
                }, Platform::runLater);
    }

    private void showTitle(String documentName) {
        stage.setTitle(Messages.get("window.title", documentName));
    }

    private static String read(Path script) {
        try {
            // the editor works with "\n" only
            return Files.readString(script, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void showOpenError(Path script, Throwable error) {
        Throwable cause = error.getCause() != null ? error.getCause() : error;
        Alert alert = new Alert(Alert.AlertType.ERROR, Messages.get("error.open", script, cause.getMessage()));
        alert.initOwner(stage);
        alert.showAndWait();
    }
}
