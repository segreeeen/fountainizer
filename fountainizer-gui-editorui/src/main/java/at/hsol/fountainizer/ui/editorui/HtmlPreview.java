package at.hsol.fountainizer.ui.editorui;

import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.concurrent.Worker;
import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.util.Duration;

/**
 * Shows the HTML preview of a script ({@link PreviewDocument}) and marks the line of the editor's cursor in it.
 * <p>
 * Every change of the text loads a new page; the scroll position is kept. While a page is loading, only the newest
 * of the pages that arrive meanwhile is loaded after it, so fast typing does not pile up work. The pages are scaled
 * down to fit the width of the preview.
 */
final class HtmlPreview {

    /** A page is 816 px wide (8.5 in); with the gray margin and the scroll bar it needs about this much. */
    private static final double PAGE_WIDTH_WITH_MARGIN = 900;

    /** After the size has not changed for this long, the page view takes it. */
    private static final Duration SETTLE = Duration.millis(150);

    private final WebView webView = new WebView();
    private final WebEngine engine = webView.getEngine();
    /**
     * Holds the page view and gives it its size only once the size has settled: laying out a long script anew is
     * too slow while the window is being resized. Meanwhile the page keeps its old size, cut off or with space
     * beside it.
     */
    private final Pane holder = new Pane(webView);
    private final PauseTransition settle = new PauseTransition(SETTLE);

    private boolean pageLoaded = false;
    private boolean loading = false;
    /** The newest page that arrived while another one was loading, or null. */
    private String waitingHtml = null;
    private double scrollPosition = 0;
    private int cursorLine = 0;
    /** Held here: the palette knows it only weakly, so a closed preview can go. */
    private final ChangeListener<Palette> paletteListener = (observable, oldPalette, palette) -> {
        if (pageLoaded) {
            showPaletteBackground();
        }
    };

    HtmlPreview() {
        webView.setContextMenuEnabled(false);
        Theme.paletteProperty().addListener(new WeakChangeListener<>(paletteListener));
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(holder.widthProperty());
        clip.heightProperty().bind(holder.heightProperty());
        holder.setClip(clip);
        holder.setMinSize(0, 0);
        webView.setManaged(false);
        settle.setOnFinished(event -> fitPage());
        holder.widthProperty().addListener((observable, oldWidth, width) -> sizeChanged());
        holder.heightProperty().addListener((observable, oldHeight, height) -> sizeChanged());
        engine.getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
            if (newState == Worker.State.SUCCEEDED) {
                loading = false;
                pageLoaded = true;
                engine.executeScript("window.scrollTo(0, " + scrollPosition + ")");
                showPaletteBackground();
                markCursorLine();
                loadWaitingPage();
            } else if (newState == Worker.State.FAILED || newState == Worker.State.CANCELLED) {
                loading = false; // keep the old page, but do not block the next one
                loadWaitingPage();
            }
        });
    }

    Node node() {
        return holder;
    }

    /** The first size at once; later ones after they settled. */
    private void sizeChanged() {
        if (webView.getWidth() <= 0 || webView.getHeight() <= 0) {
            fitPage();
        } else {
            settle.playFromStart();
        }
    }

    /** Gives the page view the size of the preview; the pages are scaled down to fit its width. */
    private void fitPage() {
        double width = holder.getWidth();
        webView.resize(width, holder.getHeight());
        webView.setZoom(Math.min(1, width / PAGE_WIDTH_WITH_MARGIN));
    }

    /**
     * The pages lie on the palette's color (spec, 4.10); they stay white like paper. Set in the loaded page, so a
     * new palette does not need a new page.
     */
    private void showPaletteBackground() {
        Palette palette = Theme.palette();
        if (palette != null) {
            engine.executeScript("document.body.style.background = '"
                    + Palette.hex(palette.previewBackground()) + "'");
        }
    }

    /** Shows a new version of the page, at the same scroll position as the old one. */
    void show(String html) {
        if (loading) {
            waitingHtml = html;
            return;
        }
        if (pageLoaded) {
            scrollPosition = ((Number) engine.executeScript("window.scrollY")).doubleValue();
        }
        pageLoaded = false;
        loading = true;
        engine.loadContent(html);
    }

    private void loadWaitingPage() {
        if (waitingHtml != null) {
            String html = waitingHtml;
            waitingHtml = null;
            show(html);
        }
    }

    /** Marks the line of the editor's cursor (counted from 0) and scrolls to it if it is not visible. */
    void followLine(int lineNr) {
        cursorLine = lineNr;
        if (pageLoaded) {
            markCursorLine();
        }
    }

    private void markCursorLine() {
        engine.executeScript("fountainizerFollowLine(" + cursorLine + ")"); // defined in preview.js
    }
}
