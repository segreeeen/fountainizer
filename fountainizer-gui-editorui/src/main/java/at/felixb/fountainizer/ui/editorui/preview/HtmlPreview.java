package at.felixb.fountainizer.ui.editorui.preview;

import at.felixb.fountainizer.ui.editorui.preview.PreviewDocument;
import at.felixb.fountainizer.ui.editorui.settings.EditorHome;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.concurrent.Worker;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.util.Duration;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * Shows the HTML preview of a script ({@link PreviewDocument}) and marks the line of the editor's cursor in it.
 * <p>
 * Every change of the text loads a new page; the scroll position is kept. While a page is loading, only the newest
 * of the pages that arrive meanwhile is loaded after it, so fast typing does not pile up work. The pages are scaled
 * down to fit the width of the preview.
 */
public final class HtmlPreview {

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

    public HtmlPreview() {
        engine.setUserDataDirectory(EditorHome.webData().toFile());
        webView.setContextMenuEnabled(false);
        listenToTheUser();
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

    public Node node() {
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
        showScrollBars(); // as wide as before at the new zoom
    }

    /**
     * The pages lie on the palette's color; they stay white like paper. Set in the loaded page, so a
     * new palette does not need a new page; the scroll bars are made anew for their new colors.
     */
    private void showPaletteBackground() {
        Palette palette = Theme.palette();
        if (palette == null) {
            return;
        }
        engine.executeScript("document.body.style.background = '" + Palette.hex(palette.previewBackground()) + "'");
        showScrollBars();
    }

    /** Gives the page's scroll bars the colors and width they have now; WebKit makes them anew for it. */
    private void showScrollBars() {
        Palette palette = Theme.palette();
        if (palette == null || !pageLoaded) {
            return;
        }
        String css = scrollBarCss(palette);
        engine.executeScript("var style = document.getElementById('" + SCROLL_BARS_ID + "');"
                + "if (style && style.textContent != '" + css + "') {"
                + " style.textContent = '" + css + "';"
                + " document.documentElement.style.overflow = 'hidden'; document.body.offsetHeight;"
                + " document.documentElement.style.overflow = ''; }");
    }

    private static final String SCROLL_BARS_ID = "fe-scroll-bars";

    /**
     * The scroll bars of the page as those of the window (flat.css): as wide, a rounded thumb on a clear track, no
     * arrows, the accent while dragged. The page is zoomed to fit the preview, and its scroll bars with it: their
     * sizes are divided by the zoom. WebKit takes them only if they are there when the page is laid out.
     */
    private String scrollBarCss(Palette palette) {
        double zoom = webView.getZoom() > 0 ? webView.getZoom() : 1;
        String width = cssPx(windowScrollBarWidth() / zoom);
        String thumb = "border: " + cssPx(THUMB_INSET / zoom) + " solid transparent; background-clip: padding-box;"
                + " border-radius: " + cssPx((THUMB_RADIUS + THUMB_INSET) / zoom) + ";";
        return "::-webkit-scrollbar { width: " + width + "; height: " + width + "; background: transparent; }"
                + " ::-webkit-scrollbar-track, ::-webkit-scrollbar-corner { background: transparent; }"
                + " ::-webkit-scrollbar-button { display: none; }"
                + " ::-webkit-scrollbar-thumb { background-color: " + Palette.hex(palette.scrollThumb(false)) + "; "
                + thumb + " }"
                + " ::-webkit-scrollbar-thumb:hover { background-color: " + Palette.hex(palette.scrollThumb(true))
                + "; }"
                + " ::-webkit-scrollbar-thumb:active { background-color: "
                + Palette.hex(palette.color(PaletteRole.ACCENT)) + "; }";
    }

    /** Inset and radius of the thumb, in px, as in flat.css. */
    private static final double THUMB_INSET = 2;
    private static final double THUMB_RADIUS = 4;
    /** If no scroll bar of the window can be measured. */
    private static final double DEFAULT_SCROLL_BAR_WIDTH = 16;

    /** How wide a vertical scroll bar of the window is (Palette: the padding of its buttons). */
    private double windowScrollBarWidth() {
        return Optional.ofNullable(holder.getScene())
                .flatMap(scene -> scene.getRoot().lookupAll(".scroll-bar").stream()
                        .filter(node -> node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL
                                && bar.getWidth() > 0)
                        .map(bar -> ((ScrollBar) bar).getWidth())
                        .findFirst())
                .orElse(DEFAULT_SCROLL_BAR_WIDTH);
    }

    private static String cssPx(double px) {
        return String.format(Locale.ROOT, "%.2fpx", px);
    }

    /** {@code html} with the scroll bars of the palette in its head. */
    private String withScrollBars(String html) {
        Palette palette = Theme.palette();
        if (palette == null) {
            return html;
        }
        String style = "<style id=\"" + SCROLL_BARS_ID + "\">" + scrollBarCss(palette) + "</style>";
        int headEnd = html.indexOf("</head>");
        return headEnd < 0 ? style + html : html.substring(0, headEnd) + style + html.substring(headEnd);
    }

    /** Shows a new version of the page, at the same scroll position as the old one. */
    public void show(String html) {
        if (loading) {
            waitingHtml = html;
            return;
        }
        if (pageLoaded) {
            scrollPosition = ((Number) engine.executeScript("window.scrollY")).doubleValue();
        }
        pageLoaded = false;
        loading = true;
        engine.loadContent(withScrollBars(html));
    }

    private void loadWaitingPage() {
        if (waitingHtml != null) {
            String html = waitingHtml;
            waitingHtml = null;
            show(html);
        }
    }

    /** Marks the line of the editor's cursor (counted from 0) and scrolls to it if it is not visible. */
    public void followLine(int lineNr) {
        cursorLine = lineNr;
        if (pageLoaded) {
            markCursorLine();
        }
    }

    /** Where the user's own scrolling of the page goes: the editor's line at its top. */
    private DoubleConsumer scrolledByUser = line -> { };
    /** Where a click on a line of the script goes. */
    private IntConsumer lineClicked = line -> { };
    private boolean reportPending;

    /** {@code listener} gets the editor's line (with a fraction) at the top when the user scrolls the page. */
    public void onScrolledByUser(DoubleConsumer listener) {
        scrolledByUser = listener;
    }

    /** {@code listener} gets the editor's line of what is clicked in the page, not on title or character page. */
    public void onLineClicked(IntConsumer listener) {
        lineClicked = listener;
    }

    /** The wheel, the scroll bar, the keys: after WebKit has scrolled, the new place goes to the editor. */
    private void listenToTheUser() {
        webView.addEventFilter(ScrollEvent.SCROLL, event -> reportScrollLater());
        webView.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> reportScrollLater());
        webView.addEventFilter(KeyEvent.KEY_PRESSED, event -> reportScrollLater());
        webView.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.getButton() != MouseButton.PRIMARY || !event.isStillSincePress()
                    || !pageLoaded) {
                return; // a drag, e.g. to mark text, goes nowhere
            }
            double zoom = webView.getZoom() > 0 ? webView.getZoom() : 1;
            Object line = engine.executeScript(String.format(Locale.ROOT, "fountainizerLineAt(%.1f, %.1f)",
                    event.getX() / zoom, event.getY() / zoom));
            if (line instanceof Number number && number.intValue() >= 0) {
                lineClicked.accept(number.intValue());
            }
        });
    }

    private void reportScrollLater() {
        if (!reportPending) {
            reportPending = true;
            Platform.runLater(() -> {
                reportPending = false;
                if (pageLoaded && engine.executeScript("fountainizerTopLine()") instanceof Number line) {
                    scrolledByUser.accept(line.doubleValue());
                }
            });
        }
    }

    /** Scrolls the page so that the editor's line (with a fraction) is at its top. */
    public void scrollToLine(double line) {
        if (pageLoaded) {
            engine.executeScript(String.format(Locale.ROOT, "fountainizerScrollToLine(%.3f)", line));
        }
    }

    private void markCursorLine() {
        engine.executeScript("fountainizerFollowLine(" + cursorLine + ")"); // defined in preview.js
    }
}
