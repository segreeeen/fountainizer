package at.felixb.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The web pages of plugins: which files are served, and what goes into an HTML page. */
class PluginPagesTest {

    private static Optional<byte[]> files(String path) {
        return Optional.ofNullable(Map.of(
                "web/page.html", "<!DOCTYPE html><html><head><title>T</title></head><body>B</body></html>",
                "web/style.css", "body{}").get(path)).map(text -> text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void pathsStayAtThePluginsFiles() {
        assertEquals(Optional.of("web/chart.html"), PluginPages.path("/web/chart.html"));
        assertEquals(Optional.of("web/a b.css"), PluginPages.path("/web/a%20b.css"));
        assertEquals(Optional.of("web/a+b.css"), PluginPages.path("/web/a+b.css"));
        assertEquals(Optional.empty(), PluginPages.path("/web/../secret.txt"));
        assertEquals(Optional.empty(), PluginPages.path("/web/%2e%2e/secret.txt"));
        assertEquals(Optional.empty(), PluginPages.path("/web/"), "a folder");
        assertEquals(Optional.empty(), PluginPages.path("//etc/passwd"));
        assertEquals(Optional.empty(), PluginPages.path("/web\\x.html".replace("\\", "%5C")));
    }

    @Test
    void filesAreServedWithTheirTypeAndPagesWithTheHeader() {
        PluginPages.serve("pages-test", PluginPagesTest::files, false);
        PluginPages.Page css = PluginPages.page("fountainizer-plugin://pages-test/web/style.css").orElseThrow();
        assertEquals("text/css; charset=utf-8", css.contentType());
        assertEquals("body{}", new String(css.bytes(), StandardCharsets.UTF_8));

        String html = new String(PluginPages.page("fountainizer-plugin://pages-test/web/page.html").orElseThrow()
                .bytes(), StandardCharsets.UTF_8);
        assertTrue(html.startsWith("<!DOCTYPE html><html><head><meta http-equiv=\"Content-Security-Policy\""), html);
        assertTrue(html.contains("<title>T</title>"));
        assertTrue(html.contains("window.fountainizer"));

        assertEquals(Optional.empty(), PluginPages.page("fountainizer-plugin://pages-test/web/missing.css"));
        assertEquals(Optional.empty(), PluginPages.page("fountainizer-plugin://other-plugin/web/style.css"));
    }

    @Test
    void htmlAsTextIsServedUntilItIsForgotten() {
        PluginPages.serve("pages-inline", path -> Optional.empty(), false);
        String path = PluginPages.serveHtml("pages-inline", "<p>Hallo</p>");
        String address = PluginPages.address("pages-inline", path);
        String html = new String(PluginPages.page(address).orElseThrow().bytes(), StandardCharsets.UTF_8);
        assertTrue(html.startsWith("<meta"), "without a head, the header comes first");
        assertTrue(html.endsWith("<p>Hallo</p>"));
        PluginPages.forget("pages-inline", path);
        assertEquals(Optional.empty(), PluginPages.page(address));
    }

    @Test
    void theHeaderGoesIntoTheHead() {
        assertEquals("<html lang=\"de\"><HEAD class=\"x\">H<title>", PluginPages.withHeader(
                "<html lang=\"de\"><HEAD class=\"x\"><title>", "H"));
        assertEquals("<html><head>H</head><body>", PluginPages.withHeader("<html><body>", "H"));
        assertEquals("<!doctype html>H<p>", PluginPages.withHeader("<!doctype html><p>", "H"));
        assertEquals("<html><header>x</header>", PluginPages.withHeader("<html><header>x</header>", "")
                .replace("<head></head>", ""), "<header> is not the head");
    }

    @Test
    void thePolicyAllowsTheNetOnlyWithThePermission() {
        String base = PluginPages.base("gallery");
        assertEquals("default-src fountainizer-plugin://gallery 'unsafe-inline' 'unsafe-eval' data: blob:",
                PluginPages.policy(base, false));
        assertTrue(PluginPages.policy(base, true).endsWith(" https:"));
    }

    @Test
    void textBecomesAStringOfJavaScript() {
        assertEquals("\"a\\\"b\\\\c\\n\\u003c/script>\\u2028\"",
                PluginPages.jsString("a\"b\\c\n</script> "));
    }

    @Test
    void aPageStaysAtItsPlace() {
        String base = PluginPages.base("gallery");
        assertTrue(PluginPages.staysAt(base, "fountainizer-plugin://gallery/web/other.html#x"));
        assertTrue(PluginPages.staysAt(base, "about:blank"));
        assertFalse(PluginPages.staysAt(base, "fountainizer-plugin://other/web/page.html"));
        assertFalse(PluginPages.staysAt(base, "https://example.org/"));
        assertFalse(PluginPages.staysAt(base, "file:///etc/passwd"));
        String net = PluginPages.baseOfUrl("https://example.org:8443/app/index.html");
        assertEquals("https://example.org:8443/", net);
        assertTrue(PluginPages.staysAt(net, "https://example.org:8443/app/other"));
        assertFalse(PluginPages.staysAt(net, "https://example.org.evil.com/"));
    }

    @Test
    void onlyAddressesOfTheNetAreOpenedElsewhere() {
        assertTrue(WebNode.address("https://example.org/a").isPresent());
        assertTrue(WebNode.address("mailto:a@example.org").isPresent());
        assertFalse(WebNode.address("file:///etc/passwd").isPresent());
        assertFalse(WebNode.address("fountainizer-plugin://other/x.html").isPresent());
        assertFalse(WebNode.address("not an address").isPresent());
    }
}
