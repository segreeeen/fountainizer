package at.hsol.fountainizer.ui.editorui;

import javafx.application.Application;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.List;

/**
 * Starts the Fountainizer editor. A file given on the command line is opened:
 * {@code ./gradlew :fountainizer-gui-editorui:run --args="$PWD/samples/bigfish.txt"}
 * (Gradle runs the app in the module folder, so relative paths start there).
 */
public class EditorUi extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        EditorFonts.load();
        EditorWindow window = new EditorWindow(stage);
        window.show();

        List<String> files = getParameters().getUnnamed();
        if (!files.isEmpty()) {
            window.open(Path.of(files.get(0)).toAbsolutePath());
        }
    }
}
