/**
 * The plugin API of the Fountainizer editor (plugin spec, 6–8): what plugins compile against. It has no JavaFX types
 * (6.3). The package {@code internal} holds the editor's side of the observable values; only the editor reads it.
 */
module fountainizer.plugin.api {
    requires transitive fountainizer.api;

    exports at.hsol.fountainizer.plugin;
    exports at.hsol.fountainizer.plugin.action;
    exports at.hsol.fountainizer.plugin.component;
    exports at.hsol.fountainizer.plugin.script;
    exports at.hsol.fountainizer.plugin.settings;
    exports at.hsol.fountainizer.plugin.ui;
    exports at.hsol.fountainizer.plugin.internal to fountainizer.gui.editorui;
}
