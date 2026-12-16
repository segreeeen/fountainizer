module fountainizer.printer.pdf {
    requires fountainizer.api;
    requires org.apache.pdfbox;
    requires java.desktop;
    exports at.felixb.fountainizer.printer.pdf;
    // The font files of Courier Prime lie in the folder courier-prime. Its name is no package name, so the files are
    // not encapsulated: the editor reads them too, and they exist only once.
}