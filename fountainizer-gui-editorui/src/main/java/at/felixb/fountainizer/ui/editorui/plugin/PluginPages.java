package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Serves the web pages of plugins under the address {@code fountainizer-plugin://<plugin>/<path>}: the files of the
 * plugin's JAR and HTML the plugin gave as text. Into every HTML page it puts, at the top of its head, a content
 * security policy that lets it load only the plugin's files (and, with the permission {@code network}, addresses
 * over {@code https}), the colors of the palette as CSS variables, and the script of the bridge
 * ({@code window.fountainizer}).
 * <p>
 * The WebView loads these addresses through {@link PluginPageProvider}, on threads of its own; everything here is
 * safe on every thread.
 */
final class PluginPages {

    static final String SCHEME = "fountainizer-plugin";
    /** The id of the element with the palette, in the served head and when the palette changes. */
    static final String PALETTE_ID = "fountainizer-palette";
    /** The message of a prompt by which the bridge sends a message to the plugin. */
    static final String POST = "\u0000fountainizer-post";
    /** The message of a prompt by which the bridge asks to open an address elsewhere. */
    static final String OPEN = "\u0000fountainizer-open";
    /** The folder of the HTML that plugins gave as text; no JAR has a folder with this name. */
    private static final String INLINE = "~inline/";
    private static final Pattern HEAD = Pattern.compile("<head(\\s[^>]*)?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML = Pattern.compile("<html(\\s[^>]*)?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCTYPE = Pattern.compile("<!doctype[^>]*>", Pattern.CASE_INSENSITIVE);

    private static final Map<String, Site> SITES = new ConcurrentHashMap<>();
    private static volatile String paletteCss = "";

    private PluginPages() {
    }

    /**
     * The files of one plugin.
     *
     * @param files   the bytes of a file of the plugin's JAR by its path, if there is one
     * @param network whether the plugin has the permission {@code network}
     * @param inline  the HTML the plugin gave as text, by its path
     */
    private record Site(Function<String, Optional<byte[]>> files, boolean network, Map<String, String> inline) {
    }

    /** A file as it is served. */
    record Page(byte[] bytes, String contentType) {
    }

    /** Serves the files of the plugin {@code pluginId} from now on, in place of what was served for it before. */
    static void serve(String pluginId, Function<String, Optional<byte[]>> files, boolean network) {
        SITES.compute(pluginId, (id, old) -> new Site(files, network,
                old == null ? new ConcurrentHashMap<>() : old.inline()));
    }

    /** Serves {@code html} of the plugin {@code pluginId}; returns its path, until {@link #forget} is called. */
    static String serveHtml(String pluginId, String html) {
        Site site = SITES.get(pluginId);
        if (site == null) {
            throw new IllegalStateException("The files of " + pluginId + " are not served");
        }
        String path = INLINE + UUID.randomUUID() + ".html";
        site.inline().put(path, html);
        return path;
    }

    /** Stops serving the HTML at {@code path} of the plugin {@code pluginId}. */
    static void forget(String pluginId, String path) {
        Site site = SITES.get(pluginId);
        if (site != null) {
            site.inline().remove(path);
        }
    }

    /** Puts the colors of {@code palette} and the font into every page served from now on. */
    static void usePalette(Palette palette, String fontFamily, double fontSize) {
        paletteCss = paletteCss(palette, fontFamily, fontSize);
    }

    static String paletteCss() {
        return paletteCss;
    }

    /** The address of the file {@code path} of the plugin {@code pluginId}. */
    static String address(String pluginId, String path) {
        return SCHEME + "://" + pluginId + "/" + path;
    }

    /** The start of every address of the plugin {@code pluginId}. */
    static String base(String pluginId) {
        return SCHEME + "://" + pluginId + "/";
    }

    /** The file at {@code address}, if it is the address of a file a plugin has. */
    static Optional<Page> page(String address) {
        URI uri;
        try {
            uri = new URI(address);
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
        if (!SCHEME.equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            return Optional.empty();
        }
        Site site = SITES.get(uri.getHost());
        Optional<String> path = path(uri.getRawPath());
        if (site == null || path.isEmpty()) {
            return Optional.empty();
        }
        String type = contentType(path.get());
        Optional<byte[]> bytes = path.get().startsWith(INLINE)
                ? Optional.ofNullable(site.inline().get(path.get())).map(html -> html.getBytes(StandardCharsets.UTF_8))
                : site.files().apply(path.get());
        if (bytes.isEmpty()) {
            return Optional.empty();
        }
        if (type.startsWith("text/html")) {
            String html = new String(bytes.get(), StandardCharsets.UTF_8);
            String header = header(base(uri.getHost()), site.network(), paletteCss);
            return Optional.of(new Page(withHeader(html, header).getBytes(StandardCharsets.UTF_8), type));
        }
        return Optional.of(new Page(bytes.get(), type));
    }

    /**
     * The path of a file from the raw path of an address, such as {@code web/chart.html} from
     * {@code /web/chart.html}; empty if it leaves the plugin's files or names a folder.
     */
    static Optional<String> path(String rawPath) {
        if (rawPath == null || !rawPath.startsWith("/")) {
            return Optional.empty();
        }
        String path;
        try {
            path = URLDecoder.decode(rawPath.substring(1).replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        if (path.isEmpty() || path.contains("\\") || path.indexOf('\0') >= 0) {
            return Optional.empty();
        }
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) {
                return Optional.empty();
            }
        }
        return Optional.of(path);
    }

    /** The content type of a file by the ending of its name. */
    static String contentType(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        String ending = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : "";
        return switch (ending) {
            case "html", "htm" -> "text/html; charset=utf-8";
            case "css" -> "text/css; charset=utf-8";
            case "js", "mjs" -> "text/javascript; charset=utf-8";
            case "json" -> "application/json; charset=utf-8";
            case "txt" -> "text/plain; charset=utf-8";
            case "svg" -> "image/svg+xml";
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "ico" -> "image/x-icon";
            case "woff" -> "font/woff";
            case "woff2" -> "font/woff2";
            case "ttf" -> "font/ttf";
            case "otf" -> "font/otf";
            default -> "application/octet-stream";
        };
    }

    // ---- What goes into a page ----

    /** {@code html} with {@code header} at the top of its head, or where the head would start. */
    static String withHeader(String html, String header) {
        Matcher head = HEAD.matcher(html);
        if (head.find()) {
            return html.substring(0, head.end()) + header + html.substring(head.end());
        }
        Matcher root = HTML.matcher(html);
        if (root.find()) {
            return html.substring(0, root.end()) + "<head>" + header + "</head>" + html.substring(root.end());
        }
        Matcher doctype = DOCTYPE.matcher(html);
        int at = doctype.lookingAt() ? doctype.end() : 0;
        return html.substring(0, at) + header + html.substring(at);
    }

    /** What goes at the top of the head of a page whose addresses start with {@code base}. */
    static String header(String base, boolean network, String paletteCss) {
        return "<meta http-equiv=\"Content-Security-Policy\" content=\"" + policy(base, network) + "\">"
                + "<style id=\"" + PALETTE_ID + "\">" + paletteCss + "</style>"
                + "<script>" + bridgeScript(base) + "</script>";
    }

    /** The content security policy of a page of a plugin: its own files, and the net only with the permission. */
    static String policy(String base, boolean network) {
        String own = base.substring(0, base.length() - 1); // the scheme and the plugin, without the last slash
        return "default-src " + own + " 'unsafe-inline' 'unsafe-eval' data: blob:" + (network ? " https:" : "");
    }

    /** The colors of {@code palette} and the font as CSS variables of the page's root. */
    static String paletteCss(Palette palette, String fontFamily, double fontSize) {
        StringBuilder css = new StringBuilder(":root{");
        if (palette != null) {
            for (PaletteRole role : PaletteRole.values()) {
                css.append("--fz-").append(role.key()).append(':').append(Palette.hex(palette.color(role)))
                        .append(';');
            }
            css.append("--fz-text:").append(Palette.hex(palette.color(PaletteRole.UI_TEXT))).append(';');
            css.append("--fz-background:").append(Palette.hex(palette.color(PaletteRole.WINDOW_BACKGROUND)))
                    .append(';');
            css.append("color-scheme:").append(palette.isDark() ? "dark" : "light").append(';');
        }
        css.append("--fz-font-family:\"").append(fontFamily.replaceAll("[\"\\\\<>;{}]", "")).append("\",sans-serif;");
        css.append(String.format(Locale.ROOT, "--fz-font-size:%.1fpx;", fontSize));
        return css.append('}').toString();
    }

    /**
     * The script of the bridge for a page whose addresses start with {@code base}. It makes
     * {@code window.fountainizer} with {@code post} and {@code onMessage}; messages to the page wait until it set up
     * {@code onMessage}. It sends through {@code window.prompt} with a marked message, so no Java object is in the
     * page. A click on a link to another place asks the editor to open it in the browser.
     */
    static String bridgeScript(String base) {
        return "(function(){"
                + "var ask=window.prompt.bind(window),handlers=[],waiting=[],base=" + jsString(base) + ";"
                + "function deliver(text){if(handlers.length===0){waiting.push(text);return;}"
                + "handlers.slice().forEach(function(fn){try{fn(text);}catch(e){setTimeout(function(){throw e;});}});}"
                + "window.fountainizer=Object.freeze({"
                + "post:function(text){ask(" + jsString(POST) + ",String(text));},"
                + "onMessage:function(fn){if(typeof fn!=='function'){throw new TypeError("
                + "'fountainizer.onMessage takes a function');}handlers.push(fn);"
                + "var queued=waiting;waiting=[];queued.forEach(deliver);}});"
                + "Object.defineProperty(window,'__fountainizerReceive',{value:deliver});"
                + "document.addEventListener('click',function(event){"
                + "var link=event.target&&event.target.closest?event.target.closest('a[href]'):null;"
                + "if(!link||event.defaultPrevented){return;}var to=link.href;"
                + "if(/^javascript:/i.test(to)||(to.indexOf(base)===0&&link.target!=='_blank')){return;}"
                + "event.preventDefault();ask(" + jsString(OPEN) + ",to);},true);"
                + "})();";
    }

    /** {@code text} as a string of JavaScript, in quotes. */
    static String jsString(String text) {
        StringBuilder js = new StringBuilder(text.length() + 2).append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> js.append("\\\"");
                case '\\' -> js.append("\\\\");
                case '\n' -> js.append("\\n");
                case '\r' -> js.append("\\r");
                case '\t' -> js.append("\\t");
                case '<' -> js.append("\\u003c"); // no </script> inside a script
                default -> {
                    if (c < 0x20 || c == ' ' || c == ' ') {
                        js.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        js.append(c);
                    }
                }
            }
        }
        return js.append('"').toString();
    }

    /** Whether {@code location} is a place a page whose addresses start with {@code base} may go to. */
    static boolean staysAt(String base, String location) {
        return location == null || location.isEmpty() || location.equals("about:blank")
                || location.regionMatches(true, 0, base, 0, base.length());
    }

    /** The start of every address of the page at {@code address} on the net: its scheme, host and port. */
    static String baseOfUrl(String address) {
        URI uri = URI.create(address);
        return uri.getScheme().toLowerCase(Locale.ROOT) + "://" + uri.getRawAuthority() + "/";
    }

    // ---- Loading ----

    /** Opens the addresses of {@link #SCHEME}. */
    static final class Handler extends URLStreamHandler {

        @Override
        protected URLConnection openConnection(URL url) {
            return new PageConnection(url);
        }
    }

    /** A file of a plugin, read when it is connected. */
    private static final class PageConnection extends URLConnection {

        private Page page;

        PageConnection(URL url) {
            super(url);
        }

        @Override
        public void connect() throws IOException {
            if (page == null) {
                page = page(url.toString()).orElseThrow(() -> new FileNotFoundException(url.toString()));
                connected = true;
            }
        }

        @Override
        public InputStream getInputStream() throws IOException {
            connect();
            return new ByteArrayInputStream(page.bytes());
        }

        @Override
        public String getContentType() {
            try {
                connect();
                return page.contentType();
            } catch (IOException e) {
                return null;
            }
        }

        @Override
        public long getContentLengthLong() {
            try {
                connect();
                return page.bytes().length;
            } catch (IOException e) {
                return -1;
            }
        }
    }
}
