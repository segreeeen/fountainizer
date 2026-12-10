package at.hsol.fountainizer.ui.editorui.plugin;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The thread of one plugin (plugin spec, 6.2): every call from the editor into the plugin runs here, one after the
 * other, in the order they came. An exception does not stop the thread; it is reported (5.4). A call that takes
 * longer than a second is logged with the plugin's name.
 */
final class PluginThread implements Executor {

    private static final System.Logger LOG = System.getLogger(PluginThread.class.getName());
    private static final long SLOW_MILLIS = 1000;

    private final String pluginName;
    private final ExecutorService executor;
    private final Consumer<Throwable> onError;

    /**
     * @param id      the plugin's id, for the name of the thread
     * @param onError gets what a call threw
     */
    PluginThread(String id, String pluginName, Consumer<Throwable> onError) {
        this.pluginName = pluginName;
        this.onError = onError;
        this.executor = Executors.newSingleThreadExecutor(work -> {
            Thread thread = new Thread(work, "plugin-" + id);
            thread.setDaemon(true); // a plugin does not keep the editor from closing
            return thread;
        });
    }

    /** Runs {@code work} on the plugin's thread, after everything that waits there; nothing once it is stopped. */
    @Override
    public void execute(Runnable work) {
        try {
            executor.execute(() -> {
                long start = System.nanoTime();
                try {
                    work.run();
                } catch (Throwable e) {
                    onError.accept(e);
                } finally {
                    long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                    if (millis > SLOW_MILLIS) {
                        LOG.log(System.Logger.Level.WARNING, "The plugin {0} took {1} ms on its thread",
                                pluginName, millis);
                    }
                }
            });
        } catch (RejectedExecutionException e) {
            LOG.log(System.Logger.Level.DEBUG, "The plugin {0} is stopped; a call was dropped", pluginName);
        }
    }

    /** Runs what waits, then ends the thread; waits at most {@code millis} for it. */
    void stop(long millis) {
        executor.shutdown();
        try {
            executor.awaitTermination(millis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
