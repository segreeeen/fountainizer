package at.felixb.fountainizer.plugin.component;

import java.util.List;
import java.util.Objects;

/** Checks shared by the building blocks. */
final class Components {

    private Components() {
    }

    /** An unchangeable copy; no element may be null. */
    static <T> List<T> listOf(List<? extends T> elements) {
        return List.copyOf(Objects.requireNonNull(elements));
    }

    static <T> List<T> listOf(T[] elements) {
        return List.of(Objects.requireNonNull(elements));
    }
}
