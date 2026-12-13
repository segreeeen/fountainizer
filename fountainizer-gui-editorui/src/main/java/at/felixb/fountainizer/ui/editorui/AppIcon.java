package at.felixb.fountainizer.ui.editorui;

import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.io.InputStream;

/**
 * The icon of the editor in the title bar, the task bar and the window switcher. Every window gets it: the main
 * windows, the floating panels and the dialogs, also those of plugins. A window that has an icon of its own keeps it.
 * The editor draws the title bar of its main windows itself, so the icon is shown there as a node of its own.
 */
public final class AppIcon {

    private static final System.Logger LOG = System.getLogger(AppIcon.class.getName());
    /** Size of the icon in the title bar, in pixels. */
    private static final double TITLE_BAR_SIZE = 16;

    private AppIcon() {
    }

    /** Gives the icon to every window open now and to every window opened from now on. Call on the JavaFX thread. */
    static void install() {
        Image icon = load(0);
        if (icon == null) {
            return;
        }
        Window.getWindows().addListener((ListChangeListener<Window>) change -> {
            while (change.next()) { // how a list change is read
                change.getAddedSubList().forEach(window -> give(window, icon));
            }
        });
        Window.getWindows().forEach(window -> give(window, icon));
    }

    private static void give(Window window, Image icon) {
        if (window instanceof Stage stage && stage.getIcons().isEmpty()) {
            stage.getIcons().add(icon);
        }
    }

    /**
     * The icon for the title bar that the editor draws itself. The image is scaled down once when it is loaded, at four
     * times the size it is shown at, so it stays sharp on screens with a high resolution. Without the icon, an empty
     * node.
     */
    public static Node titleBarIcon() {
        Image icon = load(TITLE_BAR_SIZE * 4);
        if (icon == null) {
            return new Region();
        }
        ImageView view = new ImageView(icon);
        view.setFitWidth(TITLE_BAR_SIZE);
        view.setFitHeight(TITLE_BAR_SIZE);
        view.setSmooth(true);
        view.getStyleClass().add("window-icon");
        return view;
    }

    /** The icon at {@code size} pixels, or at its own size for 0; null if it cannot be read. */
    private static Image load(double size) {
        try (InputStream in = AppIcon.class.getResourceAsStream("icon.png")) {
            return in == null ? null : new Image(in, size, size, true, true);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.DEBUG, "No window icon", e);
            return null;
        }
    }
}
