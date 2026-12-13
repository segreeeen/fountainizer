package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.component.Component;

import java.util.Objects;

/**
 * A component a plugin builds with JavaFX, made by {@code FxComponent.of} of the module
 * {@code fountainizer.plugin.api.fx}. This module knows no JavaFX, so it keeps what builds the slot as an object;
 * the editor knows it is a {@code Consumer<FxSlot>}.
 */
public final class Slotted implements Component {

    private final Object build;

    private Slotted(Object build) {
        this.build = build;
    }

    public static Slotted of(Object build) {
        return new Slotted(Objects.requireNonNull(build));
    }

    /** What builds the slot: a {@code Consumer<FxSlot>}. */
    public Object build() {
        return build;
    }
}
