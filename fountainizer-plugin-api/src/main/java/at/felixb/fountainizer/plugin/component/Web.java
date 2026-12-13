package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.internal.WebAccess;
import at.felixb.fountainizer.plugin.internal.WebPosts;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A web page with HTML, CSS and JavaScript, such as a chart from a web library. The plugin needs the permission
 * {@code web} for it; without it, the editor shows a note in its place.
 *
 * <pre>{@code
 * Web chart = Web.builder("web/chart.html")
 *         .onMessage(text -> handle(text))
 *         .build();
 * chart.post("{\"scenes\": 42}");
 * }</pre>
 *
 * <ul>
 *   <li><b>Source:</b> a file from the plugin's JAR together with the files next to it ({@link #builder(String)}),
 *   HTML as text ({@link #html(String)}), or a page from the net ({@link #url(String)}, only with the permission
 *   {@code network}).</li>
 *   <li><b>Messages:</b> only text goes between the page and the plugin, JSON is a good choice. In JavaScript,
 *   {@code fountainizer.post(text)} sends a message to the plugin, which gets it in {@code onMessage} on its thread;
 *   {@code fountainizer.onMessage(fn)} receives what the plugin sends with {@link #post(String)}. Messages that come
 *   before the page set up {@code onMessage} wait for it.</li>
 *   <li><b>Look:</b> the page has the colors of the palette as CSS variables, such as {@code --fz-text},
 *   {@code --fz-background}, {@code --fz-accent} or {@code --fz-heading}, and the editor's font as
 *   {@code --fz-font-family} and {@code --fz-font-size}. They change with the palette.</li>
 *   <li><b>Limits:</b> a page from the JAR or from text loads only the plugin's files, and with the permission
 *   {@code network} also addresses on the net over {@code https}. It cannot read files of the computer. Links that
 *   lead elsewhere open in the browser after the user agreed. Pages show no dialogs. JavaScript runs on the editor's
 *   JavaFX thread: an endless loop stops the editor.</li>
 * </ul>
 */
public final class Web implements Component {

    /** Where a page comes from. */
    public enum Kind {
        /** A file of the plugin's JAR. */
        FILE,
        /** HTML given as text. */
        HTML,
        /** An address on the net. */
        URL
    }

    private final Kind kind;
    private final String source;
    private final Consumer<String> onMessage;
    private final WebPosts posts = new WebPosts();

    static {
        WebAccess.use(web -> web.posts); // the editor's way to the messages; plugins do not see it
    }

    private Web(Kind kind, String source, Consumer<String> onMessage) {
        this.kind = kind;
        this.source = source;
        this.onMessage = onMessage;
    }

    /**
     * A page from the file {@code path} of the plugin's JAR, such as {@code web/chart.html}; the page can load the
     * files next to it with relative addresses.
     *
     * @throws IllegalArgumentException if the path is empty, starts with {@code /} or has a part {@code .} or
     *                                  {@code ..}
     */
    public static Builder builder(String path) {
        return new Builder(Kind.FILE, filePath(path));
    }

    /** A page from {@code html}; it can load the files of the plugin's JAR with addresses from the JAR's root. */
    public static Builder html(String html) {
        return new Builder(Kind.HTML, Objects.requireNonNull(html));
    }

    /**
     * The page at {@code address} on the net; the plugin needs the permission {@code network} for it.
     *
     * @throws IllegalArgumentException if it is not an address with {@code https} or {@code http}
     */
    public static Builder url(String address) {
        URI uri;
        try {
            uri = new URI(Objects.requireNonNull(address));
        } catch (java.net.URISyntaxException e) {
            throw new IllegalArgumentException("Not an address: " + address, e);
        }
        if (uri.getHost() == null || !("https".equalsIgnoreCase(uri.getScheme())
                || "http".equalsIgnoreCase(uri.getScheme()))) {
            throw new IllegalArgumentException("A page from the net has an address with https or http, not "
                    + address);
        }
        return new Builder(Kind.URL, address);
    }

    private static String filePath(String path) {
        Objects.requireNonNull(path);
        if (path.isEmpty() || path.startsWith("/") || path.contains("\\")) {
            throw new IllegalArgumentException("A file of the JAR is named from its root, such as web/chart.html, "
                    + "not " + path);
        }
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) {
                throw new IllegalArgumentException("A file of the JAR has no empty part, . or .. in its path: "
                        + path);
            }
        }
        return path;
    }

    /**
     * Sends {@code text} to the JavaScript of every page of this component the editor shows now, in each window. A
     * page that is still loading gets it once it has loaded; a page that is shown later does not get it, so a page
     * usually asks for what it needs when it has loaded. Can be called on every thread.
     */
    public void post(String text) {
        posts.post(Objects.requireNonNull(text));
    }

    /** Where the page comes from. */
    public Kind kind() {
        return kind;
    }

    /** The path of the file, the HTML or the address, by {@link #kind()}. */
    public String source() {
        return source;
    }

    /** What gets the messages of the page's JavaScript, if anything. */
    public Optional<Consumer<String>> onMessage() {
        return Optional.ofNullable(onMessage);
    }

    /** Builds a {@link Web}. */
    public static final class Builder {

        private final Kind kind;
        private final String source;
        private Consumer<String> onMessage;

        private Builder(Kind kind, String source) {
            this.kind = kind;
            this.source = source;
        }

        /** Tells {@code onMessage}, on the plugin's thread, what the JavaScript sends with fountainizer.post. */
        public Builder onMessage(Consumer<String> onMessage) {
            this.onMessage = Objects.requireNonNull(onMessage);
            return this;
        }

        /** The page. */
        public Web build() {
            return new Web(kind, source, onMessage);
        }
    }
}
