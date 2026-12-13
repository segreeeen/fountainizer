package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.fx.FxSlot;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.application.Platform;
import javafx.event.EventDispatcher;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A slot of a plugin in a window: the plugin's own JavaFX content, in place of a component. Every call into code of
 * the plugin (building, values shown, events in the slot, disposing) is marked for the watchdog
 * ({@link FxActivity}); if it throws, only this slot is replaced by a note and the plugin's error is shown. Used on
 * the JavaFX thread, except {@link #bind}, which the editor also calls there.
 */
final class PluginSlot extends StackPane implements FxSlot {

    private final String pluginName;
    private final Consumer<Throwable> failedHandler;
    private final FxActivity.Activity activity;
    private final BiConsumer<Value<?>, Consumer<Object>> follow;
    private final List<Runnable> disposers = new ArrayList<>();
    private boolean failed;
    private boolean disposed;

    /**
     * @param pluginId   the plugin's id
     * @param pluginName the plugin's name, for the user
     * @param onError    shows an error of the plugin's code
     * @param place      where the slot stands, such as the name of its pane; empty if not known
     * @param follow     shows a value of the plugin on the JavaFX thread now and when it changes, until the part
     *                   the slot stands in goes away
     */
    PluginSlot(String pluginId, String pluginName, Consumer<Throwable> onError, String place,
               BiConsumer<Value<?>, Consumer<Object>> follow) {
        this.pluginName = pluginName;
        this.failedHandler = onError;
        this.activity = new FxActivity.Activity(pluginId, pluginName, FxActivity.Kind.SLOT, place);
        this.follow = follow;
        setAlignment(Pos.TOP_LEFT);
        setMinSize(0, 0);
        EventDispatcher dispatcher = getEventDispatcher();
        setEventDispatcher((event, tail) -> {
            if (failed || disposed) {
                return dispatcher.dispatchEvent(event, tail);
            }
            FxActivity.Activity before = FxActivity.enter(activity);
            try {
                return dispatcher.dispatchEvent(event, tail);
            } catch (RuntimeException | LinkageError | StackOverflowError | AssertionError e) {
                fail(e);
                return null;
            } finally {
                FxActivity.leave(before);
            }
        });
    }

    /** Lets {@code build} of the plugin set the content. */
    void build(Consumer<FxSlot> build) {
        run(() -> build.accept(this));
    }

    @Override
    public void setContent(Node content) {
        checkThread();
        if (failed || disposed) {
            return;
        }
        if (content == null) {
            getChildren().clear();
        } else {
            getChildren().setAll(content);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> void bind(Value<T> value, Consumer<? super T> show) {
        checkThread();
        if (failed || disposed) {
            return;
        }
        follow.accept(value, shown -> {
            if (!failed && !disposed) {
                run(() -> show.accept((T) shown));
            }
        });
    }

    @Override
    public void onDispose(Runnable dispose) {
        checkThread();
        if (!disposed) {
            disposers.add(dispose);
        }
    }

    /** The slot goes away: the plugin's disposers run, and nothing of the plugin is called afterwards. */
    void dispose() {
        if (disposed) {
            return;
        }
        List<Runnable> toRun = List.copyOf(disposers);
        disposers.clear();
        for (Runnable dispose : toRun) {
            run(dispose);
        }
        disposed = true;
    }

    boolean hasFailed() {
        return failed;
    }

    /** Runs code of the plugin, marked for the watchdog; if it throws, the slot fails. */
    private void run(Runnable code) {
        FxActivity.Activity before = FxActivity.enter(activity);
        try {
            code.run();
        } catch (RuntimeException | LinkageError | StackOverflowError | AssertionError e) {
            fail(e);
        } finally {
            FxActivity.leave(before);
        }
    }

    /** Puts a note in the place of the slot and shows the plugin's error. */
    private void fail(Throwable e) {
        failedHandler.accept(e);
        if (failed) {
            return;
        }
        failed = true;
        Label note = new Label(Messages.get(MessageKey.PLUGIN_SLOT_FAILED, pluginName));
        note.getStyleClass().addAll("plugin-text", "plugin-text-error");
        note.setWrapText(true);
        getChildren().setAll(note);
    }

    private static void checkThread() {
        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException("A slot is used on the JavaFX thread, not on "
                    + Thread.currentThread().getName());
        }
    }
}
