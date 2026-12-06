module fountainizer.gui.editorui {
    requires javafx.base;
    requires javafx.graphics;
    requires javafx.controls;
    requires javafx.web;
    requires org.fxmisc.richtext;
    requires org.fxmisc.flowless;

    requires fountainizer.api;
    requires fountainizer.parser;
    requires fountainizer.printer.pdf;
    requires fountainizer.printer.html;

    exports at.hsol.fountainizer.ui.editorui to javafx.graphics;
}
