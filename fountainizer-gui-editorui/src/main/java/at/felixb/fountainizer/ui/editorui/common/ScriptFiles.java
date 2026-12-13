package at.felixb.fountainizer.ui.editorui.common;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes script files (UTF-8). Slow on a network drive: call it in the background. */
public final class ScriptFiles {

    private ScriptFiles() {
    }

    /** The text of a script with "\n" line ends, which is all the editor works with. */
    public static String read(Path script) {
        try {
            return Files.readString(script, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void write(Path script, String text) {
        try {
            Files.writeString(script, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
