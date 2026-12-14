package at.felixb.fountainizer.ui.editorui.log;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorLogTest {

    private static LogRecord record(Level level, String message, Throwable thrown) {
        LogRecord record = new LogRecord(level, message);
        record.setLoggerName("at.felixb.Test");
        record.setThrown(thrown);
        return record;
    }

    @Test
    void aLineHasTimeLevelSourceAndMessageAndTheStackTraceBelow() {
        String line = new EditorLog.LineFormatter().format(record(Level.SEVERE, "It broke",
                new IllegalStateException("inner")));
        assertTrue(line.matches("(?s)\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3} SEVERE \\[at\\.felixb\\.Test] "
                + "It broke\\R.*IllegalStateException: inner.*"), line);
    }

    @Test
    void aFullFileIsMovedAsideAndTheOldestGoes(@TempDir Path folder) throws IOException {
        Path file = folder.resolve(EditorLog.FILE_NAME);
        EditorLog.RotatingFileHandler handler = new EditorLog.RotatingFileHandler(file, 100, 3);
        handler.setFormatter(new EditorLog.LineFormatter());
        for (int i = 0; i < 20; i++) {
            handler.publish(record(Level.INFO, "message number " + i + " with some more text", null));
        }
        assertTrue(Files.size(file) <= 100);
        assertTrue(Files.exists(folder.resolve("fountainizer.1.log")));
        assertTrue(Files.exists(folder.resolve("fountainizer.2.log")));
        assertFalse(Files.exists(folder.resolve("fountainizer.3.log")), "three files at most");
        assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("message number 19"));
    }

    @Test
    void numberedFilesKeepTheExtension(@TempDir Path folder) throws IOException {
        EditorLog.RotatingFileHandler handler =
                new EditorLog.RotatingFileHandler(folder.resolve("fountainizer.log"), 100, 5);
        assertEquals("fountainizer.4.log", handler.numbered(4).getFileName().toString());
    }
}
