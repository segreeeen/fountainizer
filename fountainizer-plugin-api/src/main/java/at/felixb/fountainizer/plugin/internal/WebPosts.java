package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The messages a plugin posts to the pages of a {@link at.felixb.fountainizer.plugin.component.Web}: every page the
 * editor shows of it listens here. Messages posted while no page listens are lost. Safe on every thread.
 */
public final class WebPosts {

    private final CopyOnWriteArrayList<Consumer<String>> pages = new CopyOnWriteArrayList<>();

    /** Gives {@code text} to every page that listens now. */
    public void post(String text) {
        Objects.requireNonNull(text);
        for (Consumer<String> page : pages) {
            page.accept(text);
        }
    }

    /** Lets {@code page} get every message posted from now on, until the returned registration is closed. */
    public Registration listen(Consumer<String> page) {
        Objects.requireNonNull(page);
        pages.add(page);
        return () -> pages.remove(page);
    }
}
