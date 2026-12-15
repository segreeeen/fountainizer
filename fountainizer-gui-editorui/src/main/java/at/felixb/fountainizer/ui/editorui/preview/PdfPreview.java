package at.felixb.fountainizer.ui.editorui.preview;

import at.felixb.fountainizer.ui.editorui.preview.PdfPreviewDocument;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import org.fxmisc.flowless.Cell;
import org.fxmisc.flowless.VirtualFlow;
import org.fxmisc.flowless.VirtualizedScrollPane;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

/**
 * Shows the PDF of a script page by page. The PDF is made in the background, so typing never waits for it.
 * <p>
 * Only the pages that are visible are rendered (a long script has more than 150 pages). A new version of the PDF
 * keeps the scroll position. While a PDF is being made, newer requests win: an older result that arrives later is
 * dropped.
 */
public final class PdfPreview {

    private static final System.Logger LOG = System.getLogger(PdfPreview.class.getName());

    /** A little sharper than the screen (96 dpi), so text stays crisp when the page is scaled to the width. */
    private static final float RENDER_DPI = 120;
    private static final double SCREEN_DPI = 96;
    private static final double PAGE_MARGIN = 16;
    private static final String STYLE_CLASS = "pdf-preview";

    private final ExecutorService pdfMaker = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "pdf-preview");
        thread.setDaemon(true); // must not keep the application running
        return thread;
    });

    private final ObservableList<Integer> pageIndexes = FXCollections.observableArrayList();
    private final VirtualFlow<Integer, Cell<Integer, Node>> pages =
            VirtualFlow.createVertical(pageIndexes, this::pageCell);
    private final VirtualizedScrollPane<VirtualFlow<Integer, Cell<Integer, Node>>> node =
            new VirtualizedScrollPane<>(pages);

    /** The document whose pages are shown; only used on the FX thread. */
    private PdfPreviewDocument document;
    /** Counts the requests; only the result of the newest one is shown. */
    private long newestRequest = 0;

    public PdfPreview() {
        node.getStyleClass().add(STYLE_CLASS);
    }

    public Node node() {
        return node;
    }

    /**
     * Makes the PDF of the text in the background and shows it when it is ready; {@code scriptName} is the name in
     * the header of the pages where the script has no title, null for none.
     */
    public void show(String text, String scriptName) {
        long request = ++newestRequest;
        CompletableFuture.supplyAsync(() -> makeDocument(text, scriptName), pdfMaker)
                .whenCompleteAsync((newDocument, error) -> {
                    if (error != null) {
                        LOG.log(System.Logger.Level.WARNING, "The PDF preview could not be made", error);
                    } else if (request != newestRequest) {
                        closeQuietly(newDocument); // a newer request is on its way
                    } else {
                        replaceDocument(newDocument);
                    }
                }, Platform::runLater);
    }

    /** Stops making PDFs and frees the shown one; the preview is not used any more. */
    public void close() {
        pdfMaker.shutdownNow();
        newestRequest++; // a PDF that is still on its way is dropped
        pageIndexes.clear();
        if (document != null) {
            closeQuietly(document);
            document = null;
        }
    }

    private static PdfPreviewDocument makeDocument(String text, String scriptName) {
        try {
            return PdfPreviewDocument.of(text, scriptName);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void replaceDocument(PdfPreviewDocument newDocument) {
        ScrollPosition position = scrollPosition();
        PdfPreviewDocument oldDocument = document;
        document = newDocument;
        pageIndexes.setAll(IntStream.range(0, newDocument.pageCount()).boxed().toList()); // new cells, new pages
        pages.showAtOffset(Math.min(position.firstPage(), newDocument.pageCount() - 1), position.offset());
        if (oldDocument != null) {
            closeQuietly(oldDocument);
        }
    }

    /** The first visible page and how far it is scrolled out at the top (a negative offset). */
    private record ScrollPosition(int firstPage, double offset) {
    }

    private ScrollPosition scrollPosition() {
        if (pageIndexes.isEmpty() || pages.visibleCells().isEmpty()) {
            return new ScrollPosition(0, 0);
        }
        int firstPage = pages.getFirstVisibleIndex();
        double offset = pages.getCellIfVisible(firstPage).map(cell -> cell.getNode().getLayoutY()).orElse(0.0);
        return new ScrollPosition(firstPage, offset);
    }

    /** One page: rendered when the cell is created, which happens when the page becomes visible. */
    private Cell<Integer, Node> pageCell(Integer pageIndex) {
        ImageView view = new ImageView(renderPage(pageIndex));
        view.setPreserveRatio(true);
        view.setSmooth(true);
        double naturalWidth = view.getImage().getWidth() * SCREEN_DPI / RENDER_DPI;
        view.fitWidthProperty().bind(Bindings.min(naturalWidth, pages.widthProperty().subtract(2 * PAGE_MARGIN)));

        StackPane page = new StackPane(view);
        page.setPadding(new Insets(PAGE_MARGIN));
        page.getStyleClass().add("pdf-page");
        return Cell.wrapNode(page);
    }

    private Image renderPage(int pageIndex) {
        try {
            return toFxImage(document.renderPage(pageIndex, RENDER_DPI));
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "Page " + (pageIndex + 1) + " could not be rendered", e);
            return new WritableImage(1, 1);
        }
    }

    /** Copies the pixels; javafx.swing (SwingFXUtils) is not needed for that. */
    private static Image toFxImage(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int[] argb = image.getRGB(0, 0, width, height, null, 0, width);
        WritableImage fxImage = new WritableImage(width, height);
        fxImage.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
        return fxImage;
    }

    private static void closeQuietly(PdfPreviewDocument document) {
        try {
            document.close();
        } catch (IOException e) {
            // nothing is lost: the document was only read, and it is not used any more
            LOG.log(System.Logger.Level.DEBUG, "Closing an old PDF preview failed", e);
        }
    }
}
