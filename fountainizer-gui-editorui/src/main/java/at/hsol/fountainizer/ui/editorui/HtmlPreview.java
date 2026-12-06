package at.hsol.fountainizer.ui.editorui;

import javafx.concurrent.Worker;
import javafx.scene.Node;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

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

    private final WebView webView = new WebView();
    private final WebEngine engine = webView.getEngine();

    private boolean pageLoaded = false;
    private boolean loading = false;
    /** The newest page that arrived while another one was loading, or null. */
    private String waitingHtml = null;
    private double scrollPosition = 0;
    private int cursorLine = 0;

    HtmlPreview() {
        webView.setContextMenuEnabled(false);
        webView.widthProperty().addListener((observable, oldWidth, newWidth) ->
                webView.setZoom(Math.min(1, newWidth.doubleValue() / PAGE_WIDTH_WITH_MARGIN)));
        engine.getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
            if (newState == Worker.State.SUCCEEDED) {
                loading = false;
                pageLoaded = true;
                engine.executeScript("window.scrollTo(0, " + scrollPosition + ")");
                markCursorLine();
                loadWaitingPage();
            } else if (newState == Worker.State.FAILED || newState == Worker.State.CANCELLED) {
                loading = false; // keep the old page, but do not block the next one
                loadWaitingPage();
            }
        });
    }

    Node node() {
        return webView;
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
