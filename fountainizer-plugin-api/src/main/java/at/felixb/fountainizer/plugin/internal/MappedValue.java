package at.felixb.fountainizer.plugin.internal;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A value computed from another one ({@code map}). In each place it is computed on the plugin's thread whenever the
 * other value changes. If it changes faster than the plugin computes, only its newest value is computed.
 */
final class MappedValue<S, T> extends ValueImpl<T> {

    private final ValueImpl<S> source;
    private final Function<? super S, ? extends T> compute;

    MappedValue(ValueImpl<S> source, Function<? super S, ? extends T> compute) {
        super(source.owner());
        this.source = source;
        this.compute = compute;
    }

    /** Computed again on each call, on the thread that asks: that is the plugin's own code. */
    @Override
    public T get() {
        return compute.apply(source.get());
    }

    @Override
    boolean dependsOnScope() {
        return source.dependsOnScope();
    }

    @Override
    Scope front() {
        return source.front();
    }

    @Override
    Live<T> open(Scope scope) {
        Live<T> live = new Live<>();
        Latest<S> latest = new Latest<>();
        live.dependOn(scope.live(source).listen(true, value -> {
            if (latest.offer(value)) {
                owner().execute(() -> latest.take(newest -> live.publish(compute.apply(newest))));
            }
        }));
        return live;
    }

    /**
     * The newest value that waits to be computed. Only the first value that comes while none waits asks for a
     * computation; later ones replace it, and the computation takes the newest.
     */
    static final class Latest<S> {

        /** A value that may be null itself. */
        private record Box<S>(S value) {
        }

        private final AtomicReference<Box<S>> waiting = new AtomicReference<>();

        /** @return whether a computation must be asked for */
        boolean offer(S value) {
            return waiting.getAndSet(new Box<>(value)) == null;
        }

        /** Gives the newest value to {@code use}, if one waits; another computation may have taken it already. */
        void take(Consumer<? super S> use) {
            Box<S> box = waiting.getAndSet(null);
            if (box != null) {
                use.accept(box.value());
            }
        }
    }
}
