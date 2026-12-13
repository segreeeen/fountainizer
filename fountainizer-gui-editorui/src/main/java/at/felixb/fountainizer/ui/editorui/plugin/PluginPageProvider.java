package at.felixb.fountainizer.ui.editorui.plugin;

import java.net.URLStreamHandler;
import java.net.spi.URLStreamHandlerProvider;

/**
 * Lets addresses of the web pages of plugins ({@code fountainizer-plugin://…}) be opened, by the WebView and by
 * {@link java.net.URL}. Found by Java as a service of the editor's module.
 */
public final class PluginPageProvider extends URLStreamHandlerProvider {

    @Override
    public URLStreamHandler createURLStreamHandler(String protocol) {
        return PluginPages.SCHEME.equals(protocol) ? new PluginPages.Handler() : null;
    }
}
