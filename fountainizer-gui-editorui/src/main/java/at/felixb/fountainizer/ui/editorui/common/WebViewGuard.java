package at.felixb.fountainizer.ui.editorui.common;

import javafx.application.Platform;
import javafx.scene.web.WebEngine;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Keeps a web view on its own pages. A link that leads away from them stops loading, the own page is shown again and
 * the address is handed on, so that it can be opened in the browser. A window a page wants to open is never shown:
 * its address is handed on the same way.
 */
public final class WebViewGuard {

    private WebViewGuard() {
    }

    /**
     * Guards {@code engine}. Must be called on the JavaFX thread.
     *
     * @param stays    whether the view may show an address; it is asked for every address the view goes to
     * @param back     shows the own page again after a link led away from it
     * @param leaving  gets every address the view did not show: one a link led to, or one a window was opened for
     */
    public static void guard(WebEngine engine, Predicate<String> stays, Runnable back, Consumer<String> leaving) {
        engine.setCreatePopupHandler(features -> popupCatcher(leaving));
        engine.locationProperty().addListener((observable, old, location) -> {
            if (!stays.test(location)) {
                Platform.runLater(() -> {
                    engine.getLoadWorker().cancel();
                    back.run();
                    leaving.accept(location);
                });
            }
        });
    }

    /** A page for a window a page wants to open: its address is handed on, the page itself never shown. */
    private static WebEngine popupCatcher(Consumer<String> leaving) {
        WebEngine catcher = new WebEngine();
        catcher.locationProperty().addListener((observable, old, location) -> {
            if (location != null && !location.isEmpty() && !location.equals("about:blank")) {
                Platform.runLater(() -> {
                    catcher.load(null);
                    leaving.accept(location);
                });
            }
        });
        return catcher;
    }
}
