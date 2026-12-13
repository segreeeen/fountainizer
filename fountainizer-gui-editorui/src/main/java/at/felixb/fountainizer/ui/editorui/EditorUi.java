package at.felixb.fountainizer.ui.editorui;

import at.felixb.fountainizer.ui.editorui.editor.EditorFonts;
import at.felixb.fountainizer.ui.editorui.window.EditorWindow;
import at.felixb.fountainizer.ui.editorui.window.Workspace;
import javafx.application.Application;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.List;

/**
 * Starts the Fountainizer editor. Files given on the command line are opened, each in a tab:
 * {@code ./gradlew :fountainizer-gui-editorui:run --args="$PWD/samples/bigfish.txt"}
 * (Gradle runs the app in the module folder, so relative paths start there).
 */
public class EditorUi extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    private Workspace workspace;

    @Override
    public void start(Stage stage) {
        EditorFonts.load();
        AppIcon.install();
        workspace = new Workspace(getHostServices()::showDocument);
        EditorWindow window = workspace.firstWindow(stage);
        if (!workspace.restoreLastSession(window)) {
            workspace.emptyScript(window); // replaced by the first file that is opened
        }
        window.show();
        workspace.start();

        List<String> files = getParameters().getUnnamed();
        files.forEach(file -> workspace.openAtStart(window, Path.of(file)));
    }

    @Override
    public void stop() {
        workspace.stop(); // the last backups
    }
}
