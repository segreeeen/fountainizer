module fountainizer.printer.json {
    requires fountainizer.api;
    requires com.fasterxml.jackson.databind;

    exports at.felixb.fountainizer.printer.json;
    // JSON record types are internal; only Jackson needs (reflective) access to them.
    opens at.felixb.fountainizer.printer.json.records to com.fasterxml.jackson.databind;
}
