module fountainizer.printer.pdf {
    requires fountainizer.api;
    requires org.apache.pdfbox;
    requires java.desktop;
    exports at.felixb.fountainizer.printer.pdf;
    // Courier Prime, also used by the editor (fountainizer-gui-editorui), so the font files exist only once
    opens at.felixb.fountainizer.printer.pdf.fonts;
}