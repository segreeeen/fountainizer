package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.component.Component;

import java.util.Objects;

/**
 * A component with what every component can have ({@code grow}, {@code visibleWhen}, {@code enabledWhen}). The
 * editor reads it; plugins only see {@link Component}.
 */
public final class Shaped implements Component {

    private final Component component;
    private final boolean grow;
    private final Value<Boolean> visible;
    private final Value<Boolean> enabled;

    private Shaped(Component component, boolean grow, Value<Boolean> visible, Value<Boolean> enabled) {
        this.component = component;
        this.grow = grow;
        this.visible = visible;
        this.enabled = enabled;
    }

    /** {@code component} as a shaped one, without anything added if it is not one yet. */
    public static Shaped of(Component component) {
        return component instanceof Shaped shaped ? shaped
                : new Shaped(Objects.requireNonNull(component), false, Value.of(true), Value.of(true));
    }

    @Override
    public Component grow() {
        return new Shaped(component, true, visible, enabled);
    }

    @Override
    public Component visibleWhen(Value<Boolean> visible) {
        return new Shaped(component, grow, Objects.requireNonNull(visible), enabled);
    }

    @Override
    public Component enabledWhen(Value<Boolean> enabled) {
        return new Shaped(component, grow, visible, Objects.requireNonNull(enabled));
    }

    /** The component itself, never a shaped one. */
    public Component component() {
        return component;
    }

    public boolean grows() {
        return grow;
    }

    public Value<Boolean> visible() {
        return visible;
    }

    public Value<Boolean> enabled() {
        return enabled;
    }
}
