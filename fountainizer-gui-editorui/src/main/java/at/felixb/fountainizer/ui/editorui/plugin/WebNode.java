package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.component.Web;
import at.felixb.fountainizer.plugin.internal.WebAccess;
import at.felixb.fountainizer.ui.editorui.settings.EditorHome;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.concurrent.Worker;
import javafx.event.EventDispatcher;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * A web page of a plugin in a WebView. Messages between the page and the plugin go through the bridge of
 * {@link PluginPages}: what the page posts goes to the plugin on its thread, what the plugin posts goes to the page
 * once it has loaded. The page stays at the plugin's files, or at the host of its address on the net; other places
 * are given to {@code openElsewhere}. It follows the palette. Made and used on the JavaFX thread.
 */
final class WebNode extends StackPane {

    /** The height the page asks for, before it is given more or less. */
    private static final double PREFERRED_HEIGHT = 300;

    private final WebView view = new WebView();
    private final WebEngine engine = view.getEngine();
    /** The pages shown now, each as what runs while its JavaScript runs. */
    private static final Map<WebNode, FxActivity.Activity> OPEN = new ConcurrentHashMap<>();

    private final String pluginId;
    private final FxActivity.Activity activity;
    private final Consumer<URI> openElsewhere;
    /** Where the page is loaded from. */
    private final String home;
    /** The start of every address the page may go to. */
    private final String base;
    /** The path of HTML given as text while it is served, or null. */
    private final String inlinePath;
    private final Registration listening;
    /** What the plugin posted while the page was loading. */
    private final List<String> waiting = new ArrayList<>();
    private boolean loaded;
    private boolean closed;
    /** Held here: the palette knows it only weakly, so a closed page can go. */
    private final ChangeListener<Palette> paletteListener = (observable, old, palette) -> showPalette();

    /**
     * @param pluginId      the plugin whose page it is; its files are served by {@link PluginPages}
     * @param pluginName    the plugin's name, for the user
     * @param place         where the page stands, such as the name of its pane; empty if not known
     * @param pluginThread  where the plugin gets the messages of the page
     * @param openElsewhere opens an address the page may not go to itself, after asking the user
     */
    WebNode(String pluginId, String pluginName, String place, Web web, Executor pluginThread,
            Consumer<URI> openElsewhere) {
        this.pluginId = pluginId;
        engine.setUserDataDirectory(EditorHome.webData().toFile());
        this.activity = new FxActivity.Activity(pluginId, pluginName, FxActivity.Kind.WEB, place);
        this.openElsewhere = openElsewhere;
        Font font = Font.getDefault();
        PluginPages.usePalette(Theme.palette(), font.getFamily(), font.getSize());
        switch (web.kind()) {
            case FILE -> {
                inlinePath = null;
                home = PluginPages.address(pluginId, web.source());
                base = PluginPages.base(pluginId);
            }
            case HTML -> {
                inlinePath = PluginPages.serveHtml(pluginId, web.source());
                home = PluginPages.address(pluginId, inlinePath);
                base = PluginPages.base(pluginId);
            }
            default -> {
                inlinePath = null;
                home = web.source();
                base = PluginPages.baseOfUrl(web.source());
            }
        }
        view.setContextMenuEnabled(false);
        view.setMinSize(0, 0);
        view.setPrefSize(PREFERRED_HEIGHT, PREFERRED_HEIGHT);
        setMinSize(0, 100);
        setPrefHeight(PREFERRED_HEIGHT);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        getChildren().add(view);
        EventDispatcher dispatcher = getEventDispatcher();
        setEventDispatcher((event, tail) -> {
            FxActivity.Activity before = FxActivity.enter(activity); // the page's JavaScript may run now
            try {
                return dispatcher.dispatchEvent(event, tail);
            } finally {
                FxActivity.leave(before);
            }
        });
        OPEN.put(this, activity);

        engine.setPromptHandler(prompt -> {
            if (PluginPages.POST.equals(prompt.getMessage())) {
                String text = prompt.getDefaultValue();
                web.onMessage().ifPresent(onMessage -> pluginThread.execute(() -> onMessage.accept(text)));
            } else if (PluginPages.OPEN.equals(prompt.getMessage())) {
                String address = prompt.getDefaultValue();
                Platform.runLater(() -> openOutside(address));
            }
            return null; // pages show no dialogs of their own
        });
        engine.setConfirmHandler(question -> false);
        engine.setCreatePopupHandler(features -> popupCatcher());
        engine.locationProperty().addListener((observable, old, location) -> {
            if (!closed && !PluginPages.staysAt(base, location)) {
                Platform.runLater(() -> {
                    engine.getLoadWorker().cancel();
                    loaded = false;
                    engine.load(home);
                    openOutside(location);
                });
            }
        });
        engine.getLoadWorker().stateProperty().addListener((observable, old, state) -> {
            if (state == Worker.State.SUCCEEDED) {
                if (web.kind() == Web.Kind.URL) {
                    engine.executeScript(PluginPages.bridgeScript(base)); // not served by the editor
                    showPalette();
                }
                loaded = true;
                List<String> posted = List.copyOf(waiting);
                waiting.clear();
                posted.forEach(this::send);
            } else if (state == Worker.State.RUNNING || state == Worker.State.SCHEDULED) {
                loaded = false;
            }
        });
        Theme.paletteProperty().addListener(new WeakChangeListener<>(paletteListener));
        listening = WebAccess.posts(web).listen(text -> Platform.runLater(() -> posted(text)));
        engine.load(home);
    }

    /** What the plugin posted: sent now, or once the page has loaded. */
    private void posted(String text) {
        if (closed) {
            return;
        }
        if (loaded) {
            send(text);
        } else {
            waiting.add(text);
        }
    }

    private void send(String text) {
        FxActivity.Activity before = FxActivity.enter(activity);
        try {
            engine.executeScript("window.__fountainizerReceive&&window.__fountainizerReceive("
                    + PluginPages.jsString(text) + ")");
        } finally {
            FxActivity.leave(before);
        }
    }

    /** The pages shown now, each as what runs while its JavaScript runs. Any thread. */
    static Set<FxActivity.Activity> open() {
        return Set.copyOf(OPEN.values());
    }

    /** Gives the page the colors of the palette now, and every page served later. */
    private void showPalette() {
        Font font = Font.getDefault();
        PluginPages.usePalette(Theme.palette(), font.getFamily(), font.getSize());
        if (closed || engine.getDocument() == null) {
            return;
        }
        engine.executeScript("(function(){var s=document.getElementById('" + PluginPages.PALETTE_ID + "');"
                + "if(!s){s=document.createElement('style');s.id='" + PluginPages.PALETTE_ID + "';"
                + "(document.head||document.documentElement).appendChild(s);}"
                + "s.textContent=" + PluginPages.jsString(PluginPages.paletteCss()) + ";})()");
    }

    /** A page for a window the page wants to open: its address is opened elsewhere, the page itself never shown. */
    private WebEngine popupCatcher() {
        WebEngine catcher = new WebEngine();
        catcher.locationProperty().addListener((observable, old, location) -> {
            if (location != null && !location.isEmpty() && !location.equals("about:blank")) {
                Platform.runLater(() -> {
                    catcher.load(null);
                    openOutside(location);
                });
            }
        });
        return catcher;
    }

    /** Offers to open {@code address} in the browser, if it is an address of the net. */
    private void openOutside(String address) {
        if (closed) {
            return;
        }
        address(address).ifPresent(openElsewhere);
    }

    /** {@code address} if the browser can open it: on the net or an e-mail address. */
    static Optional<URI> address(String address) {
        try {
            URI uri = new URI(address);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(java.util.Locale.ROOT);
            return scheme.equals("https") || scheme.equals("http") || scheme.equals("mailto")
                    ? Optional.of(uri) : Optional.empty();
        } catch (java.net.URISyntaxException | NullPointerException e) {
            return Optional.empty();
        }
    }

    /** Stops the page and its messages. */
    void close() {
        if (closed) {
            return;
        }
        closed = true;
        OPEN.remove(this);
        listening.close();
        waiting.clear();
        engine.load(null);
        if (inlinePath != null) {
            PluginPages.forget(pluginId, inlinePath);
        }
    }

    WebEngine engine() {
        return engine;
    }

    boolean isLoaded() {
        return loaded;
    }
}
