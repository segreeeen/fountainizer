package at.felixb.fountainizer.ui.editorui.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Texts the editor brings along, and text put into HTML. */
public final class TextResources {

    private TextResources() {
    }

    /**
     * The text of the resource {@code name}, in UTF-8, found next to the class {@code owner}.
     *
     * @throws IllegalStateException if the editor does not have it
     */
    public static String read(Class<?> owner, String name) {
        try (InputStream in = owner.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("Missing in the editor: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** {@code text} as HTML shows it: {@code &}, {@code <} and {@code >} written as entities. */
    public static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
