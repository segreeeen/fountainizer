/**
 * Slots for JavaFX: a plugin with the permission {@code javafx} builds part of its interface with JavaFX in a slot
 * the editor puts in place ({@link at.hsol.fountainizer.plugin.fx.FxComponent}).
 */
module fountainizer.plugin.api.fx {
    requires transitive fountainizer.plugin.api;
    requires transitive javafx.controls;

    exports at.hsol.fountainizer.plugin.fx;
}
