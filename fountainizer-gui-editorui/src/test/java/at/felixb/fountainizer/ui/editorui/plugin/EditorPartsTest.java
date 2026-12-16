package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What a plugin added to the editor, and how it is taken away again. */
class EditorPartsTest {

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        Platform.setImplicitExit(false);
    }

    /** Waits until the JavaFX thread has done what was handed to it before. */
    private static void settle() throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> done.complete(null));
        done.get(10, TimeUnit.SECONDS);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void aPartClosedOnThePluginsThreadCanBeAddedAgainRightAfter() throws Exception {
        EditorParts parts = new EditorParts();
        PluginParsing parsing = new PluginParsing("radio", ParserExtensions.shared(),
                new PluginMarkers(Runnable::run, e -> { }), parts::hold, e -> { });
        ExecutorService pluginThread = Executors.newSingleThreadExecutor();
        CountDownLatch replaced = new CountDownLatch(1);
        try {
            Registration first = pluginThread.submit(() ->
                    parsing.addExtension(ParserExtensionBuilder.extension("radio")
                    .build(), Map.of())).get(10, TimeUnit.SECONDS);
            // the JavaFX thread is busy meanwhile, as in the editor when a dialog closes
            Platform.runLater(() -> await(replaced));
            try {
                pluginThread.submit(() -> {
                    first.close();
                    // the same id again, as a plugin does that replaces its extension
                    parsing.addExtension(ParserExtensionBuilder.extension("radio").build(), Map.of());
                    return null;
                }).get(10, TimeUnit.SECONDS);
            } finally {
                replaced.countDown();
            }
            assertEquals(1, ParserExtensions.shared().active().stream()
                    .filter(extension -> extension.id().equals("radio")).count());
        } finally {
            pluginThread.shutdown();
            settle();
            Platform.runLater(parts::removeAll);
            settle();
        }
        assertEquals(0, ParserExtensions.shared().active().stream()
                .filter(extension -> extension.id().equals("radio")).count());
    }

    @Test
    void aHeldPartIsClosedOnlyOnce() throws Exception {
        EditorParts parts = new EditorParts();
        AtomicInteger closed = new AtomicInteger();
        Registration held = parts.hold(closed::incrementAndGet);
        settle();
        held.close();
        Platform.runLater(parts::removeAll);
        settle();
        held.close();
        assertEquals(1, closed.get());
    }
}
