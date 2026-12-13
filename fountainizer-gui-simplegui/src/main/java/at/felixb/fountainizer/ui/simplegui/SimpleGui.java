package at.felixb.fountainizer.ui.simplegui;

import javafx.application.Application;
import javafx.stage.Stage;

/** Starts the Fountainizer desktop app: pick a Fountain script, check the options, get a PDF and/or HTML file. */
public class SimpleGui extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        new MainWindow(stage, getHostServices(), SettingsStore.forCurrentUser()).show();
    }
}
