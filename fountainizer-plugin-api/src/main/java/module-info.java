/**
 * The plugin API of the Fountainizer editor: what plugins compile against. It has no JavaFX types.
 * The package {@code internal} holds the editor's side of the observable values and of slots; only the editor and
 * the module {@code fountainizer.plugin.api.fx} read it.
 */
module fountainizer.plugin.api {
    requires transitive fountainizer.api;

    exports at.hsol.fountainizer.plugin;
    exports at.hsol.fountainizer.plugin.action;
    exports at.hsol.fountainizer.plugin.component;
    exports at.hsol.fountainizer.plugin.drawing;
    exports at.hsol.fountainizer.plugin.export;
    exports at.hsol.fountainizer.plugin.parsing;
    exports at.hsol.fountainizer.plugin.script;
    exports at.hsol.fountainizer.plugin.settings;
    exports at.hsol.fountainizer.plugin.ui;
    exports at.hsol.fountainizer.plugin.internal to fountainizer.gui.editorui, fountainizer.plugin.api.fx;
}
