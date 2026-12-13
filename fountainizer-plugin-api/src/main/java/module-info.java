/**
 * The plugin API of the Fountainizer editor: what plugins compile against. It has no JavaFX types.
 * The package {@code internal} holds the editor's side of the observable values and of slots; only the editor and
 * the module {@code fountainizer.plugin.api.fx} read it.
 */
module fountainizer.plugin.api {
    requires transitive fountainizer.api;

    exports at.felixb.fountainizer.plugin;
    exports at.felixb.fountainizer.plugin.action;
    exports at.felixb.fountainizer.plugin.component;
    exports at.felixb.fountainizer.plugin.drawing;
    exports at.felixb.fountainizer.plugin.export;
    exports at.felixb.fountainizer.plugin.parsing;
    exports at.felixb.fountainizer.plugin.script;
    exports at.felixb.fountainizer.plugin.settings;
    exports at.felixb.fountainizer.plugin.ui;
    exports at.felixb.fountainizer.plugin.internal to fountainizer.gui.editorui, fountainizer.plugin.api.fx;
}
