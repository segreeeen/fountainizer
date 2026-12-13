package at.felixb.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The watchdog names a plugin when the JavaFX thread does not answer, and says when it answers again. */
class FxWatchdogTest {

    private static final HangCulprit CULPRIT = new HangCulprit(Map.of("gallery", "Galerie"), Optional.empty(), "",
            List.of());

    @Test
    void aHangIsToldOnceAndItsEndToo() throws Exception {
        AtomicBoolean hanging = new AtomicBoolean(false);
        List<Runnable> unanswered = new CopyOnWriteArrayList<>();
        BlockingQueue<String> told = new LinkedBlockingQueue<>();
        FxWatchdog watchdog = new FxWatchdog(task -> {
            if (hanging.get()) {
                unanswered.add(task);
            } else {
                task.run();
            }
        }, () -> Optional.of(CULPRIT), new FxWatchdog.Listener() {
            @Override
            public void hung(HangCulprit culprit, Duration busy) {
                told.add("hung " + culprit.plugins().keySet());
            }

            @Override
            public void freed(HangCulprit culprit, Duration busy) {
                told.add("freed after " + (busy.toMillis() >= 150 ? "the hang" : busy.toMillis()));
            }
        }, Duration.ofMillis(150), Duration.ofMillis(10), Duration.ofSeconds(10));
        watchdog.start();
        try {
            assertNull(told.poll(300, TimeUnit.MILLISECONDS), "an answering thread is no hang");
            hanging.set(true);
            assertEquals("hung [gallery]", told.poll(2, TimeUnit.SECONDS));
            assertNull(told.poll(300, TimeUnit.MILLISECONDS), "told once, not again before askAgain");
            hanging.set(false);
            unanswered.forEach(Runnable::run);
            assertEquals("freed after the hang", told.poll(2, TimeUnit.SECONDS));
        } finally {
            watchdog.stop();
        }
    }

    @Test
    void aHangWithoutAPluginIsNotTold() throws Exception {
        BlockingQueue<String> told = new LinkedBlockingQueue<>();
        FxWatchdog watchdog = new FxWatchdog(task -> { }, Optional::empty, new FxWatchdog.Listener() {
            @Override
            public void hung(HangCulprit culprit, Duration busy) {
                told.add("hung");
            }

            @Override
            public void freed(HangCulprit culprit, Duration busy) {
                told.add("freed");
            }
        }, Duration.ofMillis(50), Duration.ofMillis(10), Duration.ofSeconds(10));
        watchdog.start();
        try {
            assertNull(told.poll(400, TimeUnit.MILLISECONDS));
        } finally {
            watchdog.stop();
        }
    }

    @Test
    void whoWaitsIsAskedAgain() throws Exception {
        BlockingQueue<String> told = new LinkedBlockingQueue<>();
        FxWatchdog watchdog = new FxWatchdog(task -> { }, () -> Optional.of(CULPRIT), new FxWatchdog.Listener() {
            @Override
            public void hung(HangCulprit culprit, Duration busy) {
                told.add("hung");
            }

            @Override
            public void freed(HangCulprit culprit, Duration busy) {
            }
        }, Duration.ofMillis(50), Duration.ofMillis(10), Duration.ofMillis(300));
        watchdog.start();
        try {
            assertNotNull(told.poll(2, TimeUnit.SECONDS));
            watchdog.waitAgain();
            assertNull(told.poll(200, TimeUnit.MILLISECONDS));
            assertNotNull(told.poll(2, TimeUnit.SECONDS));
        } finally {
            watchdog.stop();
        }
    }
}
