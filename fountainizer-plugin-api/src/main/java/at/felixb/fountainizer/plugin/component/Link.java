package at.felixb.fountainizer.plugin.component;

import java.net.URI;
import java.util.Objects;

/**
 * A text that opens an address in the browser when clicked, such as the plugin's web page. The editor
 * asks first, and shows the address.
 */
public final class Link implements Component {

    private final String text;
    private final URI address;

    private Link(String text, URI address) {
        this.text = text;
        this.address = address;
    }

    /** @throws IllegalArgumentException if {@code address} is not an http, https or mailto address */
    public static Link of(String text, URI address) {
        String scheme = Objects.requireNonNull(address).getScheme();
        if (scheme == null || !scheme.matches("(?i)https?|mailto")) {
            throw new IllegalArgumentException("A link opens http, https or mailto addresses, not " + address);
        }
        return new Link(Objects.requireNonNull(text), address);
    }

    /** The text shown. */
    public String text() {
        return text;
    }

    /** The address it opens in the browser. */
    public URI address() {
        return address;
    }
}
