package at.felixb.fountainizer.plugin.internal;

import java.util.concurrent.Executor;
import java.util.function.Function;

/** A source of the editor that is different in each place, such as the parser result of the selected script. */
final class ScopedValue<T> extends ValueImpl<T> {

    private final Scope front;
    private final Function<Scope, ScopedSource<T>> sources;

    ScopedValue(Executor owner, Scope front, Function<Scope, ScopedSource<T>> sources) {
        super(owner);
        this.front = front;
        this.sources = sources;
    }

    @Override
    public T get() {
        return front.live(this).value();
    }

    @Override
    boolean dependsOnScope() {
        return true;
    }

    @Override
    Scope front() {
        return front;
    }

    @Override
    Live<T> open(Scope scope) {
        Live<T> live = new Live<>();
        live.dependOn(sources.apply(scope).start(live::publish));
        return live;
    }
}
