module fountainizer.gui.editorui {
    requires javafx.base;
    requires javafx.graphics;
    requires javafx.controls;
    requires org.fxmisc.richtext;
    requires org.fxmisc.flowless;

    requires fountainizer.api;
    requires fountainizer.parser;
    requires fountainizer.printer.pdf;

    exports at.hsol.fountainizer.ui.editorui to javafx.graphics;
}
