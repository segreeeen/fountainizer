package at.hsol.fountainizer.plugin.component;

import java.util.Objects;

/**
 * A picture (spec 7.8), such as a logo, in its own size; the editor scales it with the zoom. PNG, JPEG and GIF are
 * understood. A picture in the plugin's JAR is read by the plugin itself:
 *
 * <pre>{@code
 * Image logo;
 * try (InputStream in = getClass().getResourceAsStream("logo.png")) {
 *     logo = Image.of(in.readAllBytes());
 * }
 * }</pre>
 */
public final class Image implements Component {

    private final byte[] data;

    private Image(byte[] data) {
        this.data = data;
    }

    /** @param data the content of the image file; copied */
    public static Image of(byte[] data) {
        return new Image(Objects.requireNonNull(data).clone());
    }

    /** The content of the image file, as a copy. */
    public byte[] data() {
        return data.clone();
    }
}
