package at.felixb.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class StoredSecretsTest {

    @TempDir
    Path home;

    @Test
    void secretsAreKeptAcrossARestartAndCanBeForgotten() {
        Path folder = home.resolve("plugin-data").resolve("at.example");
        StoredSecrets secrets = new StoredSecrets(folder);
        assertEquals(Optional.empty(), secrets.get("apiKey"));

        secrets.set("apiKey", "geheim=1:2");
        secrets.set("login", "felix");
        assertEquals(Optional.of("geheim=1:2"), new StoredSecrets(folder).get("apiKey"));

        secrets.remove("apiKey");
        StoredSecrets again = new StoredSecrets(folder);
        assertFalse(again.get("apiKey").isPresent());
        assertEquals(Optional.of("felix"), again.get("login"));
    }

    @Test
    void onlyTheUserCanReadTheFile() throws IOException {
        Path folder = home.resolve("data");
        new StoredSecrets(folder).set("apiKey", "x");
        Path file = folder.resolve("secrets.properties");
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
        }
        assertFalse(Files.exists(folder.resolve("secrets.properties.new")));
    }
}
