module fountainizer.printer.pdf {
    requires fountainizer.api;
    requires org.apache.pdfbox;
    requires java.desktop;
    exports at.hsol.fountainizer.printer.pdf;
    // Courier Prime, also used by the editor (fountainizer-gui-editorui), so the font files exist only once
    opens at.hsol.fountainizer.printer.pdf.fonts;
}