package at.felixb.fountainizer.ui.editorui.help;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

import java.net.URI;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The guide in a window of its own, which needs no internet. There is one: opened again, it comes to the front with
 * the shortcuts as they are set now. A link to a page on the net opens in the browser, never in the window.
 */
public final class GuideWindow {

    private static final double WIDTH = 860;
    private static final double HEIGHT = 900;
    private static Stage stage;
    private static WebView view;
    /** The page shown now; shown again when a link tried to leave it. */
    private static String page;

    private GuideWindow() {
    }

    /**
     * Shows the guide.
     *
     * @param openOutside opens an address of the net in the browser
     */
    public static void show(Locale locale, Shortcuts shortcuts, Consumer<URI> openOutside) {
        page = HelpPages.guide(locale, shortcuts);
        if (stage == null) {
            view = new WebView();
            WebEngine engine = view.getEngine();
            engine.setCreatePopupHandler(features -> popupCatcher(openOutside));
            engine.locationProperty().addListener((observable, old, location) -> {
                if (isOutside(location)) {
                    Platform.runLater(() -> {
                        engine.getLoadWorker().cancel();
                        engine.loadContent(page);
                        openOutside.accept(URI.create(location));
                    });
                }
            });
            stage = new Stage();
            stage.setTitle(Messages.get(MessageKey.HELP_GUIDE));
            stage.setScene(new Scene(view, WIDTH, HEIGHT));
            stage.setOnHidden(event -> {
                stage = null;
                view = null;
            });
        }
        view.getEngine().loadContent(page);
        stage.show();
        stage.toFront();
    }

    /** A page for a window a link wants to open: its address is opened in the browser, the page itself never shown. */
    private static WebEngine popupCatcher(Consumer<URI> openOutside) {
        WebEngine catcher = new WebEngine();
        catcher.locationProperty().addListener((observable, old, location) -> {
            if (isOutside(location)) {
                Platform.runLater(() -> {
                    catcher.load(null);
                    openOutside.accept(URI.create(location));
                });
            }
        });
        return catcher;
    }

    /** Whether {@code location} is a page on the net or an e-mail address, not the guide itself. */
    static boolean isOutside(String location) {
        return location != null && (location.startsWith("https://") || location.startsWith("http://")
                || location.startsWith("mailto:"));
    }
}
