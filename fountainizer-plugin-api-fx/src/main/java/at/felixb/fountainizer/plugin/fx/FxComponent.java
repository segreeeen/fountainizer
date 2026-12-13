package at.felixb.fountainizer.plugin.fx;

import at.felixb.fountainizer.plugin.component.Component;
import at.felixb.fountainizer.plugin.internal.Slotted;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * A component whose content the plugin builds with JavaFX, in an {@link FxSlot}. It can stand wherever a component
 * can: in a pane or view, in a bar, in a settings tab, in a dialog, and as part of another component.
 *
 * <pre>{@code
 * context.ui().addPane(View.builder("waveform")
 *         .setName(messages.getString("pane.waveform"))
 *         .showComponent(FxComponent.of(slot -> slot.setContent(new WaveformView(slot))))
 *         .build());
 * }</pre>
 */
public final class FxComponent {

    private FxComponent() {
    }

    /**
     * A component that calls {@code build} on the JavaFX thread with a new slot for each window it is shown in;
     * {@code build} sets the content of the slot.
     */
    public static Component of(Consumer<FxSlot> build) {
        return Slotted.of(Objects.requireNonNull(build));
    }
}
