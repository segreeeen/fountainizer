package at.felixb.fountainizer.plugin.export;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExportFormatTest {

    private static final ExportWriter EMPTY = (parsed, options) -> new byte[0];

    @Test
    void idNameAndExtensionAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> ExportFormat.of("a/b", "Name", "txt", EMPTY));
        assertThrows(IllegalArgumentException.class, () -> ExportFormat.of("scenes", " ", "txt", EMPTY));
        assertThrows(IllegalArgumentException.class, () -> ExportFormat.of("scenes", "Name", ".txt", EMPTY));
        ExportFormat format = ExportFormat.of("scenes.csv", " Szenenliste ", "csv", EMPTY);
        assertEquals("Szenenliste", format.name());
        assertEquals("csv", format.extension());
    }
}
