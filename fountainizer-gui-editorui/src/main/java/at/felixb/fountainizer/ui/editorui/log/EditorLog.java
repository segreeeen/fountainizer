package at.felixb.fountainizer.ui.editorui.log;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * The log of the editor: every message of the editor and its plugins from INFO up, through {@link System.Logger},
 * goes into {@code logs/fountainizer.log} in the editor's folder, as well as to the console. Each start begins with a
 * header: version, installation, system, Java, language. The file is kept small: past 1 MB it becomes
 * {@code fountainizer.1.log}, the one before {@code fountainizer.2.log}, up to five files.
 * <p>
 * Errors nobody caught, on any thread, go into the log as well; the first of a run is passed on to whoever listens
 * ({@link #onFirstUncaughtError}), so the window can offer to report it. The log never holds the text of scripts:
 * only what the code writes into it, which is messages, paths and stack traces.
 */
public final class EditorLog {

    /** The name of the file the log is written to; older ones get a number before the extension. */
    public static final String FILE_NAME = "fountainizer.log";
    static final long MAX_BYTES = 1024 * 1024;
    static final int FILES = 5;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final AtomicBoolean ERROR_SHOWN = new AtomicBoolean();
    private static volatile Path directory;
    private static volatile Consumer<Throwable> firstErrorListener = error -> { };

    private EditorLog() {
    }

    /**
     * Starts writing the log into {@code logDirectory} and catches the errors nobody caught; writes the header.
     * If the folder cannot be written, the log stays on the console.
     */
    public static void install(Path logDirectory, List<String> header) {
        directory = logDirectory;
        Logger root = Logger.getLogger("");
        root.setLevel(Level.INFO);
        try {
            Files.createDirectories(logDirectory);
            RotatingFileHandler file = new RotatingFileHandler(logDirectory.resolve(FILE_NAME), MAX_BYTES, FILES);
            file.setFormatter(new LineFormatter());
            file.setLevel(Level.INFO);
            root.addHandler(file);
        } catch (IOException e) {
            root.log(Level.WARNING, "The log file could not be opened in " + logDirectory, e);
        }
        Logger log = Logger.getLogger(EditorLog.class.getName());
        log.info(() -> String.join(System.lineSeparator(), header));
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> uncaught(thread.getName(), error));
    }

    /** The folder of the log files; none before {@link #install}. */
    public static Path directory() {
        return directory;
    }

    /** The log file of this run. */
    public static Path file() {
        return directory == null ? null : directory.resolve(FILE_NAME);
    }

    /**
     * Who is told about the first error of a run that nobody caught: the window, which offers to report it. Called on
     * the thread of the error.
     */
    public static void onFirstUncaughtError(Consumer<Throwable> listener) {
        firstErrorListener = listener;
    }

    static void uncaught(String threadName, Throwable error) {
        Logger.getLogger(EditorLog.class.getName()).log(Level.SEVERE,
                "An error nobody caught, on the thread " + threadName, error);
        if (ERROR_SHOWN.compareAndSet(false, true)) {
            firstErrorListener.accept(error);
        }
    }

    /** The last {@code count} lines of the log file of this run, for the clipboard; empty if there is none. */
    public static String lastLines(int count) {
        Path file = file();
        if (file == null || !Files.isRegularFile(file)) {
            return "";
        }
        try {
            Deque<String> last = new ArrayDeque<>(count);
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (last.size() == count) {
                    last.removeFirst();
                }
                last.addLast(line);
            }
            return String.join(System.lineSeparator(), last);
        } catch (IOException e) {
            return "";
        }
    }

    /** A line per message: time, level, where from, the message; the stack trace below it. */
    static final class LineFormatter extends Formatter {
        @Override
        public String format(LogRecord record) {
            StringBuilder line = new StringBuilder()
                    .append(TIME.format(LocalDateTime.now())).append(' ')
                    .append(record.getLevel().getName()).append(' ')
                    .append('[').append(record.getLoggerName()).append("] ")
                    .append(formatMessage(record)).append(System.lineSeparator());
            if (record.getThrown() != null) {
                StringWriter trace = new StringWriter();
                record.getThrown().printStackTrace(new PrintWriter(trace));
                line.append(trace);
            }
            return line.toString();
        }
    }

    /** A handler that keeps the log file small: before a message that would make it too long, it is moved aside. */
    static final class RotatingFileHandler extends Handler {
        private final Path file;
        private final long maxBytes;
        private final int files;
        /** The file, open for appending; null after it could not be written, opened again for the next record. */
        private OutputStream out;
        /** How many bytes the file has: counted while writing, so the file need not be asked each time. */
        private long size;

        RotatingFileHandler(Path file, long maxBytes, int files) throws IOException {
            this.file = file;
            this.maxBytes = maxBytes;
            this.files = files;
            open();
        }

        private void open() throws IOException {
            out = Files.newOutputStream(file, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            size = Files.size(file);
        }

        @Override
        public synchronized void publish(LogRecord record) {
            if (!isLoggable(record)) {
                return;
            }
            byte[] bytes = getFormatter().format(record).getBytes(StandardCharsets.UTF_8);
            try {
                if (out == null) {
                    open();
                }
                if (size + bytes.length > maxBytes) {
                    rotate();
                }
                out.write(bytes);
                out.flush(); // the log must be complete when the editor ends without closing it
                size += bytes.length;
            } catch (IOException e) {
                closeFile();
                reportError("The log file could not be written", e, java.util.logging.ErrorManager.WRITE_FAILURE);
            }
        }

        /**
         * fountainizer.log becomes fountainizer.1.log, that one fountainizer.2.log …; the oldest goes. A new, empty
         * fountainizer.log is opened.
         */
        private void rotate() throws IOException {
            closeFile(); // some systems do not move a file that is open
            Files.deleteIfExists(numbered(files - 1));
            for (int i = files - 2; i >= 1; i--) {
                if (Files.exists(numbered(i))) {
                    Files.move(numbered(i), numbered(i + 1));
                }
            }
            Files.move(file, numbered(1));
            open();
        }

        /** Closes the file; the next record opens it again. */
        private void closeFile() {
            if (out == null) {
                return;
            }
            try {
                out.close();
            } catch (IOException e) {
                reportError("The log file could not be closed", e, java.util.logging.ErrorManager.CLOSE_FAILURE);
            }
            out = null;
        }

        Path numbered(int number) {
            String name = file.getFileName().toString();
            int dot = name.lastIndexOf('.');
            return file.resolveSibling(name.substring(0, dot) + "." + number + name.substring(dot));
        }

        @Override
        public synchronized void flush() {
            try {
                if (out != null) {
                    out.flush();
                }
            } catch (IOException e) {
                reportError("The log file could not be written", e, java.util.logging.ErrorManager.FLUSH_FAILURE);
            }
        }

        @Override
        public synchronized void close() {
            closeFile();
        }
    }
}
