package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.component.Web;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A web page of a plugin in a real WebView: its files, the bridge both ways, its colors and its limits. */
class WebNodeTest {

    private static final String PLUGIN = "web-test";

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        Platform.setImplicitExit(false);
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        CompletableFuture<T> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                done.complete(action.call());
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        return done.get(10, TimeUnit.SECONDS);
    }

    private static void waitFor(BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!fx(condition::getAsBoolean)) {
            if (System.nanoTime() > end) {
                throw new AssertionError("did not happen in time");
            }
            Thread.sleep(20);
        }
    }

    private static Object script(WebNode node, String script) throws Exception {
        return fx(() -> node.engine().executeScript(script));
    }

    private static void serve(Map<String, String> files) {
        PluginPages.serve(PLUGIN, path -> Optional.ofNullable(files.get(path))
                .map(text -> text.getBytes(StandardCharsets.UTF_8)), false);
    }

    @Test
    void messagesGoBothWaysAndWaitForThePage() throws Exception {
        serve(Map.of("web/page.html", """
                <!DOCTYPE html><html><head><link rel="stylesheet" href="style.css"></head>
                <body><script>
                fountainizer.onMessage(function (text) { fountainizer.post('echo:' + text); });
                fountainizer.post('ready');
                </script></body></html>""",
                "web/style.css", "body { margin: 7px; }"));
        BlockingQueue<String> got = new LinkedBlockingQueue<>();
        Web web = Web.builder("web/page.html").onMessage(got::add).build();
        web.post("early"); // nobody shows the page yet: lost
        WebNode node = fx(() -> new WebNode(PLUGIN, "Web-Test", "Seite", web, Runnable::run, uri -> { }));
        web.post("while loading");
        assertEquals("ready", got.poll(10, TimeUnit.SECONDS));
        assertEquals("echo:while loading", got.poll(10, TimeUnit.SECONDS));
        web.post("{\"scenes\": 42}");
        assertEquals("echo:{\"scenes\": 42}", got.poll(10, TimeUnit.SECONDS));
        assertEquals("7px", script(node, "getComputedStyle(document.body).marginTop"), "the CSS next to it loaded");
        fx(() -> {
            node.close();
            return null;
        });
        web.post("after close");
        assertEquals(null, got.poll(300, TimeUnit.MILLISECONDS));
    }

    @Test
    void thePageHasThePaletteAndNoFilesOfTheComputer(@org.junit.jupiter.api.io.TempDir Path folder)
            throws Exception {
        Path secret = folder.resolve("secret.css");
        Files.writeString(secret, "body { margin: 9px; }");
        serve(Map.of("web/page.html", "<html><head><link rel=\"stylesheet\" href=\"" + secret.toUri()
                + "\"></head><body></body></html>"));
        List<Palette> palettes = Palettes.builtIn();
        fx(() -> {
            Theme.use(palettes.getFirst());
            return null;
        });
        Web web = Web.builder("web/page.html").build();
        WebNode node = fx(() -> new WebNode(PLUGIN, "Web-Test", "Seite", web, Runnable::run, uri -> { }));
        waitFor(node::isLoaded);
        String accent = "getComputedStyle(document.documentElement).getPropertyValue('--fz-editor-background').trim()";
        assertEquals(Palette.hex(palettes.getFirst().color(PaletteRole.EDITOR_BACKGROUND)), script(node, accent),
                "the colors are there when the page loads");
        Palette other = palettes.stream().filter(palette -> !palette.color(PaletteRole.EDITOR_BACKGROUND)
                .equals(palettes.getFirst().color(PaletteRole.EDITOR_BACKGROUND))).findFirst().orElseThrow();
        fx(() -> {
            Theme.use(other);
            return null;
        });
        assertEquals(Palette.hex(other.color(PaletteRole.EDITOR_BACKGROUND)), script(node, accent),
                "and change with the palette");
        fx(() -> {
            Theme.use(palettes.getFirst());
            return null;
        });
        assertEquals("8px", script(node, "getComputedStyle(document.body).marginTop"), // the default, not 9px
                "a file of the computer is not loaded");
        fx(() -> {
            node.close();
            return null;
        });
    }

    @Test
    void linksElsewhereAreOfferedAndThePageStays() throws Exception {
        serve(Map.of("web/page.html", """
                <html><body><a id="out" href="https://example.org/x">out</a>
                <a id="in" href="other.html">in</a></body></html>""",
                "web/other.html", "<html><body>other</body></html>"));
        List<URI> offered = new CopyOnWriteArrayList<>();
        Web web = Web.builder("web/page.html").build();
        WebNode node = fx(() -> new WebNode(PLUGIN, "Web-Test", "Seite", web, Runnable::run, offered::add));
        waitFor(node::isLoaded);
        script(node, "document.getElementById('out').click()");
        waitFor(() -> !offered.isEmpty());
        assertEquals(URI.create("https://example.org/x"), offered.getFirst());
        assertEquals("fountainizer-plugin://web-test/web/page.html", fx(() -> node.engine().getLocation()));

        script(node, "location.href = 'https://example.org/y'");
        waitFor(() -> offered.size() == 2);
        assertEquals(URI.create("https://example.org/y"), offered.get(1));
        waitFor(() -> node.isLoaded()
                && "fountainizer-plugin://web-test/web/page.html".equals(node.engine().getLocation()));

        script(node, "document.getElementById('in').click()");
        waitFor(() -> node.isLoaded()
                && "fountainizer-plugin://web-test/web/other.html".equals(node.engine().getLocation()));
        assertEquals(2, offered.size(), "the plugin's own pages are not offered elsewhere");
        fx(() -> {
            node.close();
            return null;
        });
    }

    @Test
    void htmlAsTextHasTheBridgeToo() throws Exception {
        serve(Map.of());
        BlockingQueue<String> got = new LinkedBlockingQueue<>();
        Web web = Web.html("<p>hi</p><script>fountainizer.post(document.querySelector('p').textContent)</script>")
                .onMessage(got::add).build();
        WebNode node = fx(() -> new WebNode(PLUGIN, "Web-Test", "Seite", web, Runnable::run, uri -> { }));
        assertEquals("hi", got.poll(10, TimeUnit.SECONDS));
        fx(() -> {
            node.close();
            return null;
        });
    }
}
