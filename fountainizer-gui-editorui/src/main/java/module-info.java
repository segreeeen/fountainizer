module fountainizer.gui.editorui {
    requires javafx.base;
    requires javafx.graphics;
    requires javafx.controls;
    requires javafx.web;
    requires org.fxmisc.richtext;
    requires org.fxmisc.flowless;
    requires reactfx; // the changes of the text, as RichTextFX reports them (ScriptEditor)
    requires org.apache.pdfbox;
    requires java.desktop; // BufferedImage of rendered PDF pages
    requires org.apache.commons.text; // similar character names (CharacterTypos)
    requires java.xml; // the list of versions in the repository of the downloads (Repository)
    requires java.logging; // the log file: System.Logger writes through java.util.logging (EditorLog)

    requires fountainizer.api;
    requires fountainizer.parser;
    requires fountainizer.printer.pdf;
    requires fountainizer.printer.html;
    requires fountainizer.plugin.api;
    requires fountainizer.plugin.api.fx; // the slots of plugins with the permission javafx

    uses at.felixb.fountainizer.plugin.Plugin; // the plugins, each found in a module layer of its own
    provides java.net.spi.URLStreamHandlerProvider
            with at.felixb.fountainizer.ui.editorui.plugin.PluginPageProvider; // the web pages of plugins

    exports at.felixb.fountainizer.ui.editorui to javafx.graphics;
}
