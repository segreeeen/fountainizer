package at.felixb.fountainizer.ui.editorui.plugin;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Notices when the JavaFX thread stands still while code of a plugin runs. On a thread of its own it asks the JavaFX
 * thread for an answer at short intervals; when there has been none for longer than {@code threshold}, it asks
 * {@code diagnose} who is the cause, and tells the listener once it is a plugin. When the JavaFX thread answers
 * again, it tells the listener that, too. A listener that wants to wait is asked again after {@code askAgain}.
 */
final class FxWatchdog {

    /** What the watchdog tells. Called on the watchdog's thread. */
    interface Listener {

        /** {@code culprit} has kept the JavaFX thread busy for {@code busy}. */
        void hung(HangCulprit culprit, Duration busy);

        /** The JavaFX thread answers again, after {@code culprit} kept it busy for {@code busy}. */
        void freed(HangCulprit culprit, Duration busy);
    }

    private final Consumer<Runnable> onFxThread;
    private final Supplier<Optional<HangCulprit>> diagnose;
    private final Listener listener;
    private final Duration threshold;
    private final Duration interval;
    private final Duration askAgain;
    private final Thread thread;
    private volatile boolean stopped;
    /** When the question was sent that has no answer yet; 0 while there is none. */
    private volatile long askedAt;

    /**
     * @param onFxThread runs a task on the JavaFX thread, such as {@code Platform::runLater}
     * @param diagnose   who keeps the JavaFX thread busy now, if a plugin
     * @param threshold  how long the JavaFX thread may be busy before a plugin is named
     * @param interval   how often the JavaFX thread is asked
     * @param askAgain   after how long the listener is told again while the plugin keeps it busy
     */
    FxWatchdog(Consumer<Runnable> onFxThread, Supplier<Optional<HangCulprit>> diagnose, Listener listener,
               Duration threshold, Duration interval, Duration askAgain) {
        this.onFxThread = onFxThread;
        this.diagnose = diagnose;
        this.listener = listener;
        this.threshold = threshold;
        this.interval = interval;
        this.askAgain = askAgain;
        this.thread = new Thread(this::watch, "fountainizer-watchdog");
        thread.setDaemon(true);
    }

    void start() {
        thread.start();
    }

    void stop() {
        stopped = true;
        thread.interrupt();
    }

    private void watch() {
        HangCulprit told = null;
        long hangStart = 0;
        while (!stopped) {
            long now = System.nanoTime();
            long asked = askedAt;
            if (asked == 0) {
                if (told != null) {
                    listener.freed(told, Duration.ofNanos(now - hangStart));
                    told = null;
                }
                askedAt = now;
                onFxThread.accept(() -> askedAt = 0);
            } else if (now - asked > threshold.toNanos()) {
                if (told == null) {
                    Optional<HangCulprit> culprit = diagnose.get();
                    if (culprit.isPresent()) {
                        told = culprit.get();
                        hangStart = asked;
                        lastTold = now;
                        listener.hung(told, Duration.ofNanos(now - asked));
                    }
                } else if (now - lastTold >= askAgain.toNanos()) {
                    lastTold = now;
                    listener.hung(told, Duration.ofNanos(now - asked));
                }
            }
            try {
                Thread.sleep(interval);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /** When the listener was last told that the thread hangs. */
    private volatile long lastTold;

    /** Lets the listener wait: it is told again after {@code askAgain} from now, if the thread still hangs. */
    void waitAgain() {
        lastTold = System.nanoTime();
    }
}
