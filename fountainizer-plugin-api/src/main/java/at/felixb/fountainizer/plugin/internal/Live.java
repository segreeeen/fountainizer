package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A value as it is in one {@link Scope}: what it is now, and who follows it. A value that is still being computed is
 * not known yet. Safe to use from any thread.
 *
 * @param <T> the type of the value
 */
public final class Live<T> {

    /** A listener, kept by identity so that two equal listeners can be told apart. */
    private record Listener<T>(Consumer<? super T> consumer) {
    }

    private T value;
    private boolean known;
    private boolean closed;
    private final List<Listener<T>> listeners = new ArrayList<>();
    /** What this instance follows; closed together with it. */
    private final List<Registration> upstream = new ArrayList<>();

    Live() {
    }

    /** An instance that is known from the start. */
    static <T> Live<T> known(T value) {
        Live<T> live = new Live<>();
        live.publish(value);
        return live;
    }

    public synchronized boolean isKnown() {
        return known;
    }

    /** The value; null while it is not known. */
    public synchronized T value() {
        return value;
    }

    /**
     * Calls {@code listener} with every new value, on the thread that brings it. The listener must be quick: it hands
     * the value over to the thread where it is used.
     *
     * @param withCurrent also call it at once with the value now, if it is known
     */
    public synchronized Registration listen(boolean withCurrent, Consumer<? super T> listener) {
        Listener<T> added = new Listener<>(Objects.requireNonNull(listener));
        listeners.add(added);
        if (withCurrent && known) {
            listener.accept(value);
        }
        return () -> {
            synchronized (this) {
                listeners.removeIf(existing -> existing == added);
            }
        };
    }

    /** A new value; nothing happens if it equals the one there is, or after {@link #close()}. */
    synchronized void publish(T newValue) {
        if (closed || known && Objects.equals(value, newValue)) {
            return;
        }
        value = newValue;
        known = true;
        List.copyOf(listeners).forEach(listener -> listener.consumer().accept(newValue));
    }

    /** {@code registration} is closed together with this instance. */
    void dependOn(Registration registration) {
        boolean alreadyClosed;
        synchronized (this) {
            alreadyClosed = closed;
            if (!closed) {
                upstream.add(registration);
            }
        }
        if (alreadyClosed) {
            registration.close();
        }
    }

    /** Stops following and tells nobody anything any more. */
    void close() {
        List<Registration> followed;
        synchronized (this) {
            closed = true;
            listeners.clear();
            followed = List.copyOf(upstream);
            upstream.clear();
        }
        followed.forEach(Registration::close);
    }
}
