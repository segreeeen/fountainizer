package at.felixb.fountainizer.ui.editorui.window;

import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.Locale;

/**
 * Short notices at the lower right of a window, over the editor: from plugins, or about them. Each
 * goes away by itself after a while, or with a click; an error stays longer.
 */
public final class Notices {

    /** How important a notice is; it gives the notice its color. */
    public enum Level {
        INFO, WARNING, ERROR
    }

    private static final Duration SHOWN = Duration.seconds(6);
    private static final Duration ERROR_SHOWN = Duration.seconds(15);
    private static final int MOST = 4;

    private final VBox node = new VBox();

    public Notices() {
        node.getStyleClass().add("notices");
        node.setAlignment(Pos.BOTTOM_RIGHT);
        node.setPickOnBounds(false); // the editor under it stays usable; only the notices take clicks
        node.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
    }

    /** To lay over the editor, at its lower right. */
    public Node node() {
        return node;
    }

    /** Shows {@code text}; the oldest notices go when there are too many. */
    public void show(Level level, String text) {
        show(level, text, null, null);
    }

    /**
     * Shows {@code text} with a link below it, {@code actionText}, that runs {@code action} and closes the notice;
     * without a link if {@code actionText} is null.
     */
    public void show(Level level, String text, String actionText, Runnable action) {
        Label notice = new Label(text);
        notice.getStyleClass().addAll("notice", "notice-" + level.name().toLowerCase(Locale.ROOT));
        notice.setWrapText(true);
        if (actionText != null) {
            Hyperlink link = new Hyperlink(actionText);
            link.getStyleClass().add("notice-action");
            link.setOnAction(event -> {
                node.getChildren().remove(notice);
                action.run();
            });
            notice.setGraphic(link);
            notice.setContentDisplay(javafx.scene.control.ContentDisplay.BOTTOM);
        }
        notice.setOnMouseClicked(event -> node.getChildren().remove(notice));
        node.getChildren().add(notice);
        while (node.getChildren().size() > MOST) {
            node.getChildren().removeFirst();
        }
        PauseTransition shown = new PauseTransition(level == Level.ERROR ? ERROR_SHOWN : SHOWN);
        shown.setOnFinished(event -> node.getChildren().remove(notice));
        shown.play();
    }
}
