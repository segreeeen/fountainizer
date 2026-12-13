package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * A value that follows another value, chosen by a first one ({@code flatMap}). In each place the choice runs on the
 * plugin's thread whenever the first value changes; the chosen value is followed in the same place.
 */
final class FlatMappedValue<S, T> extends ValueImpl<T> {

    private final ValueImpl<S> source;
    private final Function<? super S, ? extends Value<? extends T>> choose;

    FlatMappedValue(ValueImpl<S> source, Function<? super S, ? extends Value<? extends T>> choose) {
        super(source.owner());
        this.source = source;
        this.choose = choose;
    }

    /** Chosen again on each call, on the thread that asks: that is the plugin's own code. */
    @Override
    public T get() {
        return choose.apply(source.get()).get();
    }

    /** The chosen value may depend on the place even if the first one does not. */
    @Override
    boolean dependsOnScope() {
        return true;
    }

    @Override
    Scope front() {
        return source.front();
    }

    @Override
    Live<T> open(Scope scope) {
        Live<T> live = new Live<>();
        AtomicReference<Registration> followed = new AtomicReference<>(Registration.NONE);
        MappedValue.Latest<S> latest = new MappedValue.Latest<>();
        live.dependOn(scope.live(source).listen(true, value -> {
            if (latest.offer(value)) {
                owner().execute(() -> latest.take(newest -> {
                    Value<? extends T> chosen = choose.apply(newest);
                    followed.getAndSet(scope.live(chosen).listen(true, live::publish)).close();
                }));
            }
        }));
        live.dependOn(() -> followed.getAndSet(Registration.NONE).close());
        return live;
    }
}
