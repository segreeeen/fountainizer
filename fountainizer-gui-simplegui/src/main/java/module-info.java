module fountainizer.gui.simplegui {
    requires java.prefs;
    requires javafx.base;
    requires javafx.graphics;
    requires javafx.controls;

    requires fountainizer.api;
    requires fountainizer.parser;
    requires fountainizer.printer.pdf;
    requires fountainizer.printer.html;

    exports at.felixb.fountainizer.ui.simplegui to javafx.graphics;
}
