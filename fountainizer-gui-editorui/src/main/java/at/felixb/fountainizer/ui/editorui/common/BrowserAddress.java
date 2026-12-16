package at.felixb.fountainizer.ui.editorui.common;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;

/**
 * Which addresses the editor hands to the browser of the system: pages on the net and e-mail addresses. Everything
 * else stays where it is, such as the guide's own page or the pages of plugins, and files are never opened this way.
 */
public final class BrowserAddress {

    private BrowserAddress() {
    }

    /** {@code address} if the browser may open it: on the net or an e-mail address; none for anything else. */
    public static Optional<URI> of(String address) {
        if (address == null) {
            return Optional.empty();
        }
        try {
            URI uri = new URI(address);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return scheme.equals("https") || scheme.equals("http") || scheme.equals("mailto")
                    ? Optional.of(uri) : Optional.empty();
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }
}
